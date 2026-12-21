package cgeo.geocaching.projectgc;

import cgeo.geocaching.service.GeocacheChangedBroadcastReceiver;
import cgeo.geocaching.settings.Settings;
import cgeo.geocaching.storage.DataStore;
import cgeo.geocaching.utils.AndroidRxUtils;
import cgeo.geocaching.utils.Log;

import android.database.sqlite.SQLiteDatabase;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;

import java.util.Collection;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.fasterxml.jackson.databind.JsonNode;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.math.NumberUtils;

/**
 * Fork-only, see branch feat/pgc-metadata: Project-GC's metadata of a cache (region, county, elevation, Wilson score
 * of its favorite points), for the details screen. Asked when the details screen of a cache without it opens, kept
 * with the cache in the extension table (keyed by geocode) and in memory; it goes with the cache
 * (DataStore.removeCaches), and c:geo's refresh of the cache asks again.
 */
public final class PgcMetadata extends DataStore.DBExtension {

    private static final DataStore.DBExtensionType TYPE = DataStore.DBExtensionType.DBEXTENSION_PGC_METADATA;

    /** Project-GC's metadata of one cache; each part may be missing */
    public static final class Data {
        @Nullable public final String region;
        @Nullable public final String county;
        @Nullable public final Integer elevation;
        @Nullable public final Float wilson;

        Data(@Nullable final String region, @Nullable final String county, @Nullable final Integer elevation, @Nullable final Float wilson) {
            this.region = StringUtils.trimToNull(region);
            this.county = StringUtils.trimToNull(county);
            this.elevation = elevation;
            this.wilson = wilson;
        }

        /** "region, county", or only one of them; null if Project-GC has neither */
        @Nullable
        public String location() {
            final String joined = Stream.of(region, county).filter(Objects::nonNull).collect(Collectors.joining(", "));
            return joined.isEmpty() ? null : joined;
        }
    }

    private static final Map<String, Data> DATA = new ConcurrentHashMap<>();
    /** being asked, or asked without success in this app run (asked again after a refresh or the next start) */
    private static final Set<String> ASKED = ConcurrentHashMap.newKeySet();
    private static final AtomicBoolean LOADED = new AtomicBoolean(false);
    private static final AtomicBoolean STARTED = new AtomicBoolean(false);

    private PgcMetadata() {
        // utility class, extends DBExtension for its storage methods only
    }

    /** on app start: loads the stored metadata */
    public static void start() {
        if (!STARTED.compareAndSet(false, true)) {
            return;
        }
        AndroidRxUtils.computationScheduler.scheduleDirect(() -> {
            for (final DataStore.DBExtension row : getAll(TYPE, null)) {
                DATA.put(row.getKey(), new Data(row.getString1(), row.getString2(), toInteger(row.getString3()), toFloat(row.getString4())));
            }
            LOADED.set(true);
            Log.d("Project-GC: metadata of " + DATA.size() + " caches loaded");
        });
    }

    /** whether to show Project-GC's metadata: the setting is on and the service set up */
    private static boolean isOn() {
        return Settings.isPgcMetadata() && ProjectGcApi.isActive();
    }

    /**
     * The cache's metadata, null if c:geo has none (or the feature is off). For a cache without it, Project-GC is
     * asked once (with Plus); the details screen redraws when the answer comes.
     */
    @Nullable
    public static Data get(@NonNull final String geocode) {
        if (!isOn() || !LOADED.get()) {
            return null;
        }
        final Data data = DATA.get(geocode);
        if (data == null && Settings.isPgcPlus() && ASKED.add(geocode)) {
            AndroidRxUtils.networkScheduler.scheduleDirect(() -> fetch(geocode));
        }
        return data;
    }

    private static void fetch(@NonNull final String geocode) {
        try {
            final ProjectGcApi.Result result = ProjectGcApi.pgcMetadata(geocode).blockingGet();
            if (!result.isSuccessful()) {
                Log.w("Project-GC: metadata of " + geocode + " failed: " + result.message());
                return;
            }
            final Data data = parse(result.data());
            DATA.put(geocode, data);
            replaceAll(TYPE, geocode, 0, 0, System.currentTimeMillis(), 0, StringUtils.defaultString(data.region), StringUtils.defaultString(data.county),
                    data.elevation == null ? "" : String.valueOf(data.elevation), data.wilson == null ? "" : String.valueOf(data.wilson));
            ASKED.remove(geocode);
            GeocacheChangedBroadcastReceiver.sendBroadcast(geocode);
        } catch (RuntimeException e) {
            Log.w("Project-GC: metadata of " + geocode + " failed", e);
        }
    }

    /** c:geo's refresh of one cache: forgets the metadata, so that the details screen asks again */
    public static void refresh(@NonNull final String geocode) {
        if (!isOn()) {
            return;
        }
        AndroidRxUtils.computationScheduler.scheduleDirect(() -> {
            DATA.remove(geocode);
            ASKED.remove(geocode);
            removeAll(TYPE, geocode);
            GeocacheChangedBroadcastReceiver.sendBroadcast(geocode);
        });
    }

    /** called by DataStore.removeCaches, inside its transaction: the metadata goes with the cache */
    public static void remove(@NonNull final SQLiteDatabase db, @NonNull final Collection<String> geocodes) {
        for (final String geocode : geocodes) {
            DATA.remove(geocode);
            removeAll(db, TYPE, geocode);
        }
    }

    /** a /geocache/pgc-metadata answer's data */
    @NonNull
    @VisibleForTesting
    static Data parse(@NonNull final JsonNode data) {
        final JsonNode elevation = data.path("elevation");
        final JsonNode wilson = data.path("favoritePointsWilson");
        return new Data(data.path("region").isTextual() ? data.path("region").asText() : null,
                data.path("county").isTextual() ? data.path("county").asText() : null,
                elevation.isNumber() ? elevation.asInt() : null,
                wilson.isNumber() ? (float) wilson.asDouble() : null);
    }

    @Nullable
    private static Integer toInteger(@Nullable final String stored) {
        return NumberUtils.isCreatable(stored) ? NumberUtils.toInt(stored) : null;
    }

    @Nullable
    private static Float toFloat(@Nullable final String stored) {
        return NumberUtils.isCreatable(stored) ? NumberUtils.toFloat(stored) : null;
    }
}
