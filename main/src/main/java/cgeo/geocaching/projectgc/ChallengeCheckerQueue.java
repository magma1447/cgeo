package cgeo.geocaching.projectgc;

import cgeo.geocaching.service.GeocacheChangedBroadcastReceiver;
import cgeo.geocaching.utils.Log;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.LinkedBlockingDeque;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Fork-only, see branch feat/pgc-challenge-checker-status: asks Project-GC for the user's challenge checker status
 * of one challenge cache after another (GET .../challenge-checker/gccode:{gc}/prcode:{user}/cached).
 * <br>
 * Newest first, so that the caches on the map right now come first. c:geo does no rate limiting of its own: when
 * Project-GC answers 429, the queue pauses for as long as the answer's rateLimit.waitFor says, and the map shows
 * an icon meanwhile (see {@link #pausedUntil()}). Each geocode is asked
 * at most once per app run unless its answer is stored and later forgotten (refresh).
 */
public final class ChallengeCheckerQueue {

    private static final long RETRY_AFTER_ERROR_SECONDS = 60;
    /** cap on the server's waitFor, which can be huge (Project-GC's own test endpoint) */
    private static final long MAX_PAUSE_SECONDS = 3600;

    private static final LinkedBlockingDeque<String> QUEUE = new LinkedBlockingDeque<>();
    /** queued, being asked, or given up on in this app run */
    private static final Set<String> SEEN = ConcurrentHashMap.newKeySet();
    private static final AtomicBoolean RUNNING = new AtomicBoolean(false);
    /** when a rate-limit pause ends, in ms; 0 while there is none */
    private static final MutableLiveData<Long> PAUSED_UNTIL = new MutableLiveData<>(0L);
    /** the geocode being asked right now, guarded by QUEUE */
    private static String inFlight;

    private ChallengeCheckerQueue() {
        // utility class
    }

    /** queues a challenge cache, first in line; nothing if it was queued before in this app run */
    static void add(@NonNull final String geocode) {
        if (SEEN.add(geocode)) {
            toFront(geocode);
        }
    }

    /**
     * Puts a cache first in line, also one asked before in this app run (popup, refresh); nothing while it is being
     * asked. Later, running a checker from c:geo has to take its cache out of the queue instead.
     */
    static void toFront(@NonNull final String geocode) {
        SEEN.add(geocode);
        synchronized (QUEUE) {
            if (geocode.equals(inFlight)) {
                return;
            }
            QUEUE.remove(geocode);
            QUEUE.addFirst(geocode);
        }
        if (RUNNING.compareAndSet(false, true)) {
            final Thread worker = new Thread(ChallengeCheckerQueue::work, "pgc-challenge-checker-queue");
            worker.setDaemon(true);
            worker.start();
        }
    }

    /** when the current rate-limit pause ends (System.currentTimeMillis()), 0 while there is none */
    @NonNull
    public static LiveData<Long> pausedUntil() {
        return PAUSED_UNTIL;
    }


    /** fork-only, see branch feat/pgc-challenge-checker-run: a cache whose checker runs leaves the queue */
    static void remove(@NonNull final String geocode) {
        synchronized (QUEUE) {
            QUEUE.remove(geocode);
        }
    }

    private static void work() {
        while (true) {
            final String geocode;
            try {
                geocode = QUEUE.takeFirst();
                synchronized (QUEUE) {
                    inFlight = geocode;
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                RUNNING.set(false);
                return;
            }
            final long pauseSeconds = ask(geocode);
            synchronized (QUEUE) {
                inFlight = null;
            }
            if (pauseSeconds > 0) {
                try {
                    Thread.sleep(TimeUnit.SECONDS.toMillis(pauseSeconds));
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    PAUSED_UNTIL.postValue(0L);
                    RUNNING.set(false);
                    return;
                }
                PAUSED_UNTIL.postValue(0L);
            }
        }
    }

    /** asks for one geocode; returns how many seconds to pause before the next request */
    private static long ask(@NonNull final String geocode) {
        if (!ChallengeCheckerStatus.canAsk()) {
            return 0; // turned off or no longer set up: drop it, it stays in SEEN for this app run
        }
        try {
            final ProjectGcApi.Result result = ProjectGcApi.challengeCheckerCached(geocode).blockingGet();
            if (result.isSuccessful()) {
                ChallengeCheckerStatus.store(geocode, result.data());
                GeocacheChangedBroadcastReceiver.sendBroadcast(geocode); // the map redraws its marker
                return 0;
            }
            if (result.code == 429) {
                synchronized (QUEUE) {
                    QUEUE.remove(geocode);
                    QUEUE.addFirst(geocode);
                }
                final long pause = Math.min(MAX_PAUSE_SECONDS, Math.max(1, result.waitForSeconds()));
                PAUSED_UNTIL.postValue(System.currentTimeMillis() + TimeUnit.SECONDS.toMillis(pause));
                return pause;
            }
            if (result.code == 401 || result.code == 403) {
                // credentials or membership: every other request would fail the same way
                Log.w("Project-GC: challenge checker status refused (" + result.message() + "), queue emptied");
                QUEUE.clear();
                return 0;
            }
            Log.w("Project-GC: challenge checker status of " + geocode + " failed: " + result.message());
            return 0;
        } catch (RuntimeException e) {
            Log.w("Project-GC: challenge checker status of " + geocode + " failed, retrying later", e);
            synchronized (QUEUE) {
                if (!QUEUE.contains(geocode)) {
                    QUEUE.addLast(geocode);
                }
            }
            return RETRY_AFTER_ERROR_SECONDS;
        }
    }
}
