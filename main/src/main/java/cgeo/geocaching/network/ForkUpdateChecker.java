package cgeo.geocaching.network;

import cgeo.geocaching.CgeoApplication;
import cgeo.geocaching.R;
import cgeo.geocaching.utils.AndroidRxUtils;
import cgeo.geocaching.utils.BranchDetectionHelper;
import cgeo.geocaching.utils.LocalizationUtils;
import cgeo.geocaching.utils.Log;
import cgeo.geocaching.utils.Version;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.fasterxml.jackson.databind.node.ObjectNode;
import io.reactivex.rxjava3.subjects.BehaviorSubject;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.Strings;

/**
 * Fork-only, see branch feat/fork-update-check: the public nightly of magma1447's c:geo fork asks GitHub once an
 * hour whether the fork's "nightly" release was built from another (newer) commit than the running app, so the
 * home screen can offer it. Only builds without a Google Maps key check: that is the public nightly. Builds with
 * a key (private builds) never do, as the public nightly would replace them with a build without Google Maps.
 * c:geo's own status server answers "up-to-date" to every developer build, so it cannot tell about fork nightlies.
 */
public final class ForkUpdateChecker {

    private static final String RELEASE_API_URL = "https://api.github.com/repos/magma1447/cgeo/releases/tags/nightly";
    private static final long CHECK_INTERVAL_SECONDS = 3600;
    /** version name of a developer build: "2026.12.21-231c4b4 developer build" */
    private static final Pattern DEVELOPER_BUILD_COMMIT = Pattern.compile("-([0-9a-f]{7,40}) developer build$");

    /** the newest fork nightly, present only while it was built from another commit than the running app */
    public static final BehaviorSubject<Optional<Release>> NEWER_NIGHTLY = BehaviorSubject.createDefault(Optional.empty());

    private static final AtomicBoolean STARTED = new AtomicBoolean(false);

    /** a fork nightly as published on GitHub */
    public static final class Release {
        @NonNull public final String commit;
        @NonNull public final String url;

        Release(@NonNull final String commit, @NonNull final String url) {
            this.commit = commit;
            this.url = url;
        }
    }

    private ForkUpdateChecker() {
        // utility class
    }

    /** starts the hourly check, once per process, if this build is one that checks */
    public static void start() {
        if (!isEnabled() || !STARTED.compareAndSet(false, true)) {
            return;
        }
        final String ownCommit = commitOfVersionName(Version.getVersionName(CgeoApplication.getInstance()));
        if (ownCommit == null) {
            Log.w("ForkUpdateChecker: no commit in the version name, no update check");
            return;
        }
        AndroidRxUtils.networkScheduler.schedulePeriodicallyDirect(() -> Network.requestJSON(RELEASE_API_URL, null)
                .subscribe(json -> NEWER_NIGHTLY.onNext(Optional.ofNullable(newerRelease(ownCommit, json))),
                        throwable -> Log.d("ForkUpdateChecker: check failed: " + throwable.getMessage())),
                0, CHECK_INTERVAL_SECONDS, TimeUnit.SECONDS);
    }

    /** only the public nightly checks: a developer build without a Google Maps key */
    private static boolean isEnabled() {
        if (!BranchDetectionHelper.isDeveloperBuild()) {
            return false;
        }
        // same test for a real key as GoogleMapsUtils.isGoogleMapsInstalled()
        final String mapsKey = LocalizationUtils.getPlainString(R.string.maps_api2_key);
        return StringUtils.length(mapsKey) < 30 || Strings.CS.contains(mapsKey, "key");
    }

    @Nullable
    private static Release newerRelease(@NonNull final String ownCommit, @NonNull final ObjectNode json) {
        final String commit = json.path("target_commitish").asText("");
        final String url = json.path("html_url").asText("");
        if (StringUtils.isBlank(url) || !isOtherCommit(ownCommit, commit)) {
            return null;
        }
        return new Release(commit, url);
    }

    /** the commit of a developer build's version name, or null for any other version name */
    @Nullable
    public static String commitOfVersionName(@Nullable final String versionName) {
        if (versionName == null) {
            return null;
        }
        final Matcher matcher = DEVELOPER_BUILD_COMMIT.matcher(versionName);
        return matcher.find() ? matcher.group(1) : null;
    }

    /**
     * whether the release was built from another commit than the running app. Either side may be abbreviated.
     * A release target that is not a commit hash (e.g. a branch name) never counts as another commit.
     */
    public static boolean isOtherCommit(@NonNull final String ownCommit, @Nullable final String releaseCommit) {
        if (releaseCommit == null || !releaseCommit.matches("[0-9a-f]{7,40}")) {
            return false;
        }
        return !(releaseCommit.startsWith(ownCommit) || ownCommit.startsWith(releaseCommit));
    }
}
