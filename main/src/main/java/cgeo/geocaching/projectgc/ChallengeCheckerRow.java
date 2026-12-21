package cgeo.geocaching.projectgc;

import cgeo.geocaching.R;
import cgeo.geocaching.models.Geocache;
import cgeo.geocaching.ui.CacheDetailsCreator;
import cgeo.geocaching.utils.Formatter;
import cgeo.geocaching.utils.LocalizationUtils;

import android.graphics.drawable.Drawable;
import android.widget.TextView;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.core.content.res.ResourcesCompat;

/**
 * Fork-only, see branch feat/pgc-challenge-checker-status: the "Challenge" row of the map popup and the details
 * screen, after the cache's Status row. Only for challenge caches while the feature is on and the Project-GC
 * service is set up. Icons, so that the row keeps room for a checker action later: the map marker's badge with the
 * age of the newest checker run ("~3d ago"), or an hourglass while Project-GC has not answered yet (which puts the
 * cache first in line). The words ("Qualified", ...) are the row's content description, for screen readers.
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
                addIconRow(details, R.drawable.marker_pgc_challenge_queued, "", LocalizationUtils.getString(R.string.pgc_challenge_queued));
            }
            return;
        }
        final String description = LocalizationUtils.getString(textOf(known.status));
        if (known.lastRun > 0) {
            final String age = LocalizationUtils.getString(R.string.pgc_challenge_age, Formatter.formatAgeCompact(known.lastRun));
            addIconRow(details, known.status.markerId, age, description + ", " + age);
        } else {
            addIconRow(details, known.status.markerId, "", description);
        }
    }

    private static void addIconRow(@NonNull final CacheDetailsCreator details, @DrawableRes final int iconId, @NonNull final String text, @NonNull final String description) {
        final TextView value = details.add(R.string.pgc_challenge, text).valueView;
        final Drawable icon = ResourcesCompat.getDrawable(value.getResources(), iconId, null);
        value.setCompoundDrawablesRelativeWithIntrinsicBounds(icon, null, null, null);
        value.setCompoundDrawablePadding(value.getResources().getDimensionPixelSize(R.dimen.pgc_challenge_badge_gap));
        value.setContentDescription(description);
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
