package cgeo.geocaching.projectgc;

import cgeo.geocaching.R;
import cgeo.geocaching.service.GeocacheChangedBroadcastReceiver;
import cgeo.geocaching.ui.TextParam;
import cgeo.geocaching.ui.ViewUtils;
import cgeo.geocaching.ui.dialog.SimpleDialog;
import cgeo.geocaching.utils.AndroidRxUtils;
import cgeo.geocaching.utils.LocalizationUtils;
import cgeo.geocaching.utils.Log;

import android.app.Activity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;

import java.lang.ref.WeakReference;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Fork-only, see branch feat/pgc-challenge-checker-run: runs a cache's challenge checker on Project-GC for the user,
 * from the "Run checker" link of the Challenge row. A run can take a minute or longer, so the rows say "Checking…"
 * meanwhile, and the run goes on when its screen is closed. The cache leaves the status queue, the result is
 * stored like a status from the queue (with the run's time), and the rows and the map marker redraw. A failure
 * is explained in a dialog on the screen the run was started from, if it is still open.
 */
public final class ChallengeCheckerRun {

    private static final Set<String> RUNNING = ConcurrentHashMap.newKeySet();

    private ChallengeCheckerRun() {
        // utility class
    }

    public static boolean isRunning(@NonNull final String geocode) {
        return RUNNING.contains(geocode);
    }

    public static void run(@Nullable final Activity activity, @NonNull final String geocode) {
        if (!ChallengeCheckerStatus.canAsk() || !RUNNING.add(geocode)) {
            return;
        }
        ChallengeCheckerQueue.remove(geocode);
        GeocacheChangedBroadcastReceiver.sendBroadcast(geocode);
        final WeakReference<Activity> from = new WeakReference<>(activity);
        AndroidRxUtils.networkScheduler.scheduleDirect(() -> {
            String error = null;
            try {
                final ProjectGcApi.Result result = ProjectGcApi.runChallengeChecker(geocode).blockingGet();
                if (result.isSuccessful()) {
                    ChallengeCheckerStatus.storeRun(geocode, result.data().path("status").asBoolean(false));
                } else {
                    error = errorMessage(result.code, result.waitForSeconds(), result.message());
                    Log.w("Project-GC: running the challenge checker of " + geocode + " failed: " + result.message());
                }
            } catch (RuntimeException e) {
                Log.w("Project-GC: running the challenge checker of " + geocode + " failed", e);
                error = LocalizationUtils.getString(R.string.pgc_challenge_run_no_answer);
            }
            RUNNING.remove(geocode);
            GeocacheChangedBroadcastReceiver.sendBroadcast(geocode);
            if (error != null) {
                showError(from.get(), error);
            }
        });
    }

    private static void showError(@Nullable final Activity activity, @NonNull final String error) {
        if (activity == null) {
            return;
        }
        ViewUtils.runOnUiThread(false, () -> {
            if (!activity.isFinishing() && !activity.isDestroyed()) {
                SimpleDialog.ofContext(activity).setMessage(TextParam.text(error)).show();
            }
        });
    }

    /** what to tell the user about a failed run, by Project-GC's answer */
    @NonNull
    @VisibleForTesting
    static String errorMessage(final int code, final long waitForSeconds, @NonNull final String serverMessage) {
        switch (code) {
            case 404:
                return LocalizationUtils.getString(R.string.pgc_challenge_run_no_checker);
            case 409:
                return LocalizationUtils.getString(R.string.pgc_challenge_run_busy);
            case 429:
                return LocalizationUtils.getString(R.string.pgc_challenge_run_rate_limited, waitText(waitForSeconds));
            case 500:
                return LocalizationUtils.getString(R.string.pgc_challenge_run_failed);
            default:
                return LocalizationUtils.getString(R.string.pgc_challenge_run_refused, serverMessage);
        }
    }

    /** "40 s" below two minutes, else whole minutes, rounded up: "57 min" */
    @NonNull
    @VisibleForTesting
    static String waitText(final long seconds) {
        return seconds < 120 ? Math.max(1, seconds) + " s" : ((seconds + 59) / 60) + " min";
    }
}
