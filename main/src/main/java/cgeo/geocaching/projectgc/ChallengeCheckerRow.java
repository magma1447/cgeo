package cgeo.geocaching.projectgc;

import cgeo.geocaching.R;
import cgeo.geocaching.models.Geocache;
import cgeo.geocaching.ui.CacheDetailsCreator;
import cgeo.geocaching.ui.ViewUtils;
import cgeo.geocaching.utils.Formatter;
import cgeo.geocaching.utils.LocalizationUtils;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.method.LinkMovementMethod;
import android.text.style.ClickableSpan;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;

/**
 * Fork-only, see branch feat/pgc-challenge-checker-status: the "Challenge" row of the map popup and the details
 * screen, after the cache's Status row. Only for challenge caches while the feature is on and the Project-GC
 * service is set up. Icons, so that the row keeps room for a checker action later: the map marker's badge with the
 * age of the newest checker run ("~3d ago"), or an hourglass while Project-GC has not answered yet (which puts the
 * cache first in line). The words ("Qualified", ...) are the row's content description, for screen readers.
 * <br>
 * Fork-only, see branch feat/pgc-challenge-checker-run: with Plus, the row ends in a "Run checker" link, which says
 * "Checking…" while the run goes on (see {@link ChallengeCheckerRun}).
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
        final boolean running = ChallengeCheckerRun.isRunning(geocode);
        final ChallengeCheckerStatus.Known known = ChallengeCheckerStatus.get(geocode);
        final CacheDetailsCreator.NameValueLine line;
        if (known != null) {
            final String description = LocalizationUtils.getString(textOf(known.status));
            if (known.lastRun > 0) {
                final String age = LocalizationUtils.getString(R.string.pgc_challenge_age, Formatter.formatAgeCompact(known.lastRun));
                line = addIconRow(details, known.status.markerId, age, description + ", " + age);
            } else {
                line = addIconRow(details, known.status.markerId, "", description);
            }
        } else if (running) {
            line = details.add(R.string.pgc_challenge, "");
        } else if (ChallengeCheckerStatus.queueFirst(geocode)) {
            line = addIconRow(details, R.drawable.marker_pgc_challenge_queued, "", LocalizationUtils.getString(R.string.pgc_challenge_queued));
        } else {
            return;
        }
        if (ChallengeCheckerStatus.canAsk()) {
            addRunLink(line, geocode, running);
        }
    }

    @NonNull
    private static CacheDetailsCreator.NameValueLine addIconRow(@NonNull final CacheDetailsCreator details, @DrawableRes final int iconId, @NonNull final String text, @NonNull final String description) {
        final CacheDetailsCreator.NameValueLine line = details.add(R.string.pgc_challenge, text);
        final TextView value = line.valueView;
        final Drawable icon = ResourcesCompat.getDrawable(value.getResources(), iconId, null);
        value.setCompoundDrawablesRelativeWithIntrinsicBounds(icon, null, null, null);
        value.setCompoundDrawablePadding(value.getResources().getDimensionPixelSize(R.dimen.pgc_challenge_badge_gap));
        value.setContentDescription(description);
        return line;
    }

    /** fork-only, see branch feat/pgc-challenge-checker-run: "Run checker" at the row's end, "Checking…" while it runs */
    private static void addRunLink(@NonNull final CacheDetailsCreator.NameValueLine line, @NonNull final String geocode, final boolean running) {
        if (!(line.layout instanceof ViewGroup)) {
            return;
        }
        final Context context = line.layout.getContext();
        final TextView link = new TextView(context);
        link.setTextSize(TypedValue.COMPLEX_UNIT_PX, line.valueView.getTextSize());
        if (running) {
            link.setText(R.string.pgc_challenge_checking);
            link.setTextColor(ContextCompat.getColor(context, R.color.colorTextHint));
        } else {
            final SpannableString text = new SpannableString(LocalizationUtils.getString(R.string.pgc_challenge_run));
            text.setSpan(new ClickableSpan() {
                @Override
                public void onClick(@NonNull final View widget) {
                    ChallengeCheckerRun.run(ViewUtils.toActivity(widget.getContext()), geocode);
                }
            }, 0, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            link.setText(text);
            link.setMovementMethod(LinkMovementMethod.getInstance());
        }
        final LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.setMarginStart(context.getResources().getDimensionPixelSize(R.dimen.pgc_challenge_badge_gap));
        ((ViewGroup) line.layout).addView(link, params);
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
