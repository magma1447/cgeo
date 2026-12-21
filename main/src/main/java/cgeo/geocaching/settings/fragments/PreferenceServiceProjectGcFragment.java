package cgeo.geocaching.settings.fragments;

import cgeo.geocaching.R;
import cgeo.geocaching.connector.gc.GCLogin;
import cgeo.geocaching.projectgc.ChallengeCheckerStatus;
import cgeo.geocaching.projectgc.ProjectGcApi;
import cgeo.geocaching.settings.Settings;
import cgeo.geocaching.ui.ViewUtils;
import cgeo.geocaching.utils.AndroidRxUtils;
import cgeo.geocaching.utils.Log;
import cgeo.geocaching.utils.PreferenceUtils;
import cgeo.geocaching.utils.ShareUtils;

import android.content.DialogInterface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.widget.EditText;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.preference.CheckBoxPreference;
import androidx.preference.EditTextPreference;
import androidx.preference.EditTextPreferenceDialogFragmentCompat;
import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;

import com.google.mlkit.vision.barcode.common.Barcode;
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions;
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning;
import io.reactivex.rxjava3.android.schedulers.AndroidSchedulers;
import io.reactivex.rxjava3.core.Single;
import io.reactivex.rxjava3.disposables.CompositeDisposable;
import org.apache.commons.lang3.StringUtils;

/**
 * Fork-only, see branch feat/pgc-api: settings of the Project-GC service. The user ID is the numeric
 * geocaching.com user ID that c:geo learns at the geocaching.com login; the user only enters the access token,
 * typed, pasted or scanned from the QR code on project-gc.com/User/Settings.
 */
public class PreferenceServiceProjectGcFragment extends PreferenceFragmentCompat {

    /** the tag PreferenceFragmentCompat uses for its preference dialogs */
    private static final String DIALOG_TAG = "androidx.preference.PreferenceFragment.DIALOG";

    private final CompositeDisposable disposables = new CompositeDisposable();

    @Override
    public void onCreatePreferences(final Bundle savedInstanceState, final String rootKey) {
        setPreferencesFromResource(R.xml.preferences_services_project_gc, rootKey);

        final boolean inThisBuild = ProjectGcApi.isAvailableInThisBuild();
        final boolean gcActive = Settings.isGCConnectorActive();
        final CheckBoxPreference active = findPreference(getString(R.string.pref_connectorPgcActive));
        if (active != null && !(inThisBuild && gcActive)) {
            active.setEnabled(false);
            active.setSummary(inThisBuild ? R.string.settings_pgc_needs_gc : R.string.settings_pgc_not_in_build);
        }
        for (final int key : new int[]{R.string.pref_pgc_token, R.string.pref_fakekey_pgc_test}) {
            final Preference preference = findPreference(getString(key));
            if (preference != null) {
                preference.setEnabled(inThisBuild);
            }
        }

        final EditTextPreference token = findPreference(getString(R.string.pref_pgc_token));
        if (token != null) {
            token.setOnBindEditTextListener(editText -> {
                editText.setSingleLine(true);
                editText.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
            });
            token.setSummaryProvider(preference -> tokenSummary(((EditTextPreference) preference).getText()));
        }

        // fork-only, see branch feat/pgc-challenge-checker-status: turned on, fetch the challenge list if missing or old
        final Preference challengeCheckers = findPreference(getString(R.string.pref_pgc_challenge_checkers));
        if (challengeCheckers != null) {
            challengeCheckers.setOnPreferenceChangeListener((preference, newValue) -> {
                if (Boolean.TRUE.equals(newValue)) {
                    // posted: the new value is stored only after this listener returns
                    new Handler(Looper.getMainLooper()).post(ChallengeCheckerStatus::refreshListInBackground);
                }
                return true;
            });
        }

        PreferenceUtils.setOnPreferenceClickListener(findPreference(getString(R.string.pref_fakekey_pgc_test)), preference -> {
            testConnection(preference);
            return true;
        });
        PreferenceUtils.setOnPreferenceClickListener(findPreference(getString(R.string.pref_fakekey_pgc_website)), preference -> {
            ShareUtils.openUrl(getContext(), ProjectGcApi.SETTINGS_URL);
            return true;
        });
    }

    /** the token dialog gets "Scan QR code" as its neutral button, see {@link TokenDialogFragment} */
    @Override
    public void onDisplayPreferenceDialog(@NonNull final Preference preference) {
        if (preference instanceof EditTextPreference && getString(R.string.pref_pgc_token).equals(preference.getKey())) {
            if (getParentFragmentManager().findFragmentByTag(DIALOG_TAG) != null) {
                return;
            }
            final TokenDialogFragment dialog = TokenDialogFragment.forKey(preference.getKey());
            dialog.setTargetFragment(this, 0); // PreferenceDialogFragmentCompat finds its preference through it
            dialog.show(getParentFragmentManager(), DIALOG_TAG);
            return;
        }
        super.onDisplayPreferenceDialog(preference);
    }

    @Override
    public void onResume() {
        super.onResume();
        requireActivity().setTitle(R.string.settings_title_pgc);
        updateUserIdSummary();
        // not known yet: ask geocaching.com for it (the server parameters hold the profile code)
        disposables.add(fetchUserIdIfUnknown()
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(id -> updateUserIdSummary(), throwable -> Log.w("Project-GC: fetching the user ID failed", throwable)));
    }

    private void updateUserIdSummary() {
        final Preference userId = findPreference(getString(R.string.pref_fakekey_pgc_userid));
        if (userId != null) {
            final long id = Settings.getGCUserId();
            userId.setSummary(id > 0 ? getString(R.string.settings_pgc_userid_known, String.valueOf(id)) : getString(R.string.settings_pgc_userid_unknown));
        }
    }

    /** the known geocaching.com user ID, else the one geocaching.com gives while logged in (stored), else 0 */
    @NonNull
    private static Single<Long> fetchUserIdIfUnknown() {
        final long known = Settings.getGCUserId();
        if (known > 0 || !Settings.isGCConnectorActive()) {
            return Single.just(known);
        }
        return Single.fromCallable(() -> GCLogin.getInstance().fetchUserId()).subscribeOn(AndroidRxUtils.networkScheduler);
    }

    @Override
    public void onDestroy() {
        disposables.clear();
        super.onDestroy();
    }

    @NonNull
    private String tokenSummary(@Nullable final String token) {
        final String trimmed = StringUtils.trimToEmpty(token);
        // masked, only the last four characters shown
        return trimmed.isEmpty() ? getString(R.string.settings_pgc_token_not_set) : "****" + StringUtils.right(trimmed, 4);
    }

    /**
     * The token dialog: androidx's text dialog with "Scan QR code" as its neutral (bottom left) button, the
     * place other c:geo dialogs give their extra action. The scanned token fills the field, OK saves it.
     */
    public static class TokenDialogFragment extends EditTextPreferenceDialogFragmentCompat {

        @NonNull
        static TokenDialogFragment forKey(@NonNull final String key) {
            final TokenDialogFragment fragment = new TokenDialogFragment();
            final Bundle args = new Bundle(1);
            args.putString(ARG_KEY, key);
            fragment.setArguments(args);
            return fragment;
        }

        @Override
        protected void onPrepareDialogBuilder(@NonNull final AlertDialog.Builder builder) {
            super.onPrepareDialogBuilder(builder);
            // no listener here: set in onStart, so that the button does not close the dialog
            builder.setNeutralButton(R.string.settings_pgc_scan, null);
        }

        @Override
        public void onStart() {
            super.onStart();
            if (getDialog() instanceof AlertDialog) {
                final AlertDialog dialog = (AlertDialog) getDialog();
                final EditText field = dialog.findViewById(android.R.id.edit);
                dialog.getButton(DialogInterface.BUTTON_NEUTRAL).setOnClickListener(v -> scanInto(this, field));
            }
        }
    }

    /**
     * scans the QR code from project-gc.com/User/Settings, which holds just the token, using Play services, into
     * the dialog's field: the user sees it there and saves it with OK
     */
    private static void scanInto(@NonNull final Fragment fragment, @Nullable final EditText field) {
        if (field == null) {
            return;
        }
        final GmsBarcodeScannerOptions options = new GmsBarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build();
        GmsBarcodeScanning.getClient(fragment.requireContext(), options).startScan()
                .addOnSuccessListener(barcode -> {
                    final String scanned = StringUtils.trimToEmpty(barcode.getRawValue());
                    if (!scanned.isEmpty()) {
                        field.setText(scanned);
                        field.setSelection(scanned.length());
                    }
                })
                .addOnFailureListener(e -> {
                    Log.w("Project-GC: QR scan not available", e);
                    ViewUtils.showToast(fragment.getContext(), R.string.settings_pgc_scan_unavailable);
                });
    }

    /** /user confirms the credentials and gives the name; /test/pgc-plus decides the Plus membership */
    private void testConnection(@NonNull final Preference test) {
        test.setSummary(R.string.settings_pgc_test_running);
        disposables.add(fetchUserIdIfUnknown()
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(id -> {
                    updateUserIdSummary();
                    runTest(test);
                }, throwable -> runTest(test)));
    }

    private void runTest(@NonNull final Preference test) {
        // say what is missing: the token first, then the user ID (the app key is checked when the screen opens)
        if (StringUtils.isBlank(Settings.getPgcToken())) {
            test.setSummary(R.string.settings_pgc_test_no_token);
            return;
        }
        if (Settings.getGCUserId() <= 0) {
            test.setSummary(R.string.settings_pgc_test_no_userid);
            return;
        }
        if (!ProjectGcApi.hasCredentials()) {
            test.setSummary(R.string.settings_pgc_not_in_build);
            return;
        }
        disposables.add(ProjectGcApi.user()
                .flatMap(user -> user.isSuccessful()
                        ? ProjectGcApi.pgcPlus().map(plus -> new ProjectGcApi.Result[]{user, plus})
                        : Single.just(new ProjectGcApi.Result[]{user, null}))
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(results -> test.setSummary(testResult(results[0], results[1])),
                        throwable -> test.setSummary(getString(R.string.settings_pgc_test_failed, throwable.getMessage()))));
    }

    @NonNull
    private String testResult(@NonNull final ProjectGcApi.Result user, @Nullable final ProjectGcApi.Result plus) {
        if (!user.isSuccessful() || plus == null) {
            return getString(R.string.settings_pgc_test_failed, user.message());
        }
        ProjectGcApi.storeMembership(plus);
        final String name = user.data().path("name").asText("?");
        if (plus.code == 200) {
            // fork-only, see branch feat/pgc-challenge-checker-status: the challenge list, if missing or old
            ChallengeCheckerStatus.refreshListInBackground();
            final String expires = user.data().path("pgcMembershipExpiresAt").asText("");
            return expires.length() >= 10
                    ? getString(R.string.settings_pgc_test_ok_plus, name, expires.substring(0, 10))
                    : getString(R.string.settings_pgc_test_ok_plus_no_date, name);
        }
        if (plus.code == 403) {
            return getString(R.string.settings_pgc_test_ok_no_plus, name);
        }
        return getString(R.string.settings_pgc_test_ok_plus_unknown, name, plus.message());
    }
}
