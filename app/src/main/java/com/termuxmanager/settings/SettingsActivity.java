/*
 * Copyright (C) 2026 Termux Storage Manager contributors
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.termuxmanager.settings;

import android.Manifest;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.termuxmanager.BuildConfig;
import com.termuxmanager.R;
import com.termuxmanager.integration.HelperInfo;
import com.termuxmanager.integration.HelperInstaller;
import com.termuxmanager.integration.HelperPaths;
import com.termuxmanager.integration.HelperProtocol;
import com.termuxmanager.integration.IntegrationInspector;
import com.termuxmanager.integration.IntegrationReport;
import com.termuxmanager.integration.PairingManager;
import com.termuxmanager.integration.SharedStorage;
import com.termuxmanager.integration.TermuxBridge;
import com.termuxmanager.integration.TermuxLauncher;
import com.termuxmanager.integration.TokenStore;
import com.termuxmanager.models.ProtectedPath;
import com.termuxmanager.protectedpaths.ProtectedPathRepository;
import com.termuxmanager.utils.SettingsRepository;
import com.termuxmanager.work.MonitoringScheduler;

import org.json.JSONObject;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class SettingsActivity extends AppCompatActivity {
    private static final int REQUEST_RUN_COMMAND = 42;
    private static final int REQUEST_NOTIFICATIONS = 43;

    private SharedStorage storage;
    private TokenStore tokens;
    private PairingManager pairingManager;
    private ProtectedPathRepository protectedPaths;
    private SettingsRepository settings;
    private TermuxBridge bridge;
    private ExecutorService ioExecutor;

    private TextView integrationStatus;
    private LinearLayout protectedContainer;
    private MaterialSwitch weeklySwitch;
    private TextView versionView;

    private final ActivityResultLauncher<Uri> folderPicker =
            registerForActivityResult(new ActivityResultContracts.OpenDocumentTree(),
                    this::onFolderPicked);

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        setContentView(R.layout.activity_settings);
        applyInsets();

        storage = new SharedStorage(this);
        tokens = new TokenStore(this);
        pairingManager = new PairingManager(this);
        protectedPaths = new ProtectedPathRepository(this);
        settings = new SettingsRepository(this);
        bridge = new TermuxBridge(this);
        ioExecutor = Executors.newSingleThreadExecutor();

        MaterialToolbar toolbar = findViewById(R.id.settings_toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        integrationStatus = findViewById(R.id.settings_integration_status);
        protectedContainer = findViewById(R.id.protected_paths_container);
        weeklySwitch = findViewById(R.id.switch_weekly_scan);
        versionView = findViewById(R.id.settings_version);

        versionView.setText(getString(R.string.settings_version,
                BuildConfig.VERSION_NAME, HelperProtocol.PROTOCOL));

        findViewById(R.id.button_select_folder).setOnClickListener(v -> selectFolder());
        findViewById(R.id.button_install_helper).setOnClickListener(v -> installHelperEasy());
        findViewById(R.id.button_pair_helper).setOnClickListener(v -> pairHelper());
        findViewById(R.id.button_grant_permission).setOnClickListener(v -> grantRunCommand());
        findViewById(R.id.button_copy_setup).setOnClickListener(v ->
                copyToClipboard(getString(R.string.helper_setup_command_full)));
        findViewById(R.id.button_test_integration).setOnClickListener(v -> testIntegration());
        findViewById(R.id.button_open_termux).setOnClickListener(v -> openTermux());
        findViewById(R.id.button_add_protected).setOnClickListener(v -> showAddPathDialog());

        weeklySwitch.setChecked(settings.isWeeklyScanEnabled());
        weeklySwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            MonitoringScheduler.setEnabled(this, isChecked);
            if (isChecked) {
                requestNotificationPermissionIfNeeded();
            }
        });

        refresh();
    }

    private void applyInsets() {
        View root = findViewById(R.id.settings_root);
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, windowInsets) -> {
            Insets bars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return windowInsets;
        });
        ViewCompat.requestApplyInsets(root);
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    private void refresh() {
        refreshIntegration();
        refreshProtectedPaths();
        if (!tokens.isPaired()) {
            ioExecutor.execute(() -> {
                PairingManager.Result result = pairingManager.checkAcknowledgement();
                if (result.isOk()) {
                    runOnUiThread(this::refreshIntegration);
                }
            });
        }
    }

    private void refreshIntegration() {
        IntegrationReport report = IntegrationInspector.inspect(this);
        int label;
        switch (report.getStatus()) {
            case TERMUX_MISSING:
                label = R.string.integration_termux_missing;
                break;
            case FOLDER_MISSING:
                label = R.string.integration_folder_missing;
                break;
            case UNPAIRED:
                label = R.string.integration_status_unpaired;
                break;
            case READY:
            case READY_LIMITED:
                label = R.string.integration_status_ready;
                break;
            default:
                label = R.string.integration_status_error;
                break;
        }
        String text = getString(label) + " · " + report.getDetail();
        if (report.isPaired()) {
            text += System.lineSeparator() + "Termux " + report.getTermuxVersion()
                    + " · helper " + (report.getHelperVersion().isEmpty()
                    ? "unknown" : report.getHelperVersion());
        }
        integrationStatus.setText(text);
    }

    private void refreshProtectedPaths() {
        protectedContainer.removeAllViews();
        List<ProtectedPath> paths = protectedPaths.getAll();
        if (paths.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText(R.string.protected_none);
            empty.setTextAppearance(R.style.TextAppearance_TermuxManager_Body);
            protectedContainer.addView(empty);
            return;
        }
        for (ProtectedPath path : paths) {
            protectedContainer.addView(buildProtectedRow(path));
        }
    }

    private View buildProtectedRow(ProtectedPath protectedPath) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(0, dp(8), 0, dp(8));

        TextView pathView = new TextView(this);
        pathView.setText(protectedPath.getPath());
        pathView.setTypeface(Typeface.MONOSPACE);
        pathView.setTextColor(ContextCompat.getColor(this, R.color.tsm_text_primary));
        pathView.setTextSize(13f);
        row.addView(pathView, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        TextView description = new TextView(this);
        description.setText(protectedPath.getDescription());
        description.setTextAppearance(R.style.TextAppearance_TermuxManager_Body);
        row.addView(description, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        TextView remove = new TextView(this);
        remove.setText(R.string.action_remove);
        remove.setTextColor(ContextCompat.getColor(this, R.color.tsm_danger));
        remove.setGravity(Gravity.END);
        remove.setPadding(0, dp(6), 0, dp(6));
        remove.setOnClickListener(v -> confirmRemove(protectedPath));
        row.addView(remove, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        View divider = new View(this);
        divider.setBackgroundColor(ContextCompat.getColor(this, R.color.tsm_outline));
        LinearLayout wrapper = new LinearLayout(this);
        wrapper.setOrientation(LinearLayout.VERTICAL);
        wrapper.addView(row);
        wrapper.addView(divider, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(1)));
        return wrapper;
    }

    private void selectFolder() {
        try {
            folderPicker.launch(null);
        } catch (RuntimeException e) {
            toast(getString(R.string.integration_folder_permission_failed));
        }
    }

    private void onFolderPicked(@Nullable Uri uri) {
        if (uri == null) {
            return;
        }
        try {
            getContentResolver().takePersistableUriPermission(uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                            | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        } catch (SecurityException e) {
            toast(getString(R.string.integration_folder_permission_failed));
            return;
        }
        storage.setTreeUri(uri);
        if (!storage.ensureDirectories()) {
            toast(getString(R.string.integration_folder_permission_failed));
        } else {
            toast(getString(R.string.integration_folder_selected));
        }
        refreshIntegration();
    }

    private void installHelperEasy() {
        if (!TermuxLauncher.isTermuxInstalled(this)) {
            toast(getString(R.string.integration_termux_missing));
            return;
        }
        if (!storage.isConfigured()) {
            toast(getString(R.string.error_no_shared_folder));
            return;
        }
        View button = findViewById(R.id.button_install_helper);
        button.setEnabled(false);
        integrationStatus.setText(R.string.helper_install_busy);
        ioExecutor.execute(() -> {
            HelperInstaller.Result result = new HelperInstaller(this).copyAndPair();
            TermuxLauncher.Result launch = result.isOk()
                    ? TermuxLauncher.launchInstall(this) : null;
            runOnUiThread(() -> {
                button.setEnabled(true);
                if (!result.isOk()) {
                    toast(getString(R.string.helper_install_failed, result.getMessage()));
                    refresh();
                    return;
                }
                showEasyInstallDialog(launch != null && launch.isOk());
                refresh();
            });
        });
    }

    private void showEasyInstallDialog(boolean autoStarted) {
        String command = HelperPaths.EASY_INSTALL_COMMAND;
        String message = autoStarted
                ? getString(R.string.helper_install_auto_message, command)
                : getString(R.string.helper_install_manual_message, command);
        new AlertDialog.Builder(this)
                .setTitle(R.string.helper_install_dialog_title)
                .setMessage(message)
                .setPositiveButton(R.string.action_copy, (dialog, which) ->
                        copyToClipboard(command))
                .setNeutralButton(R.string.action_open_termux, (dialog, which) ->
                        openTermux())
                .setNegativeButton(R.string.dialog_ok, null)
                .show();
    }

    private void pairHelper() {
        ioExecutor.execute(() -> {
            PairingManager.Result result = pairingManager.pair();
            runOnUiThread(() -> {
                if (!result.isOk()) {
                    toast(getString(R.string.integration_pair_failed, result.getMessage()));
                    return;
                }
                showSetupDialog();
                refresh();
            });
        });
    }

    private void showSetupDialog() {
        String command = getString(R.string.helper_setup_command_full);
        new AlertDialog.Builder(this)
                .setTitle(R.string.setup_dialog_title)
                .setMessage(getString(R.string.setup_dialog_message, command))
                .setPositiveButton(R.string.action_copy, (dialog, which) ->
                        copyToClipboard(command))
                .setNeutralButton(R.string.action_open_termux, (dialog, which) ->
                        openTermux())
                .setNegativeButton(R.string.dialog_cancel, null)
                .show();
    }

    private void grantRunCommand() {
        if (!TermuxLauncher.isTermuxInstalled(this)) {
            toast(getString(R.string.integration_termux_missing));
            return;
        }
        if (TermuxLauncher.isRunCommandPermissionGranted(this)) {
            toast(getString(R.string.integration_permission_granted));
            return;
        }
        try {
            ActivityCompat.requestPermissions(this,
                    new String[]{HelperPaths.PERMISSION_RUN_COMMAND}, REQUEST_RUN_COMMAND);
        } catch (RuntimeException e) {
            showPermissionHelp();
        }
    }

    private void testIntegration() {
        if (!storage.isConfigured()) {
            toast(getString(R.string.error_no_shared_folder));
            return;
        }
        integrationStatus.setText(R.string.integration_testing);
        findViewById(R.id.button_test_integration).setEnabled(false);
        bridge.send(HelperProtocol.COMMAND_PING, new JSONObject(), new TermuxBridge.Callback() {
            @Override
            public void onResponse(JSONObject response) {
                findViewById(R.id.button_test_integration).setEnabled(true);
                String error = HelperProtocol.responseError(response);
                if (error != null) {
                    toast(getString(R.string.integration_test_failed, error));
                    refresh();
                    return;
                }
                HelperInfo info = HelperInfo.fromResponseData(
                        response.optJSONObject(HelperProtocol.FIELD_DATA));
                toast(getString(R.string.integration_test_ok,
                        info.getHelperVersion().isEmpty() ? "helper" : info.getHelperVersion(),
                        info.getTermuxVersion().isEmpty() ? "unknown" : info.getTermuxVersion()));
                refresh();
            }

            @Override
            public void onFailure(String message) {
                findViewById(R.id.button_test_integration).setEnabled(true);
                toast(getString(R.string.integration_test_failed, message));
                refresh();
            }
        });
    }

    private void showAddPathDialog() {
        EditText input = new EditText(this);
        input.setHint(R.string.protected_path_hint);
        input.setSingleLine(true);
        input.setTypeface(Typeface.MONOSPACE);
        FrameLayout container = new FrameLayout(this);
        int padding = dp(20);
        container.setPadding(padding, dp(8), padding, 0);
        container.addView(input, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT));

        new AlertDialog.Builder(this)
                .setTitle(R.string.protected_add_title)
                .setView(container)
                .setPositiveButton(R.string.action_add, (dialog, which) -> {
                    ProtectedPathRepository.AddResult result = protectedPaths.add(
                            input.getText().toString(), null, false);
                    toast(messageForAddResult(result));
                    if (result == ProtectedPathRepository.AddResult.ADDED) {
                        refreshProtectedPaths();
                    }
                })
                .setNegativeButton(R.string.dialog_cancel, null)
                .show();
    }

    private String messageForAddResult(ProtectedPathRepository.AddResult result) {
        switch (result) {
            case ADDED:
                return getString(R.string.protected_added);
            case ALREADY_EXISTS:
                return getString(R.string.protected_add_exists);
            case OUTSIDE_TERMUX:
                return getString(R.string.protected_add_outside);
            case INVALID_PATH:
                return getString(R.string.protected_add_invalid);
            default:
                return getString(R.string.protected_add_failed);
        }
    }

    private void confirmRemove(ProtectedPath protectedPath) {
        new AlertDialog.Builder(this)
                .setTitle(R.string.protected_remove_title)
                .setMessage(getString(R.string.protected_remove_message,
                        protectedPath.getPath()))
                .setPositiveButton(R.string.action_remove, (dialog, which) -> {
                    if (protectedPaths.remove(protectedPath.getId())) {
                        toast(getString(R.string.protected_removed));
                        refreshProtectedPaths();
                    } else {
                        toast(getString(R.string.protected_remove_failed));
                    }
                })
                .setNegativeButton(R.string.dialog_cancel, null)
                .show();
    }

    private void showPermissionHelp() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.integration_permission_help_title)
                .setMessage(getString(R.string.integration_permission_help_message,
                        getString(R.string.helper_process_command_full)))
                .setPositiveButton(R.string.action_open_termux, (dialog, which) ->
                        openTermux())
                .setNegativeButton(R.string.dialog_cancel, null)
                .show();
    }

    private void openTermux() {
        if (!TermuxLauncher.openTermux(this)) {
            toast(getString(R.string.integration_termux_missing));
        }
    }

    private void copyToClipboard(String text) {
        ClipboardManager manager = (ClipboardManager) getSystemService(
                Context.CLIPBOARD_SERVICE);
        if (manager != null) {
            manager.setPrimaryClip(ClipData.newPlainText("Termux Storage Manager", text));
            toast(getString(R.string.copied_to_clipboard));
        }
    }

    private void requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(this,
                Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.POST_NOTIFICATIONS},
                    REQUEST_NOTIFICATIONS);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_RUN_COMMAND) {
            boolean granted = grantResults.length > 0
                    && grantResults[0] == PackageManager.PERMISSION_GRANTED;
            toast(getString(granted ? R.string.integration_permission_granted
                    : R.string.integration_permission_denied));
            if (!granted) {
                showPermissionHelp();
            }
            refreshIntegration();
        }
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onDestroy() {
        if (bridge != null) {
            bridge.shutdown();
        }
        if (ioExecutor != null) {
            ioExecutor.shutdownNow();
        }
        super.onDestroy();
    }
}
