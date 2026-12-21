package cgeo.geocaching.projectgc;

import cgeo.geocaching.CgeoApplication;
import cgeo.geocaching.connector.gc.GCUtils;
import cgeo.geocaching.settings.Settings;
import cgeo.geocaching.utils.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;
import androidx.annotation.WorkerThread;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.concurrent.TimeUnit;

import com.fasterxml.jackson.databind.JsonNode;
import org.apache.commons.io.FileUtils;
import org.apache.commons.lang3.StringUtils;

/**
 * Fork-only, see branch feat/pgc-challenge-checker-status: every geocache Project-GC classifies as a challenge
 * (GET /api/v1/challenges). Fetched at most once every 24 hours (the endpoint allows 10 requests a day), kept in a
 * file as one geocache ID per line, and looked up in memory as a sorted array.
 */
public final class ChallengeList {

    private static final String FILE_NAME = "pgc-challenges.txt";
    private static final long MAX_AGE = TimeUnit.HOURS.toMillis(24);

    /** sorted geocache IDs */
    private static volatile long[] ids = new long[0];

    private ChallengeList() {
        // utility class
    }

    /** whether Project-GC lists the geocache as a challenge; false until the list is loaded */
    public static boolean isChallenge(@Nullable final String geocode) {
        final long id = GCUtils.gcCodeToGcId(geocode);
        return id > 0 && Arrays.binarySearch(ids, id) >= 0;
    }

    /** loads the stored list, and fetches a new one if it is missing or older than 24 hours */
    @WorkerThread
    static void loadAndRefresh() {
        final File file = file();
        if (ids.length == 0 && file.exists()) {
            try {
                ids = parse(FileUtils.readFileToString(file, StandardCharsets.UTF_8));
                Log.d("Project-GC: " + ids.length + " challenge caches loaded");
            } catch (IOException e) {
                Log.w("Project-GC: reading the challenge list failed", e);
            }
        }
        if (ChallengeCheckerStatus.canAsk() && (!file.exists() || System.currentTimeMillis() - Settings.getPgcChallengesFetched() > MAX_AGE)) {
            fetch(file);
        }
    }

    @WorkerThread
    private static void fetch(@NonNull final File file) {
        try {
            final ProjectGcApi.Result result = ProjectGcApi.challenges().blockingGet();
            if (!result.isSuccessful()) {
                Log.w("Project-GC: fetching the challenge list failed: " + result.message());
                return;
            }
            final long[] fetched = idsOf(result.data());
            FileUtils.writeStringToFile(file, StringUtils.join(fetched, '\n'), StandardCharsets.UTF_8);
            ids = fetched;
            Settings.setPgcChallengesFetched(System.currentTimeMillis());
            Log.i("Project-GC: " + fetched.length + " challenge caches fetched");
        } catch (IOException | RuntimeException e) {
            Log.w("Project-GC: fetching the challenge list failed", e);
        }
    }

    @NonNull
    private static File file() {
        return new File(CgeoApplication.getInstance().getFilesDir(), FILE_NAME);
    }

    /** the sorted geocache IDs of a /api/v1/challenges answer's data */
    @NonNull
    @VisibleForTesting
    static long[] idsOf(@NonNull final JsonNode data) {
        final long[] result = new long[data.size()];
        int count = 0;
        for (final JsonNode challenge : data) {
            final long id = challenge.path("geocacheId").asLong(0);
            if (id > 0) {
                result[count++] = id;
            }
        }
        final long[] sorted = Arrays.copyOf(result, count);
        Arrays.sort(sorted);
        return sorted;
    }

    /** the sorted geocache IDs of the stored file, one per line */
    @NonNull
    @VisibleForTesting
    static long[] parse(@NonNull final String stored) {
        return Arrays.stream(StringUtils.split(stored, '\n')).mapToLong(line -> Long.parseLong(line.trim())).sorted().toArray();
    }

    @VisibleForTesting
    static void setIds(@NonNull final long[] sortedIds) {
        ids = sortedIds;
    }
}
