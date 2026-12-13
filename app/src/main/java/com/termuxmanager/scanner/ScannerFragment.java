/*
 * Copyright (C) 2026 Termux Storage Manager contributors
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.termuxmanager.scanner;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.snackbar.Snackbar;
import com.termuxmanager.MainActivity;
import com.termuxmanager.R;
import com.termuxmanager.integration.HelperProtocol;
import com.termuxmanager.integration.TermuxBridge;
import com.termuxmanager.models.CleanupCandidate;
import com.termuxmanager.models.DirectoryEntry;
import com.termuxmanager.models.ScanResult;
import com.termuxmanager.models.ScanStore;
import com.termuxmanager.settings.SettingsActivity;
import com.termuxmanager.utils.Formatters;
import com.termuxmanager.utils.SettingsRepository;

import org.json.JSONObject;

public final class ScannerFragment extends Fragment {
    private TextView summary;
    private TextView meta;
    private LinearLayout candidates;
    private LinearLayout directories;
    private TextView empty;
    private MaterialButton rescan;

    private TermuxBridge bridge;
    private ScanStore scanStore;
    private SettingsRepository settings;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        bridge = new TermuxBridge(requireContext());
        scanStore = new ScanStore(requireContext());
        settings = new SettingsRepository(requireContext());
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_scanner, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        summary = view.findViewById(R.id.scanner_summary);
        meta = view.findViewById(R.id.scanner_meta);
        candidates = view.findViewById(R.id.scanner_candidates);
        directories = view.findViewById(R.id.scanner_dirs);
        empty = view.findViewById(R.id.scanner_empty);
        rescan = view.findViewById(R.id.button_scanner_rescan);
        rescan.setOnClickListener(v -> runScan());
        view.findViewById(R.id.button_scanner_cleanup).setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).selectTab(R.id.nav_cleanup);
            }
        });
        render();
    }

    @Override
    public void onResume() {
        super.onResume();
        if (isAdded() && getView() != null) {
            render();
        }
    }

    private void render() {
        ScanResult result = ScanResult.fromResponseData(loadData());
        candidates.removeAllViews();
        directories.removeAllViews();
        if (result == null || !result.isValid()) {
            summary.setText(R.string.scanner_empty);
            meta.setText("");
            empty.setVisibility(View.VISIBLE);
            rescan.setEnabled(true);
            return;
        }
        empty.setVisibility(View.GONE);
        summary.setText(getString(R.string.scanner_summary,
                Formatters.formatBytes(result.getHomeBytes()),
                Formatters.formatBytes(result.getPrefixBytes()),
                Formatters.formatBytes(result.getReclaimableBytes())));
        meta.setText(getString(R.string.scanner_meta,
                Formatters.formatDateTime(result.getScannedAtEpochMillis()),
                result.getHelperVersion(), result.getProtectedCount()));

        for (CleanupCandidate candidate : result.getCandidates()) {
            LinearLayout row = new LinearLayout(requireContext());
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(0, dp(6), 0, dp(6));
            TextView title = new TextView(requireContext());
            title.setText(getString(R.string.scanner_candidate_line, candidate.getName(),
                    Formatters.formatBytes(candidate.getSizeBytes()),
                    candidate.getSafetyLevel().getLabel()));
            title.setTextAppearance(R.style.TextAppearance_TermuxManager_Body);
            TextView path = new TextView(requireContext());
            path.setText(candidate.getPath());
            path.setTextAppearance(R.style.TextAppearance_TermuxManager_Mono);
            row.addView(title);
            row.addView(path);
            candidates.addView(row);
        }

        for (DirectoryEntry entry : result.getLargestDirectories()) {
            TextView row = new TextView(requireContext());
            row.setText(getString(R.string.scanner_directory_line, entry.getPath(),
                    Formatters.formatBytes(entry.getSizeBytes()), entry.getFileCount(),
                    entry.getDirectoryCount()));
            row.setTextAppearance(R.style.TextAppearance_TermuxManager_Mono);
            row.setPadding(0, dp(4), 0, dp(4));
            directories.addView(row);
        }
    }

    private JSONObject loadData() {
        return scanStore.load();
    }

    private void runScan() {
        rescan.setEnabled(false);
        Snackbar progress = Snackbar.make(requireView(), R.string.scan_in_progress,
                Snackbar.LENGTH_INDEFINITE);
        progress.show();
        bridge.send(HelperProtocol.COMMAND_SCAN, new JSONObject(),
                TermuxBridge.LONG_TIMEOUT_MS, new TermuxBridge.Callback() {
                    @Override
                    public void onResponse(JSONObject response) {
                        progress.dismiss();
                        if (!isAdded() || getView() == null) {
                            return;
                        }
                        rescan.setEnabled(true);
                        String error = HelperProtocol.responseError(response);
                        if (error != null) {
                            Snackbar.make(requireView(), getString(R.string.scan_failed, error),
                                    Snackbar.LENGTH_LONG).show();
                            return;
                        }
                        JSONObject data = response.optJSONObject(HelperProtocol.FIELD_DATA);
                        ScanResult result = ScanResult.fromResponseData(data);
                        if (!result.isValid()) {
                            Snackbar.make(requireView(), getString(R.string.scan_failed,
                                    getString(R.string.error_invalid_response)),
                                    Snackbar.LENGTH_LONG).show();
                            return;
                        }
                        scanStore.save(data);
                        settings.saveScanSummary(result.getScannedAtEpochMillis(),
                                result.getReclaimableBytes(), result.getHomeBytes(),
                                result.getPrefixBytes());
                        render();
                        Snackbar.make(requireView(), getString(R.string.scan_completed,
                                Formatters.formatBytes(result.getReclaimableBytes()),
                                result.getCandidateCount()), Snackbar.LENGTH_LONG).show();
                    }

                    @Override
                    public void onFailure(String message) {
                        progress.dismiss();
                        if (!isAdded() || getView() == null) {
                            return;
                        }
                        rescan.setEnabled(true);
                        Snackbar.make(requireView(), getString(R.string.scan_failed, message),
                                Snackbar.LENGTH_LONG)
                                .setAction(R.string.action_settings,
                                        v -> startActivity(new Intent(requireContext(),
                                                SettingsActivity.class)))
                                .show();
                    }
                });
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override
    public void onDestroy() {
        if (bridge != null) {
            bridge.shutdown();
        }
        super.onDestroy();
    }
}
