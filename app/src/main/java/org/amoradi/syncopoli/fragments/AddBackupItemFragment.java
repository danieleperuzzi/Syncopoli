package org.amoradi.syncopoli.fragments;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.MenuHost;
import androidx.core.view.MenuProvider;
import androidx.documentfile.provider.DocumentFile;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.Lifecycle;

import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import org.amoradi.syncopoli.R;
import org.amoradi.syncopoli.interfaces.IBackupHandler;
import org.amoradi.syncopoli.models.BackupItem;

public class AddBackupItemFragment extends Fragment {
    IBackupHandler mHandler;
    BackupItem mBackup = null;

    private final ActivityResultLauncher<Intent> sourcePathLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.StartActivityForResult(),
                    result -> {
                        Intent data = result.getData();
                        if (result.getResultCode() == Activity.RESULT_OK && data != null) {
                            Uri treeUri = data.getData();
                            if (treeUri != null) {
                                int takeFlags = data.getFlags()
                                        & (Intent.FLAG_GRANT_READ_URI_PERMISSION
                                        | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
                                if (takeFlags == 0) {
                                    takeFlags = Intent.FLAG_GRANT_READ_URI_PERMISSION;
                                }

                                Context context = getContext();
                                if (context != null) {
                                    try {
                                        context.getContentResolver()
                                                .takePersistableUriPermission(treeUri, takeFlags);
                                    } catch (SecurityException e) {
                                        // Some providers do not grant persistable permissions
                                    }
                                }

                                // Store treeUri.toString() in your model/DB for background backups
                                String uriString = treeUri.toString();

                                // Display a human-readable label in the UI (fallback to the raw URI)
                                String displayText = uriString;
                                if (context != null) {
                                    DocumentFile dir = DocumentFile.fromTreeUri(context, treeUri);
                                    if (dir != null && dir.getName() != null) {
                                        displayText = dir.getName();
                                    }
                                }

                                View v = getView();
                                if (v != null) {
                                    TextInputEditText vSrc = v.findViewById(R.id.addbackupitem_source);
                                    if (vSrc != null) {
                                        vSrc.setText(displayText);
                                        vSrc.setTag(uriString);
                                    }
                                }
                            }
                        }
                    }
            );

    @Override
    public void onAttach(@NonNull Context context) {
        super.onAttach(context);
        if (context instanceof IBackupHandler) {
            mHandler = (IBackupHandler) context;
        }
    }

    public void setBackupContent(BackupItem b) {
        mBackup = b;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View v = inflater.inflate(R.layout.fragment_addbackupitem, container, false);

        Spinner v_dir = v.findViewById(R.id.addbackupitem_direction);
        TextInputEditText v_name = v.findViewById(R.id.addbackupitem_name);
        TextInputLayout v_src_layout = v.findViewById(R.id.addbackupitem_source_layout);
        TextInputEditText v_src = v.findViewById(R.id.addbackupitem_source);
        TextInputEditText v_dst = v.findViewById(R.id.addbackupitem_destination);
        TextInputEditText v_opts = v.findViewById(R.id.addbackupitem_rsync_options);

        v_src_layout.setEndIconOnClickListener(view -> openFolderPicker());

        if (mBackup != null) {
            if (mBackup.direction == BackupItem.Direction.OUTGOING) {
                v_dir.setSelection(1);
            } else {
                v_dir.setSelection(0);
            }

            v_name.setText(mBackup.name);
            v_src.setText(mBackup.source);
            v_dst.setText(mBackup.destination);
            v_opts.setText(mBackup.rsync_options);
        }

        return v;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        MenuHost menuHost = requireActivity();
        menuHost.addMenuProvider(new MenuProvider() {
            @Override
            public void onPrepareMenu(@NonNull Menu menu) {
                MenuItem done = menu.findItem(R.id.action_done);
                MenuItem refresh = menu.findItem(R.id.action_refresh);
                MenuItem run = menu.findItem(R.id.action_run);

                if (done != null) done.setVisible(true);
                if (refresh != null) refresh.setVisible(false);
                if (run != null) run.setVisible(false);
            }

            @Override
            public void onCreateMenu(@NonNull Menu menu, @NonNull MenuInflater menuInflater) {
                // Base menu is inflated by BackupActivity; adjust item visibility in onPrepareMenu.
                // Inflate here only if this fragment owns a dedicated menu resource.
            }

            @Override
            public boolean onMenuItemSelected(@NonNull MenuItem menuItem) {
                if (menuItem.getItemId() != R.id.action_done) {
                    return false;
                }
                saveBackupItem();
                return true;
            }
        }, getViewLifecycleOwner(), Lifecycle.State.RESUMED);
    }

    private void saveBackupItem() {
        View v = getView();
        if (v == null || mHandler == null) {
            return;
        }

        BackupItem i = new BackupItem();

        EditText t = v.findViewById(R.id.addbackupitem_source);
        Object tag = t.getTag();
        i.source = tag != null ? tag.toString() : t.getText().toString();

        t = v.findViewById(R.id.addbackupitem_destination);
        i.destination = t.getText().toString();

        t = v.findViewById(R.id.addbackupitem_name);
        i.name = t.getText().toString();

        t = v.findViewById(R.id.addbackupitem_rsync_options);
        i.rsync_options = t.getText().toString();

        Spinner s = v.findViewById(R.id.addbackupitem_direction);
        String dir = s.getSelectedItem().toString();

        if (dir.equals("Remote to local")) {
            i.direction = BackupItem.Direction.INCOMING;
        } else {
            i.direction = BackupItem.Direction.OUTGOING;
        }

        if (mBackup == null) {
            mHandler.addBackup(i);
        } else {
            mHandler.updateBackup(i);
        }
    }

    private void openFolderPicker() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        intent.addFlags(
                Intent.FLAG_GRANT_READ_URI_PERMISSION
                        | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                        | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
                        | Intent.FLAG_GRANT_PREFIX_URI_PERMISSION
        );
        try {
            sourcePathLauncher.launch(Intent.createChooser(intent, "Select Folder"));
        } catch (android.content.ActivityNotFoundException ex) {
            Context ctx = getContext();
            if (ctx != null) {
                Toast.makeText(ctx, "No folder picker found", Toast.LENGTH_SHORT).show();
            }
        }
    }
}