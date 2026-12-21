package cgeo.geocaching.projectgc;

import cgeo.geocaching.connector.gc.GCUtils;
import cgeo.geocaching.projectgc.ChallengeCheckerStatus.Status;
import cgeo.geocaching.utils.Formatter;
import cgeo.geocaching.utils.JsonUtils;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.Test;
import static org.assertj.core.api.Assertions.assertThat;

/** fork-only, see branch feat/pgc-challenge-checker-status */
public class ChallengeCheckerStatusTest {

    private static JsonNode json(final String text) throws Exception {
        return JsonUtils.mapper.readTree(text);
    }

    @Test
    public void statusOfCachedAnswer() throws Exception {
        // no checker, or no run that ended in a verdict: Project-GC answers both with an empty list
        assertThat(ChallengeCheckerStatus.statusOf(json("[]"))).isEqualTo(Status.UNKNOWN);
        assertThat(ChallengeCheckerStatus.statusOf(json("[{\"tagId\":1,\"lastRun\":\"2026-12-01 10:00:00\",\"status\":false}]"))).isEqualTo(Status.NOT_QUALIFIED);
        assertThat(ChallengeCheckerStatus.statusOf(json("[{\"tagId\":1,\"lastRun\":\"2026-12-01 10:00:00\",\"status\":true}]"))).isEqualTo(Status.QUALIFIES);
        // several checkers for one cache: qualifying by any of them counts
        assertThat(ChallengeCheckerStatus.statusOf(json("[{\"tagId\":1,\"status\":false},{\"tagId\":2,\"status\":true}]"))).isEqualTo(Status.QUALIFIES);
    }

    @Test
    public void latestRun() throws Exception {
        assertThat(ChallengeCheckerStatus.latestRun(json("[]"))).isEmpty();
        assertThat(ChallengeCheckerStatus.latestRun(json("[{\"lastRun\":\"2026-11-30 23:59:59\"},{\"lastRun\":\"2026-12-01 10:00:00\"},{}]"))).isEqualTo("2026-12-01 10:00:00");
    }

    @Test
    public void parseLastRun() {
        // Project-GC's servers run in UTC
        assertThat(ChallengeCheckerStatus.parseLastRun("2026-12-01 10:00:00")).isEqualTo(1796119200000L);
        assertThat(ChallengeCheckerStatus.parseLastRun("")).isZero();
        assertThat(ChallengeCheckerStatus.parseLastRun(null)).isZero();
        assertThat(ChallengeCheckerStatus.parseLastRun("yesterday")).isZero();
    }

    @Test
    public void ageCompact() {
        final long now = System.currentTimeMillis();
        final long minute = 60_000L;
        assertThat(Formatter.formatAgeCompact(now - 45 * minute)).isEqualTo("45min");
        assertThat(Formatter.formatAgeCompact(now - 30 * 60 * minute)).isEqualTo("30h");
        assertThat(Formatter.formatAgeCompact(now - 3 * 24 * 60 * minute)).isEqualTo("3d");
        assertThat(Formatter.formatAgeCompact(now - 150L * 24 * 60 * minute)).isEqualTo("4mo"); // whole months
        assertThat(Formatter.formatAgeCompact(now - 400L * 24 * 60 * minute)).isEqualTo("1y");
        assertThat(Formatter.formatAgeCompact(now + 5 * minute)).isEqualTo("0min");
    }

    @Test
    public void statusCodesRoundTrip() {
        for (final Status status : Status.values()) {
            assertThat(Status.ofCode(status.code)).isEqualTo(status);
        }
        assertThat(Status.ofCode(42)).isNull();
    }

    @Test
    public void challengeListFromAnswer() throws Exception {
        final long[] ids = ChallengeList.idsOf(json("[{\"geocacheId\":5000,\"gccode\":\"GC4GN1\"},{\"geocacheId\":12,\"gccode\":\"GCC\"},{\"gccode\":\"GC0\"}]"));
        assertThat(ids).containsExactly(12, 5000);
        assertThat(ChallengeList.parse("5000\n12\n")).containsExactly(12, 5000);
        assertThat(ChallengeList.parse("")).isEmpty();
    }

    @Test
    public void isChallenge() {
        final long id = GCUtils.gcCodeToGcId("GC4GN1");
        ChallengeList.setIds(new long[]{12, id});
        try {
            assertThat(ChallengeList.isChallenge("GC4GN1")).isTrue();
            assertThat(ChallengeList.isChallenge("GC4GN2")).isFalse();
            assertThat(ChallengeList.isChallenge("OC1234")).isFalse();
            assertThat(ChallengeList.isChallenge(null)).isFalse();
        } finally {
            ChallengeList.setIds(new long[0]);
        }
    }

    @Test
    public void rateLimitWait() throws Exception {
        assertThat(new ProjectGcApi.Result(429, json("{\"status\":{\"message\":\"Too many requests\"},\"rateLimit\":{\"waitFor\":17}}")).waitForSeconds()).isEqualTo(17);
        assertThat(new ProjectGcApi.Result(200, json("{\"data\":[]}")).waitForSeconds()).isZero();
        assertThat(new ProjectGcApi.Result(500, null).waitForSeconds()).isZero();
    }

    @Test
    public void runPath() {
        // fork-only, see branch feat/pgc-challenge-checker-run
        assertThat(ProjectGcApi.challengeCheckerRunPath("GCA5DKG", 3305483)).isEqualTo("/api/v1/challenge-checker/gccode:GCA5DKG/prcode:3305483/check");
    }

    @Test
    public void runWaitText() {
        assertThat(ChallengeCheckerRun.waitText(40)).isEqualTo("40 s");
        assertThat(ChallengeCheckerRun.waitText(0)).isEqualTo("1 s");
        assertThat(ChallengeCheckerRun.waitText(119)).isEqualTo("119 s");
        assertThat(ChallengeCheckerRun.waitText(120)).isEqualTo("2 min");
        assertThat(ChallengeCheckerRun.waitText(3412)).isEqualTo("57 min");
    }

    @Test
    public void cachedPath() {
        assertThat(ProjectGcApi.challengeCheckerCachedPath("GC4GN1", 3305483)).isEqualTo("/api/v1/challenge-checker/gccode:GC4GN1/prcode:3305483/cached");
    }
}
