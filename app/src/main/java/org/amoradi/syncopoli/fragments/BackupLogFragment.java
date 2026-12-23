package org.amoradi.syncopoli.fragments;

import android.content.Context;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.MenuHost;
import androidx.core.view.MenuProvider;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.Lifecycle;

import org.amoradi.syncopoli.R;
import org.amoradi.syncopoli.models.BackupItem;

import java.io.BufferedReader;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStreamReader;

public class BackupLogFragment extends Fragment {
    private BackupItem mBackupItem;

    public void setBackupItem(BackupItem b) {
        mBackupItem = b;
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View v = inflater.inflate(R.layout.fragment_backuplog, container, false);
        TextView logView = v.findViewById(R.id.backuplog_textview);
        if (mBackupItem != null) {
            logView.setText(getLogString(mBackupItem.logFileName));
        } else {
            logView.setText("mBackupItem is null");
        }
        return v;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        // Register a lifecycle-aware MenuProvider tied to the fragment view so menu items reset automatically on exit.
        MenuHost menuHost = requireActivity();
        menuHost.addMenuProvider(new MenuProvider() {
            @Override
            public void onPrepareMenu(@NonNull Menu menu) {
                MenuItem done = menu.findItem(R.id.action_done);
                MenuItem refresh = menu.findItem(R.id.action_refresh);
                MenuItem run = menu.findItem(R.id.action_run);

                if (done != null) done.setVisible(false);
                if (refresh != null) refresh.setVisible(true);
                if (run != null) run.setVisible(false);
            }

            @Override
            public void onCreateMenu(@NonNull Menu menu, @NonNull MenuInflater menuInflater) {
                // Base menu is inflated by BackupActivity; toggle visibility in onPrepareMenu.
            }

            @Override
            public boolean onMenuItemSelected(@NonNull MenuItem menuItem) {
                if (menuItem.getItemId() != R.id.action_refresh) {
                    return false;
                }
                refreshLog();
                return true;
            }
        }, getViewLifecycleOwner(), Lifecycle.State.RESUMED);
    }

    private void refreshLog() {
        View root = getView();
        if (root == null || mBackupItem == null) {
            return;
        }
        TextView logView = root.findViewById(R.id.backuplog_textview);
        ScrollView scrollView = root.findViewById(R.id.backuplog_scrollview);
        if (logView != null) {
            logView.setText(getLogString(mBackupItem.logFileName));
        }
        if (scrollView != null) {
            scrollView.post(() -> scrollView.fullScroll(View.FOCUS_DOWN));
        }
    }

    public String getLogString(String filename) {
        Context context = getContext();
        if (context == null || filename == null) {
            return "Log file not found.";
        }

        // Read only the actual number of characters returned to avoid trailing NUL bytes in the output.
        try (FileInputStream ins = context.getApplicationContext().openFileInput(filename);
             BufferedReader reader = new BufferedReader(new InputStreamReader(ins))) {
            char[] buffer = new char[4096];
            StringBuilder output = new StringBuilder();
            int read;
            while ((read = reader.read(buffer)) > 0) {
                output.append(buffer, 0, read);
            }
            return output.toString();
        } catch (FileNotFoundException e) {
            return "Log file not found.";
        } catch (IOException e) {
            e.printStackTrace();
            return "An error occurred while trying to read log file.";
        }
    }
}