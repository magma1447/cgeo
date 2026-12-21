package cgeo.geocaching.projectgc;

import cgeo.geocaching.R;
import cgeo.geocaching.models.Geocache;
import cgeo.geocaching.ui.CacheDetailsCreator;
import cgeo.geocaching.utils.Formatter;
import cgeo.geocaching.utils.LocalizationUtils;

import android.graphics.drawable.Drawable;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.core.content.res.ResourcesCompat;

/**
 * Fork-only, see branch feat/pgc-challenge-checker-status: the "Challenge" row of the map popup and the details
 * screen, after the cache's Status row. Only for challenge caches while the feature is on and the Project-GC
 * service is set up. Shows the map marker's badge and "Qualified", "Not qualified" or "Unknown", with the age of
 * the newest checker run, or "Queued" while Project-GC has not answered yet (and puts the cache first in line).
 */
public final class ChallengeCheckerRow {

    private ChallengeCheckerRow() {
        // utility class
    }

    public static void add(@NonNull final CacheDetailsCreator details, @NonNull final Geocache cache) {
        final String geocode = cache.getGeocode();
        if (!ChallengeCheckerStatus.showsRow(geocode)) {
            return;
        }
        final ChallengeCheckerStatus.Known known = ChallengeCheckerStatus.get(geocode);
        if (known == null) {
            if (ChallengeCheckerStatus.queueFirst(geocode)) {
                details.add(R.string.pgc_challenge, LocalizationUtils.getString(R.string.pgc_challenge_queued));
            }
            return;
        }
        final String text = LocalizationUtils.getString(textOf(known.status));
        final CacheDetailsCreator.NameValueLine line = details.add(R.string.pgc_challenge, known.lastRun > 0
                ? LocalizationUtils.getString(R.string.pgc_challenge_with_age, text, Formatter.formatAgeCompact(known.lastRun))
                : text);
        final Drawable badge = ResourcesCompat.getDrawable(line.valueView.getResources(), known.status.markerId, null);
        line.valueView.setCompoundDrawablesRelativeWithIntrinsicBounds(badge, null, null, null);
        line.valueView.setCompoundDrawablePadding(line.valueView.getResources().getDimensionPixelSize(R.dimen.pgc_challenge_badge_gap));
    }

    @StringRes
    private static int textOf(@NonNull final ChallengeCheckerStatus.Status status) {
        switch (status) {
            case QUALIFIES:
                return R.string.pgc_challenge_qualified;
            case NOT_QUALIFIED:
                return R.string.pgc_challenge_not_qualified;
            default:
                return R.string.pgc_challenge_unknown;
        }
    }
}
