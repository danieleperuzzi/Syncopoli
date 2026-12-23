package org.amoradi.syncopoli.fragments;

import android.content.Context;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.MenuHost;
import androidx.core.view.MenuProvider;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.Lifecycle;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.floatingactionbutton.FloatingActionButton;

import org.amoradi.syncopoli.R;
import org.amoradi.syncopoli.adapters.BackupAdapter;
import org.amoradi.syncopoli.interfaces.IBackupHandler;
import org.amoradi.syncopoli.models.BackupItem;
import org.amoradi.syncopoli.utils.DividerItemDecoration;

import java.util.List;

public class BackupListFragment extends Fragment {
    private List<BackupItem> mBackupItems;
    private IBackupHandler mBackupHandler;
    private BackupAdapter mAdapter;

    @Override
    public void onAttach(@NonNull Context context) {
        super.onAttach(context);
        if (context instanceof IBackupHandler) {
            mBackupHandler = (IBackupHandler) context;
        }
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View v = inflater.inflate(R.layout.fragment_backuplist, container, false);

        Context context = requireContext();
        RecyclerView recyclerView = v.findViewById(R.id.recyclerview_backup);
        recyclerView.setHasFixedSize(true);
        recyclerView.setLayoutManager(new LinearLayoutManager(context));

        mAdapter = new BackupAdapter(mBackupHandler, context);
        recyclerView.setAdapter(mAdapter);

        recyclerView.addItemDecoration(
                new DividerItemDecoration(context, DividerItemDecoration.VERTICAL_LIST)
        );

        FloatingActionButton fab = v.findViewById(R.id.fab);
        if (fab != null) {
            fab.setOnClickListener(view -> {
                AddBackupItemFragment f = new AddBackupItemFragment();
                if (mBackupHandler != null) {
                    f.mHandler = mBackupHandler;
                }
                getParentFragmentManager()
                        .beginTransaction()
                        .replace(R.id.content_container, f)
                        .addToBackStack(null)
                        .commit();
            });
        }
        return v;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        // Register a lifecycle-aware MenuProvider tied to the fragment view so menu state resets on exit.
        MenuHost menuHost = requireActivity();
        menuHost.addMenuProvider(new MenuProvider() {
            @Override
            public void onPrepareMenu(@NonNull Menu menu) {
                MenuItem done = menu.findItem(R.id.action_done);
                MenuItem refresh = menu.findItem(R.id.action_refresh);
                MenuItem run = menu.findItem(R.id.action_run);

                if (done != null) done.setVisible(false);
                if (refresh != null) refresh.setVisible(true);
                if (run != null) run.setVisible(true);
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
                refreshBackupList();
                return true;
            }
        }, getViewLifecycleOwner(), Lifecycle.State.RESUMED);
    }

    private void refreshBackupList() {
        if (mBackupHandler == null || mAdapter == null) {
            return;
        }
        mBackupHandler.updateBackupList();
        mBackupItems = mBackupHandler.getBackups();
        mAdapter.notifyDataSetChanged();
    }

    public void setBackupHandler(IBackupHandler handler) {
        mBackupHandler = handler;
    }
}