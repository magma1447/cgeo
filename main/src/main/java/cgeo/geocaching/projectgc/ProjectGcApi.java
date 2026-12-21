package cgeo.geocaching.projectgc;

import cgeo.geocaching.R;
import cgeo.geocaching.network.Network;
import cgeo.geocaching.network.Parameters;
import cgeo.geocaching.settings.Settings;
import cgeo.geocaching.utils.JsonUtils;
import cgeo.geocaching.utils.LocalizationUtils;
import cgeo.geocaching.utils.Log;
import cgeo.geocaching.utils.RxOkHttpUtils;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.concurrent.TimeUnit;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import com.fasterxml.jackson.databind.JsonNode;
import io.reactivex.rxjava3.core.Single;
import okhttp3.FormBody;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.math.NumberUtils;
import org.apache.commons.lang3.tuple.ImmutablePair;

/**
 * Fork-only, see branch feat/pgc-api: client for the Project-GC REST API.
 * <br>
 * Every request is signed with HMAC-SHA256, keyed with the app secret, over: app secret + unix time + user ID +
 * user token + endpoint path (without query). The app ID and secret come from keys.xml (private.properties), so
 * a build without them (the public nightly) cannot use the API. The user ID is the numeric geocaching.com user
 * ID, which c:geo learns at the geocaching.com login; the token is the user's own Project-GC access token.
 */
public final class ProjectGcApi {

    /** exactly this host: www.project-gc.com redirects here, and redirects drop the Authorization header */
    private static final String HOST = "https://project-gc.com";
    /**
     * Fork-only, see branch feat/pgc-challenge-checker-run: for running a checker, which may take a minute of CPU
     * on Project-GC and longer in real time; Cloudflare in front of it answers 524 after about 100 s, so c:geo
     * waits longer than that and always gets an answer. c:geo's own client gives up after 30 s.
     */
    private static final OkHttpClient RUN_CLIENT = new OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(120, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build();
    static final String PATH_USER = "/api/v1/user";
    static final String PATH_PGC_PLUS = "/api/v1/test/pgc-plus";
    static final String PATH_CHALLENGES = "/api/v1/challenges";
    /** where users find their user ID, access token and its QR code */
    public static final String SETTINGS_URL = "https://project-gc.com/User/Settings";

    private ProjectGcApi() {
        // utility class
    }

    /** the answer to a request: the HTTP status, and the JSON body if there was one */
    public static final class Result {
        public final int code;
        @Nullable private final JsonNode json;

        Result(final int code, @Nullable final JsonNode json) {
            this.code = code;
            this.json = json;
        }

        public boolean isSuccessful() {
            return code >= 200 && code < 300;
        }

        /** the response payload, a missing node if there is none */
        @NonNull
        public JsonNode data() {
            return json == null ? JsonUtils.mapper.missingNode() : json.path("data");
        }

        /** how long the server asks to wait before the next request (rateLimit.waitFor), 0 if it does not */
        public long waitForSeconds() {
            return json == null ? 0 : Math.max(0, json.path("rateLimit").path("waitFor").asLong(0));
        }

        /** the server's message (e.g. "Invalid signature."), or the HTTP status if it sent none */
        @NonNull
        public String message() {
            final String message = json == null ? null : json.path("status").path("message").asText(null);
            return StringUtils.isNotBlank(message) ? message : "HTTP " + code;
        }
    }

    /** whether this build has a Project-GC app ID and secret; the public nightly has none */
    public static boolean isAvailableInThisBuild() {
        return appId() > 0 && StringUtils.isNotBlank(appSecret());
    }

    /** whether a request can be made: app ID and secret, the geocaching.com user ID and the user's token */
    public static boolean hasCredentials() {
        return isAvailableInThisBuild() && Settings.getGCUserId() > 0 && StringUtils.isNotBlank(Settings.getPgcToken());
    }

    /** whether the service is in use: credentials, and both Project-GC and geocaching.com are active */
    public static boolean isActive() {
        return hasCredentials() && Settings.isPgcConnectorActive() && Settings.isGCConnectorActive();
    }

    /** the user as Project-GC knows them (data.name, data.pgcMembershipExpiresAt); needs no Plus membership */
    @NonNull
    public static Single<Result> user() {
        return get(PATH_USER);
    }

    /** answers 200 with a Project-GC Plus membership, 403 without one */
    @NonNull
    public static Single<Result> pgcPlus() {
        return get(PATH_PGC_PLUS);
    }

    /** fork-only, see branch feat/pgc-challenge-checker-status: every challenge cache, as data[].geocacheId and .gccode */
    @NonNull
    public static Single<Result> challenges() {
        return get(PATH_CHALLENGES);
    }

    /**
     * Fork-only, see branch feat/pgc-metadata: Project-GC's metadata of one cache: data.elevation (m), region, county,
     * isChallenge, favoritePointsWilson (all but isChallenge may be null). Plus; 20 a minute, 500 a day.
     */
    @NonNull
    public static Single<Result> pgcMetadata(@NonNull final String geocode) {
        return get(pgcMetadataPath(geocode));
    }

    @NonNull
    static String pgcMetadataPath(@NonNull final String geocode) {
        return "/api/v1/geocache/pgc-metadata/gccode:" + geocode;
    }

    /** the user's cached checker results for one challenge cache: data[] of tagId, lastRun, status (true = qualifies) */
    @NonNull
    public static Single<Result> challengeCheckerCached(@NonNull final String geocode) {
        return get(challengeCheckerCachedPath(geocode, Settings.getGCUserId()));
    }

    @NonNull
    static String challengeCheckerCachedPath(@NonNull final String geocode, final long userId) {
        return "/api/v1/challenge-checker/gccode:" + geocode + "/prcode:" + userId + "/cached";
    }

    /** stores the Plus membership from a /test/pgc-plus answer; other answers than 200 and 403 change nothing */
    public static void storeMembership(@NonNull final Result pgcPlus) {
        if (pgcPlus.code == 200) {
            Settings.setPgcPlus(true);
        } else if (pgcPlus.code == 403) {
            Settings.setPgcPlus(false);
        }
    }

    /** on app start: refreshes the stored Plus membership, if the service is in use */
    public static void refreshMembershipInBackground() {
        if (!isActive()) {
            return;
        }
        //noinspection ResultOfMethodCallIgnored - fire and forget, the result is stored
        pgcPlus().subscribe(ProjectGcApi::storeMembership,
                throwable -> Log.d("Project-GC: membership check failed: " + throwable.getMessage()));
    }

    @NonNull
    private static Single<Result> get(@NonNull final String path) {
        return Network.getRequest(HOST + path, null, headers(path)).map(ProjectGcApi::toResult);
    }

    /** the headers of a signed request */
    @NonNull
    private static Parameters headers(@NonNull final String path) {
        final long userId = Settings.getGCUserId();
        final String token = Settings.getPgcToken();
        final long unixtime = System.currentTimeMillis() / 1000;
        return new Parameters(
                "Accept", "application/json",
                "Authorization", "Bearer " + token,
                "X-App-ID", String.valueOf(appId()),
                "X-User-ID", String.valueOf(userId),
                "X-Unixtime", String.valueOf(unixtime),
                "X-Signature", signature(appSecret(), unixtime, userId, token, path));
    }

    /**
     * Fork-only, see branch feat/pgc-challenge-checker-run: runs the challenge checker of a cache for the user. The
     * answer's data.status is true if the user qualifies. Errors: 404 no checker, 409 another checker of the user is
     * running, 429 rate limit or quota, 403 refused, 500 the checker failed (timed out, script error).
     */
    @NonNull
    public static Single<Result> runChallengeChecker(@NonNull final String geocode) {
        final String path = challengeCheckerRunPath(geocode, Settings.getGCUserId());
        final Request.Builder request = new Request.Builder().url(HOST + path).post(new FormBody.Builder().build());
        for (final ImmutablePair<String, String> header : headers(path)) {
            request.header(header.left, header.right);
        }
        return RxOkHttpUtils.request(RUN_CLIENT, request.build()).map(ProjectGcApi::toResult);
    }

    @NonNull
    static String challengeCheckerRunPath(@NonNull final String geocode, final long userId) {
        return "/api/v1/challenge-checker/gccode:" + geocode + "/prcode:" + userId + "/check";
    }

    @NonNull
    private static Result toResult(@NonNull final Response response) {
        try (ResponseBody body = response.body()) {
            JsonNode json = null;
            try {
                json = JsonUtils.reader.readTree(body.string());
            } catch (IOException e) {
                Log.d("Project-GC: no JSON in the answer to " + response.request().url().encodedPath());
            }
            return new Result(response.code(), json);
        }
    }

    /** HMAC-SHA256, keyed with the app secret, of app secret + unix time + user ID + token + path, as lowercase hex */
    @NonNull
    static String signature(@NonNull final String appSecret, final long unixtime, final long userId, @NonNull final String token, @NonNull final String path) {
        try {
            final Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(appSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            final byte[] digest = mac.doFinal((appSecret + unixtime + userId + token + path).getBytes(StandardCharsets.UTF_8));
            final StringBuilder hex = new StringBuilder(digest.length * 2);
            for (final byte b : digest) {
                hex.append(Character.forDigit((b >> 4) & 0xF, 16)).append(Character.forDigit(b & 0xF, 16));
            }
            return hex.toString();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HmacSHA256 is not available", e);
        }
    }

    private static long appId() {
        return NumberUtils.toLong(StringUtils.trim(LocalizationUtils.getPlainString(R.string.pgc_app_id)), 0);
    }

    @NonNull
    private static String appSecret() {
        return StringUtils.trimToEmpty(LocalizationUtils.getPlainString(R.string.pgc_app_secret));
    }
}
