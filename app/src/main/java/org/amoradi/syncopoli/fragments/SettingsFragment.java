package org.amoradi.syncopoli.fragments;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuInflater;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;

import org.amoradi.syncopoli.R;
import org.amoradi.syncopoli.utils.CryptoUtils;

import java.io.InputStream;

public class SettingsFragment extends PreferenceFragmentCompat implements SharedPreferences.OnSharedPreferenceChangeListener {
    public final static String KEY_SERVER_ADDRESS = "pref_key_server_address";
    public final static String KEY_PROTOCOL = "pref_key_protocol";
    public final static String KEY_RSYNC_USERNAME = "pref_key_username";
    public final static String KEY_RSYNC_OPTIONS = "pref_key_options";
    public final static String KEY_PRIVATE_KEY = "pref_key_private_key";
    public final static String KEY_PORT = "pref_key_port";
    public final static String KEY_FREQUENCY = "pref_key_frequency";
    public final static String KEY_RSYNC_PASSWORD = "pref_key_rsync_password";
    public final static String KEY_WIFI_ONLY = "pref_key_wifi_only";

    private final ActivityResultLauncher<Intent> privateKeyPathLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.StartActivityForResult(),
                    result -> {
                        Intent data = result.getData();
                        if (result.getResultCode() == Activity.RESULT_OK && data != null) {
                            Uri uri = data.getData();
                            if (uri != null && getActivity() != null) {
                                try {
                                    InputStream inputStream = getActivity().getContentResolver().openInputStream(uri);
                                    if (inputStream != null) {
                                        CryptoUtils.saveEncryptedPrivateKey(getActivity(), inputStream);
                                        SharedPreferences sp = getPreferenceScreen().getSharedPreferences();
                                        if (sp != null) {
                                            sp.edit().putString(KEY_PRIVATE_KEY, "encrypted_key_stored").apply();
                                            onSharedPreferenceChanged(sp, KEY_PRIVATE_KEY);
                                            Toast.makeText(getActivity(), "Private key encrypted and saved", Toast.LENGTH_SHORT).show();
                                        }
                                    }
                                } catch (Exception e) {
                                    Toast.makeText(getActivity(), "Failed to save private key: " + e.getMessage(), Toast.LENGTH_LONG).show();
                                }
                            }
                        }
                    });

    @Override
    public void onSharedPreferenceChanged(SharedPreferences sharedPreferences, String key) {
        if (key.equals(KEY_WIFI_ONLY) || key.equals(KEY_RSYNC_PASSWORD)) {
            return;
        }
        Preference pref = findPreference(key);
        if (pref != null) {
            String summary = sharedPreferences.getString(key, "Not set");
            if (key.equals(KEY_PRIVATE_KEY)) {
                if (getActivity() != null && CryptoUtils.hasPrivateKey(getActivity())) {
                    summary = "Encrypted key saved";
                } else {
                    summary = "Not set";
                }
            } else if (summary == null || summary.isEmpty()) {
                summary = "Not set";
            }
            pref.setSummary(summary);
        }
    }

    @Override
    public void onCreatePreferences(@Nullable Bundle savedInstanceState, String rootKey) {
        addPreferencesFromResource(R.xml.settings);
        setHasOptionsMenu(true);

        Preference privateKeyPref = findPreference(KEY_PRIVATE_KEY);
        if (privateKeyPref != null) {
            privateKeyPref.setOnPreferenceClickListener(preference -> {
                openFilePicker();
                return true;
            });
        }

        initializeSummaries();
        getPreferenceScreen().getSharedPreferences().registerOnSharedPreferenceChangeListener(this);
    }

    @Override
    public void onCreateOptionsMenu(Menu menu, MenuInflater inflater) {
        super.onCreateOptionsMenu(menu, inflater);
        menu.findItem(R.id.menu_settings).setVisible(false);
        menu.findItem(R.id.action_done).setVisible(false);
        menu.findItem(R.id.action_refresh).setVisible(false);
        menu.findItem(R.id.action_run).setVisible(false);
    }

    private void initializeSummaries() {
        String[] keys = {KEY_SERVER_ADDRESS, KEY_PROTOCOL, KEY_RSYNC_USERNAME, KEY_RSYNC_OPTIONS,
                         KEY_PRIVATE_KEY, KEY_PORT, KEY_FREQUENCY};
        SharedPreferences sp = getPreferenceScreen().getSharedPreferences();

        for (String key : keys) {
            onSharedPreferenceChanged(sp, key);
        }
    }

    private void openFilePicker() {
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType("*/*");
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        try {
            privateKeyPathLauncher.launch(Intent.createChooser(intent, getString(R.string.pref_title_private_key)));
        } catch (android.content.ActivityNotFoundException ex) {
            Toast.makeText(getActivity(), "No file picker found", Toast.LENGTH_SHORT).show();
        }
    }
}
