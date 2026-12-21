package cgeo.geocaching.projectgc;

import cgeo.geocaching.connector.gc.GCUtils;

import org.junit.Test;
import static org.assertj.core.api.Assertions.assertThat;

public class ProjectGcApiTest {

    /** expected values computed with Python's hmac module, as in Project-GC's API documentation */
    @Test
    public void signature() {
        assertThat(ProjectGcApi.signature("app-secret", 1700000000L, 123456L, "user-token", "/api/v1/ping"))
                .isEqualTo("484bc944b41e0a3cb778b1cade40a147a71e01bc55566ffe9c6fff848ef3847b");
        assertThat(ProjectGcApi.signature("0123456789abcdef0123456789abcdef01234567", 1766336400L, 3305483L, "tok3n", ProjectGcApi.PATH_USER))
                .isEqualTo("7d29bdfe76fee410de4577655cd5ed0cd12a7f073eb9881bcbc21ecc27f95563");
    }

    /** the profile code in geocaching.com's server parameters, encoded like geocodes */
    @Test
    public void userIdFromProfileCode() {
        assertThat(GCUtils.userCodeToUserId("PR40QDD")).isEqualTo(3305483L);
        assertThat(GCUtils.userCodeToUserId("PR1")).isEqualTo(1L);
        assertThat(GCUtils.userCodeToUserId("PRFFFF")).isEqualTo(65535L);
        // same digits as the geocode of the same number
        assertThat(GCUtils.userCodeToUserId("PR" + GCUtils.gcIdToGcCode(123456789L).substring(2))).isEqualTo(123456789L);
    }

    @Test
    public void noUserIdFromOtherCodes() {
        assertThat(GCUtils.userCodeToUserId("GC40QDD")).isZero();
        assertThat(GCUtils.userCodeToUserId("PR")).isZero();
        assertThat(GCUtils.userCodeToUserId(null)).isZero();
    }
}
