package cgeo.geocaching.projectgc;

import cgeo.geocaching.R;
import cgeo.geocaching.databinding.CachedetailStatTileBinding;
import cgeo.geocaching.models.Geocache;
import cgeo.geocaching.ui.CacheDetailsCreator;
import cgeo.geocaching.utils.LocalizationUtils;

import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.StrikethroughSpan;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.VisibleForTesting;

import org.apache.commons.lang3.StringUtils;

/**
 * Fork-only, see branch feat/pgc-metadata: Project-GC's metadata on the details screen. Geocaching.com's region in
 * the Location row is struck through, Project-GC's "region, county" follows on a row without a label; the
 * elevation follows the coordinates ("87 masl", under them where they fill the line); the favorites tile gets three
 * rows with the Wilson score ("87", "21% · 18W", "Favorites").
 */
public final class PgcMetadataRows {

    private PgcMetadataRows() {
        // utility class
    }

    /** right after the details screen's Location row (if any): strikes geocaching.com's region, adds Project-GC's */
    public static void afterLocation(@NonNull final CacheDetailsCreator details, @NonNull final ViewGroup rows, @NonNull final Geocache cache) {
        final PgcMetadata.Data data = PgcMetadata.get(cache.getGeocode());
        final String location = data == null ? null : data.location();
        if (location == null) {
            return;
        }
        final String gcLocation = cache.getLocation();
        if (StringUtils.isBlank(gcLocation) || rows.getChildCount() == 0) {
            details.add(R.string.cache_location, location);
            return;
        }
        final TextView gcValue = rows.getChildAt(rows.getChildCount() - 1).findViewById(R.id.value);
        final int regionEnd = regionEnd(gcLocation);
        if (gcValue != null && regionEnd > 0) {
            final SpannableString struck = new SpannableString(gcLocation);
            struck.setSpan(new StrikethroughSpan(), 0, regionEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            gcValue.setText(struck);
        }
        final CacheDetailsCreator.NameValueLine line = details.add(R.string.cache_location, location);
        final TextView name = line.layout.findViewById(R.id.name);
        if (name != null) {
            name.setText(""); // continues the Location row above
        }
    }

    /** right after the details screen's Coordinates row: the elevation behind the coordinates */
    public static void afterCoordinates(@NonNull final ViewGroup rows, @NonNull final Geocache cache) {
        final PgcMetadata.Data data = PgcMetadata.get(cache.getGeocode());
        if (data == null || data.elevation == null || cache.getCoords() == null || rows.getChildCount() == 0) {
            return;
        }
        final View row = rows.getChildAt(rows.getChildCount() - 1);
        final TextView value = row.findViewById(R.id.value);
        final TextView addition = row.findViewById(R.id.addition);
        if (value == null || addition == null) {
            return;
        }
        addition.setText(LocalizationUtils.getString(R.string.pgc_elevation, data.elevation));
        addition.setTextSize(TypedValue.COMPLEX_UNIT_PX, value.getTextSize());
        addition.setTextColor(value.getTextColors());
        addition.setVisibility(View.VISIBLE);
    }

    /**
     * The favorites tile in three rows when Project-GC has a Wilson score: the count, "21% · 18W" (or "18W" without a
     * find count), the label. Without one, the tile stays as c:geo fills it ("87 (21%)").
     */
    public static void favoritesTile(@NonNull final CachedetailStatTileBinding tile, @NonNull final Geocache cache) {
        final PgcMetadata.Data data = PgcMetadata.get(cache.getGeocode());
        final int favCount = cache.getFavoritePoints();
        if (data == null || data.wilson == null || favCount < 0 || cache.isEventCache()) {
            tile.statDetail.setVisibility(View.GONE);
            return;
        }
        tile.statValue.setText(String.valueOf(favCount));
        tile.statDetail.setText(favoritesDetail(favCount, cache.getFindsCount(), data.wilson));
        tile.statDetail.setVisibility(View.VISIBLE);
    }

    /** the favorites tile's middle row: "21% · 18W", or "18W" without a find count */
    @NonNull
    @VisibleForTesting
    static String favoritesDetail(final int favCount, final int findsCount, final float wilson) {
        final int rounded = Math.round(wilson);
        return findsCount > 0
                ? LocalizationUtils.getPlainString(R.string.pgc_favorites_detail_percent, (float) (favCount * 100) / findsCount, rounded)
                : LocalizationUtils.getPlainString(R.string.pgc_favorites_detail, rounded);
    }

    /** where the region of geocaching.com's location ends ("Skåne, Sweden": 5), -1 if it names only a country */
    @VisibleForTesting
    static int regionEnd(@NonNull final String gcLocation) {
        return gcLocation.lastIndexOf(", ");
    }
}
