package cgeo.geocaching.projectgc;

import cgeo.geocaching.R;
import cgeo.geocaching.ui.TextParam;
import cgeo.geocaching.ui.dialog.SimpleDialog;
import cgeo.geocaching.utils.LocalizationUtils;

import android.view.View;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

/**
 * Fork-only, see branch feat/pgc-challenge-checker-status: while Project-GC's rate limit pauses the challenge
 * checker queue, the map shows an icon below c:geo's own rate-limit icon (same look, Project-GC's colours). Tapping
 * it says how long the pause still lasts. Kept apart from c:geo's icon, so that neither hides the other.
 */
public final class ChallengeCheckerPauseIcon {

    private ChallengeCheckerPauseIcon() {
        // utility class
    }

    /** shows and hides the icon of the activity's map (R.id.pgc_challenge_status_paused) as long as it lives */
    public static void observe(@NonNull final AppCompatActivity activity) {
        final View icon = activity.findViewById(R.id.pgc_challenge_status_paused);
        if (icon == null) {
            return;
        }
        icon.setOnClickListener(v -> {
            final long secondsLeft = Math.max(1, (ChallengeCheckerQueue.pausedUntil().getValue() - System.currentTimeMillis() + 999) / 1000);
            SimpleDialog.ofContext(activity).setMessage(TextParam.text(LocalizationUtils.getString(R.string.pgc_challenge_status_rate_limited, secondsLeft))).show();
        });
        ChallengeCheckerQueue.pausedUntil().observe(activity, until ->
                icon.setVisibility(until != null && until > System.currentTimeMillis() ? View.VISIBLE : View.GONE));
    }
}
