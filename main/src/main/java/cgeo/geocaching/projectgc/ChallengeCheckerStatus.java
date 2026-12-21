package cgeo.geocaching.projectgc;

import cgeo.geocaching.R;
import cgeo.geocaching.enumerations.CacheListType;
import cgeo.geocaching.models.Geocache;
import cgeo.geocaching.service.GeocacheChangedBroadcastReceiver;
import cgeo.geocaching.settings.Settings;
import cgeo.geocaching.storage.DataStore;
import cgeo.geocaching.utils.AndroidRxUtils;
import cgeo.geocaching.utils.Log;

import android.database.sqlite.SQLiteDatabase;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Collection;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

import com.fasterxml.jackson.databind.JsonNode;

/**
 * Fork-only, see branch feat/pgc-challenge-checker-status: the user's challenge checker status per challenge cache,
 * shown in the bottom left corner of map markers. Asked from Project-GC through {@link ChallengeCheckerQueue}, kept
 * in the extension table (keyed by geocode) and in memory, so that drawing a marker never reads the database. The
 * status goes with the cache: DataStore.removeCaches calls {@link #remove(SQLiteDatabase, Collection)}.
 */
public final class ChallengeCheckerStatus extends DataStore.DBExtension {

    private static final DataStore.DBExtensionType TYPE = DataStore.DBExtensionType.DBEXTENSION_PGC_CHALLENGE_STATUS;

    /** the user's status for one challenge cache; the code is what the extension table stores */
    public enum Status {
        QUALIFIES(1, R.drawable.marker_pgc_challenge_qualifies),
        NOT_QUALIFIED(0, R.drawable.marker_pgc_challenge_not_qualified),
        /** no checker, or no run of it that ended in a verdict: Project-GC answers both the same way */
        UNKNOWN(-1, R.drawable.marker_pgc_challenge_unknown);

        public final int code;
        @DrawableRes public final int markerId;

        Status(final int code, @DrawableRes final int markerId) {
            this.code = code;
            this.markerId = markerId;
        }

        @Nullable
        static Status ofCode(final long code) {
            for (final Status status : values()) {
                if (status.code == code) {
                    return status;
                }
            }
            return null;
        }
    }

    /** a stored status, with when its newest checker run was (ms, 0 if unknown) */
    public static final class Known {
        @NonNull public final Status status;
        public final long lastRun;

        Known(@NonNull final Status status, final long lastRun) {
            this.status = status;
            this.lastRun = lastRun;
        }
    }

    /** Project-GC's lastRun format; its servers run in UTC */
    private static final DateTimeFormatter LAST_RUN_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", Locale.ROOT);

    private static final Map<String, Known> STATUSES = new ConcurrentHashMap<>();
    private static final AtomicBoolean LOADED = new AtomicBoolean(false);
    private static final AtomicBoolean STARTED = new AtomicBoolean(false);

    private ChallengeCheckerStatus() {
        // utility class, extends DBExtension for its storage methods only
    }

    /** on app start: loads the stored statuses, then the challenge list (fetching a new one once every 24 hours) */
    public static void start() {
        if (!STARTED.compareAndSet(false, true)) {
            return;
        }
        AndroidRxUtils.computationScheduler.scheduleDirect(() -> {
            for (final DataStore.DBExtension row : getAll(TYPE, null)) {
                final Status status = Status.ofCode(row.getLong1());
                if (status != null) {
                    STATUSES.put(row.getKey(), new Known(status, parseLastRun(row.getString1())));
                }
            }
            LOADED.set(true);
            Log.d("Project-GC: " + STATUSES.size() + " challenge checker statuses loaded");
            ChallengeList.loadAndRefresh();
        });
    }

    /** fetches the challenge list again if it is missing or old, e.g. after the service was set up */
    public static void refreshListInBackground() {
        AndroidRxUtils.networkScheduler.scheduleDirect(ChallengeList::loadAndRefresh);
    }

    /** whether c:geo may ask Project-GC: the service is set up, the user has Plus, and the feature is on */
    public static boolean canAsk() {
        return Settings.isPgcChallengeCheckers() && ProjectGcApi.isActive() && Settings.isPgcPlus();
    }

    /**
     * The marker for the bottom left corner of the cache's map marker, or null for none. A challenge cache without
     * a stored status is queued, so that Project-GC is asked. Only on maps (and the map's popup): cacheListType null
     * or MAP. Nothing while the service is not set up, so that turning it off hides its data.
     */
    @Nullable
    @DrawableRes
    public static Integer getMarkerId(@NonNull final Geocache cache, @Nullable final CacheListType cacheListType) {
        if ((cacheListType != null && cacheListType != CacheListType.MAP) || !LOADED.get() || !Settings.isPgcChallengeCheckers() || !ProjectGcApi.isActive()) {
            return null;
        }
        final String geocode = cache.getGeocode();
        final Known known = STATUSES.get(geocode);
        if (known != null) {
            return known.status.markerId;
        }
        if (ChallengeList.isChallenge(geocode) && canAsk()) {
            ChallengeCheckerQueue.add(geocode);
        }
        return null;
    }

    /** the stored status, null if c:geo has none */
    @Nullable
    public static Known get(@NonNull final String geocode) {
        return STATUSES.get(geocode);
    }

    /**
     * Whether the cache gets a challenge checker row in its popup: the feature is on, the service is set up, and
     * Project-GC lists the cache as a challenge (or c:geo has a status for it).
     */
    public static boolean showsRow(@NonNull final String geocode) {
        return LOADED.get() && Settings.isPgcChallengeCheckers() && ProjectGcApi.isActive() && (STATUSES.containsKey(geocode) || ChallengeList.isChallenge(geocode));
    }

    /** whether a status can still come for a challenge cache without one: c:geo may ask, and the cache is first in line now */
    public static boolean queueFirst(@NonNull final String geocode) {
        if (STATUSES.containsKey(geocode) || !canAsk() || ChallengeCheckerRun.isRunning(geocode)) {
            return false;
        }
        ChallengeCheckerQueue.toFront(geocode);
        return true;
    }

    /**
     * c:geo's refresh of one cache (popup, details screen): forgets the stored status, so that the map and the popup
     * show it as queued, and asks Project-GC again, first in line. Nothing if c:geo cannot ask.
     */
    public static void refresh(@NonNull final String geocode) {
        if (!showsRow(geocode) || !canAsk() || ChallengeCheckerRun.isRunning(geocode)) {
            return;
        }
        AndroidRxUtils.computationScheduler.scheduleDirect(() -> {
            STATUSES.remove(geocode);
            removeAll(TYPE, geocode);
            ChallengeCheckerQueue.toFront(geocode);
            GeocacheChangedBroadcastReceiver.sendBroadcast(geocode);
        });
    }

    /** fork-only, see branch feat/pgc-challenge-checker-run: stores the result of a run from c:geo, run now */
    static void storeRun(@NonNull final String geocode, final boolean qualifies) {
        final Status status = qualifies ? Status.QUALIFIES : Status.NOT_QUALIFIED;
        final String lastRun = LocalDateTime.now(ZoneOffset.UTC).format(LAST_RUN_FORMAT);
        STATUSES.put(geocode, new Known(status, parseLastRun(lastRun)));
        replaceAll(TYPE, geocode, status.code, 0, System.currentTimeMillis(), 0, lastRun, "", "", "");
    }

    /** stores Project-GC's answer for one challenge cache */
    static void store(@NonNull final String geocode, @NonNull final JsonNode cachedAnswerData) {
        final Status status = statusOf(cachedAnswerData);
        final String lastRun = latestRun(cachedAnswerData);
        STATUSES.put(geocode, new Known(status, parseLastRun(lastRun)));
        replaceAll(TYPE, geocode, status.code, 0, System.currentTimeMillis(), 0, lastRun, "", "", "");
    }

    /** called by DataStore.removeCaches, inside its transaction: the status goes with the cache */
    public static void remove(@NonNull final SQLiteDatabase db, @NonNull final Collection<String> geocodes) {
        for (final String geocode : geocodes) {
            STATUSES.remove(geocode);
            removeAll(db, TYPE, geocode);
        }
    }

    /**
     * The status of a /cached answer's data, one entry per checker the cache has with a verdict for the user:
     * qualifies if any checker says so, otherwise does not qualify if there is any verdict, otherwise unknown.
     */
    @NonNull
    @VisibleForTesting
    static Status statusOf(@NonNull final JsonNode data) {
        Status result = Status.UNKNOWN;
        for (final JsonNode run : data) {
            if (run.path("status").asBoolean(false)) {
                return Status.QUALIFIES;
            }
            result = Status.NOT_QUALIFIED;
        }
        return result;
    }

    /** a lastRun of Project-GC ("2026-12-01 10:00:00", UTC) in ms, 0 if empty or unreadable */
    @VisibleForTesting
    static long parseLastRun(@Nullable final String lastRun) {
        if (lastRun == null || lastRun.isEmpty()) {
            return 0;
        }
        try {
            return LocalDateTime.parse(lastRun, LAST_RUN_FORMAT).toInstant(ZoneOffset.UTC).toEpochMilli();
        } catch (DateTimeParseException e) {
            return 0;
        }
    }

    /** the latest lastRun of a /cached answer's data, empty if none */
    @NonNull
    @VisibleForTesting
    static String latestRun(@NonNull final JsonNode data) {
        String latest = "";
        for (final JsonNode run : data) {
            final String lastRun = run.path("lastRun").asText("");
            if (lastRun.compareTo(latest) > 0) {
                latest = lastRun;
            }
        }
        return latest;
    }
}
