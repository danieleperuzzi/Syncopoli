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
import androidx.documentfile.provider.DocumentFile;
import androidx.fragment.app.Fragment;

import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import org.amoradi.syncopoli.models.BackupItem;
import org.amoradi.syncopoli.interfaces.IBackupHandler;
import org.amoradi.syncopoli.R;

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
    public void onAttach(Activity acc) {
        super.onAttach(acc);
        mHandler = (IBackupHandler) acc;
    }

    public void setBackupContent(BackupItem b) {
        mBackup = b;
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setHasOptionsMenu(true);
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        View v = inflater.inflate(R.layout.fragment_addbackupitem, container, false);

        Spinner v_dir = (Spinner) v.findViewById(R.id.addbackupitem_direction);
        TextInputEditText v_name = (TextInputEditText) v.findViewById(R.id.addbackupitem_name);
        TextInputLayout v_src_layout = (TextInputLayout) v.findViewById(R.id.addbackupitem_source_layout);
        TextInputEditText v_src = (TextInputEditText) v.findViewById(R.id.addbackupitem_source);
        TextInputEditText v_dst = (TextInputEditText) v.findViewById(R.id.addbackupitem_destination);
        TextInputEditText v_opts = (TextInputEditText) v.findViewById(R.id.addbackupitem_rsync_options);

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
            Toast.makeText(getActivity(), "No folder picker found", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onCreateOptionsMenu(Menu menu, MenuInflater inflater) {
        super.onCreateOptionsMenu(menu, inflater);
        menu.findItem(R.id.action_done).setVisible(true);
        menu.findItem(R.id.action_refresh).setVisible(false);
        menu.findItem(R.id.action_run).setVisible(false);
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        int id = item.getItemId();

        if (id == R.id.action_done) {
            BackupItem i = new BackupItem();

            View v = getView();

            EditText t = (EditText) v.findViewById(R.id.addbackupitem_source);
            i.source = t.getText().toString();

            t = (EditText) v.findViewById(R.id.addbackupitem_destination);
            i.destination = t.getText().toString();

            t = (EditText) v.findViewById(R.id.addbackupitem_name);
            i.name = t.getText().toString();

            t = (EditText) v.findViewById(R.id.addbackupitem_rsync_options);
            i.rsync_options = t.getText().toString();

            Spinner s = (Spinner) v.findViewById(R.id.addbackupitem_direction);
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
        } else {
            return super.onOptionsItemSelected(item);
        }

        return true;
    }
}
