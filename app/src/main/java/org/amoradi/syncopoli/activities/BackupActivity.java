package org.amoradi.syncopoli.activities;

import android.accounts.Account;
import android.accounts.AccountManager;
import android.content.ContentResolver;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.preference.PreferenceManager;
import android.view.Menu;
import android.view.MenuItem;
import android.widget.Toast;

import androidx.annotation.LayoutRes;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentTransaction;
import androidx.lifecycle.LifecycleOwner;
import androidx.work.Constraints;
import androidx.work.Data;
import androidx.work.ExistingWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.OneTimeWorkRequest;
import androidx.work.WorkInfo;
import androidx.work.WorkManager;

import com.google.android.material.snackbar.Snackbar;

import org.amoradi.syncopoli.async.DownloadBinaryWorker;
import org.amoradi.syncopoli.fragments.SyncopoliFragmentFactory;
import org.amoradi.syncopoli.utils.BackupHandler;
import org.amoradi.syncopoli.models.BackupItem;
import org.amoradi.syncopoli.interfaces.IBackupHandler;
import org.amoradi.syncopoli.R;
import org.amoradi.syncopoli.fragments.SettingsFragment;
import org.amoradi.syncopoli.fragments.AddBackupItemFragment;
import org.amoradi.syncopoli.fragments.BackupListFragment;
import org.amoradi.syncopoli.fragments.BackupLogFragment;

import java.io.File;
import java.util.List;

public class BackupActivity extends AppCompatActivity implements IBackupHandler {
    private static final String TAG = "BackupActivity";

    public static final String SYNC_AUTHORITY = "org.amoradi.syncopoli.provider";
    public static final String SYNC_ACCOUNT_NAME = "Syncopoli Sync Account";
    public static final String SYNC_ACCOUNT_TYPE = "org.amoradi.syncopoli";

    Account mAccount;
    BackupHandler mBackupHandler;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        // must be set before onCreate
        getSupportFragmentManager().setFragmentFactory(new SyncopoliFragmentFactory(this));

        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_backup);

        mAccount = createSyncAccount(this);

        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(getApplicationContext());
        long freq = Long.parseLong(prefs.getString(SettingsFragment.KEY_FREQUENCY, "8"));

        // hours to seconds
        freq = freq * 3600;

        ContentResolver.addPeriodicSync(mAccount, SYNC_AUTHORITY, new Bundle(), freq);

        copyExecutables();

        mBackupHandler = new BackupHandler(this);

        if (savedInstanceState == null) {
            BackupListFragment f = (BackupListFragment) getSupportFragmentManager()
                    .getFragmentFactory()
                    .instantiate(getClassLoader(), BackupListFragment.class.getName());
            setCurrentFragment(f, false);
        }
    }

    @Override
    public void setContentView(@LayoutRes int layoutResId) {
        super.setContentView(layoutResId);
        Toolbar toolbar = (Toolbar) findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
    }

    public static Account createSyncAccount(Context ctx) {
        Account account = new Account(SYNC_ACCOUNT_NAME, SYNC_ACCOUNT_TYPE);
        AccountManager accountManager = AccountManager.get(ctx);
        if (accountManager.addAccountExplicitly(account, null, null)) {
            ContentResolver.setIsSyncable(account, SYNC_AUTHORITY, 1);
            ContentResolver.setSyncAutomatically(account, SYNC_AUTHORITY, true);
        }
        return account;
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        // add items to the action bar if present
        getMenuInflater().inflate(R.menu.backup, menu);
        menu.findItem(R.id.action_done).setVisible(false);
        menu.findItem(R.id.action_refresh).setVisible(true);
        menu.findItem(R.id.action_run).setVisible(true);
        return true;
    }

    public void syncBackups() {
        Snackbar.make(findViewById(R.id.backuplist_coordinator), "Running all sync tasks", Snackbar.LENGTH_SHORT).show();
        Bundle settingsBundle = new Bundle();
        settingsBundle.putBoolean(ContentResolver.SYNC_EXTRAS_MANUAL, true);
        settingsBundle.putBoolean(ContentResolver.SYNC_EXTRAS_EXPEDITED, true);
        ContentResolver.requestSync(mAccount, SYNC_AUTHORITY, settingsBundle);
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        // Handle action bar item clicks here. The action bar will
        // automatically handle clicks on the Home/Up button, so long
        // as you specify a parent activity in AndroidManifest.xml.
        int id = item.getItemId();
        if (id == R.id.action_run) {
            syncBackups();
        } else if (id == R.id.menu_settings) {
            setCurrentFragment(new SettingsFragment(), true);
        } else {
            return super.onOptionsItemSelected(item);
        }
        return true;
    }

    public int addBackup(BackupItem item) {
        if (mBackupHandler.addBackup(item) == BackupHandler.ERROR_EXISTS) {
            Toast.makeText(getApplicationContext(), "Profile '" + item.name + "' already exists", Toast.LENGTH_SHORT).show();
        }

        BackupListFragment f = new BackupListFragment();
        f.setBackupHandler(this);
        setCurrentFragment(f, true);
        return 0;
    }

    public int updateBackup(BackupItem item) {
        mBackupHandler.updateBackup(item);
        mBackupHandler.updateBackupList();

        BackupListFragment f = new BackupListFragment();
        f.setBackupHandler(this);
        setCurrentFragment(f, true);
        return 0;
    }

    public int removeBackup(BackupItem item) {
        int ret = mBackupHandler.removeBackup(item);
        if (ret == 0) {
            mBackupHandler.updateBackupList();
        }

        return ret;
    }

    public int editBackup(BackupItem item) {
        AddBackupItemFragment f = new AddBackupItemFragment();
        f.setBackupContent(item);
        getSupportFragmentManager().beginTransaction().replace(R.id.content_container, f).addToBackStack(null).commit();
        return 0;
    }

    public void updateBackupList() {
        mBackupHandler.updateBackupList();
    }

    public List<BackupItem> getBackups() {
        return mBackupHandler.getBackups();
    }

    public void updateBackupTimestamp(BackupItem b) {
        mBackupHandler.updateBackupTimestamp(b);
    }

    public int runBackup(BackupItem b) {
        syncBackups();
        return 0;
    }

    public void showLog(BackupItem b) {
        BackupLogFragment f = new BackupLogFragment();
        f.setBackupItem(b);
        setCurrentFragment(f, true);
    }


    private void setCurrentFragment(Fragment f, boolean stack) {
        FragmentTransaction transaction = getSupportFragmentManager().beginTransaction().replace(R.id.content_container, f);
        if (stack) {
            transaction.addToBackStack(null);
        }
        transaction.commit();
    }

    public void copyExecutables() {
        copyExecutable("rsync");
        copyExecutable("ssh");
    }

    public void copyExecutable(String filename) {
        File file = getFileStreamPath(filename);
        if (file.exists()) {
            return;
        }

        Constraints constraints = new Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build();

        Data inputData = new Data.Builder()
                .putString(DownloadBinaryWorker.KEY_FILENAME, filename)
                .build();

        OneTimeWorkRequest request = new OneTimeWorkRequest.Builder(DownloadBinaryWorker.class)
                .setConstraints(constraints)
                .setInputData(inputData)
                .build();

        WorkManager workManager = WorkManager.getInstance(this);
        workManager.enqueueUniqueWork(
                "download_binary_" + filename,
                ExistingWorkPolicy.REPLACE,
                request
        );

        workManager.getWorkInfoByIdLiveData(request.getId())
                .observe((LifecycleOwner) this, info -> {
                    if (info == null) {
                        return;
                    }
                    if (info.getState() == WorkInfo.State.SUCCEEDED) {
                        String path = info.getOutputData().getString(DownloadBinaryWorker.KEY_FILE_PATH);
                        Toast.makeText(this, "Ready: " + path, Toast.LENGTH_SHORT).show();
                    } else if (info.getState() == WorkInfo.State.FAILED) {
                        String err = info.getOutputData().getString(DownloadBinaryWorker.KEY_ERROR);
                        Toast.makeText(this, "Download Error: " + err, Toast.LENGTH_LONG).show();
                    }
                });
    }
}