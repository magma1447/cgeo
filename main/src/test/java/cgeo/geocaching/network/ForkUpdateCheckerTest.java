package cgeo.geocaching.network;

import org.junit.Test;
import static org.assertj.core.api.Assertions.assertThat;

public class ForkUpdateCheckerTest {

    @Test
    public void commitOfDeveloperBuild() {
        assertThat(ForkUpdateChecker.commitOfVersionName("2026.12.21-231c4b4 developer build")).isEqualTo("231c4b4");
        assertThat(ForkUpdateChecker.commitOfVersionName("2026.12.21-231c4b4ea1 developer build")).isEqualTo("231c4b4ea1");
    }

    @Test
    public void noCommitInOtherVersionNames() {
        assertThat(ForkUpdateChecker.commitOfVersionName("2026.12.13")).isNull();
        assertThat(ForkUpdateChecker.commitOfVersionName("2026.12.13-NB-06d1e9b")).isNull();
        assertThat(ForkUpdateChecker.commitOfVersionName("2026.12.13-RC")).isNull();
        assertThat(ForkUpdateChecker.commitOfVersionName(null)).isNull();
    }

    @Test
    public void sameCommitIsNoUpdate() {
        assertThat(ForkUpdateChecker.isOtherCommit("231c4b4", "231c4b4ea1c3f0b6d9e2a7c5b8f1d4e6a9c2b5d8")).isFalse();
        assertThat(ForkUpdateChecker.isOtherCommit("231c4b4ea1", "231c4b4")).isFalse();
    }

    @Test
    public void otherCommitIsUpdate() {
        assertThat(ForkUpdateChecker.isOtherCommit("231c4b4", "854e9fcbbe1d2c3a4b5c6d7e8f9a0b1c2d3e4f5a")).isTrue();
    }

    @Test
    public void releaseTargetThatIsNoCommitIsNoUpdate() {
        assertThat(ForkUpdateChecker.isOtherCommit("231c4b4", "build/magma1447")).isFalse();
        assertThat(ForkUpdateChecker.isOtherCommit("231c4b4", "")).isFalse();
        assertThat(ForkUpdateChecker.isOtherCommit("231c4b4", null)).isFalse();
    }
}
