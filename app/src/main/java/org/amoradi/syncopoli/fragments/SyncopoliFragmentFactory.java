package org.amoradi.syncopoli.fragments;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentFactory;

import org.amoradi.syncopoli.interfaces.IBackupHandler;

public class SyncopoliFragmentFactory extends FragmentFactory {

    private final IBackupHandler backupHandler;

    public SyncopoliFragmentFactory(IBackupHandler backupHandler) {
        this.backupHandler = backupHandler;
    }

    @NonNull
    @Override
    public Fragment instantiate(@NonNull ClassLoader classLoader, @NonNull String className) {
        Class<? extends Fragment> fragmentClass = loadFragmentClass(classLoader, className);

        if (fragmentClass == BackupListFragment.class) {
            BackupListFragment fragment = new BackupListFragment();
            fragment.setBackupHandler(backupHandler);
            return fragment;
        }
        if (fragmentClass == AddBackupItemFragment.class) {
            return new AddBackupItemFragment();
        }
        if (fragmentClass == BackupLogFragment.class) {
            return new BackupLogFragment();
        }
        if (fragmentClass == SettingsFragment.class) {
            return new SettingsFragment();
        }

        return super.instantiate(classLoader, className);
    }
}