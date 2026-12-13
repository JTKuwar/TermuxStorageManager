/*
 * Copyright (C) 2026 Termux Storage Manager contributors
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.termuxmanager.dashboard;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.snackbar.Snackbar;
import com.termuxmanager.MainActivity;
import com.termuxmanager.R;
import com.termuxmanager.analyzer.DeviceStorageAnalyzer;
import com.termuxmanager.database.AppDatabase;
import com.termuxmanager.database.HistoryDao;
import com.termuxmanager.integration.HelperProtocol;
import com.termuxmanager.integration.IntegrationInspector;
import com.termuxmanager.integration.IntegrationReport;
import com.termuxmanager.integration.IntegrationStatus;
import com.termuxmanager.integration.TermuxBridge;
import com.termuxmanager.models.ScanResult;
import com.termuxmanager.models.ScanStore;
import com.termuxmanager.models.StorageSnapshot;
import com.termuxmanager.protectedpaths.ProtectedPathRepository;
import com.termuxmanager.settings.SettingsActivity;
import com.termuxmanager.utils.Formatters;
import com.termuxmanager.utils.SettingsRepository;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class DashboardFragment extends Fragment {
    private TextView integrationStatus;
    private TextView deviceSummary;
    private TextView deviceAvailable;
    private LinearProgressIndicator deviceProgress;
    private DonutChartView donutChart;
    private TextView breakdownNote;
    private TextView termuxHomeValue;
    private TextView termuxPrefixValue;
    private TextView reclaimableValue;
    private TextView recoveredValue;
    private TextView protectedCountValue;
    private TextView lastScanValue;
    private View largestDirectoriesEmpty;
    private View largestDirectoriesContainer;
    private MaterialButton scanButton;

    private TermuxBridge bridge;
    private ProtectedPathRepository protectedPaths;
    private HistoryDao historyDao;
    private SettingsRepository settings;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        bridge = new TermuxBridge(requireContext());
        protectedPaths = new ProtectedPathRepository(requireContext());
        historyDao = new HistoryDao(AppDatabase.getInstance(requireContext()));
        settings = new SettingsRepository(requireContext());
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_dashboard, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        integrationStatus = view.findViewById(R.id.integration_status);
        deviceSummary = view.findViewById(R.id.device_storage_summary);
        deviceAvailable = view.findViewById(R.id.device_storage_available);
        deviceProgress = view.findViewById(R.id.device_storage_progress);
        donutChart = view.findViewById(R.id.storage_donut);
        breakdownNote = view.findViewById(R.id.storage_breakdown_note);
        termuxHomeValue = view.findViewById(R.id.termux_home_value);
        termuxPrefixValue = view.findViewById(R.id.termux_prefix_value);
        reclaimableValue = view.findViewById(R.id.reclaimable_value);
        recoveredValue = view.findViewById(R.id.recovered_value);
        protectedCountValue = view.findViewById(R.id.protected_count_value);
        lastScanValue = view.findViewById(R.id.last_scan_value);
        largestDirectoriesEmpty = view.findViewById(R.id.largest_directories_empty);
        largestDirectoriesContainer = view.findViewById(R.id.largest_directories_container);
        scanButton = view.findViewById(R.id.button_scan_now);

        view.findViewById(R.id.button_open_settings)
                .setOnClickListener(v -> openSettings());
        scanButton.setOnClickListener(this::runScan);
        view.findViewById(R.id.button_review_cleanup)
                .setOnClickListener(v -> selectTab(R.id.nav_cleanup));
        view.findViewById(R.id.button_protected)
                .setOnClickListener(v -> openSettings());
        view.findViewById(R.id.button_packages)
                .setOnClickListener(v -> selectTab(R.id.nav_packages));
        view.findViewById(R.id.button_history)
                .setOnClickListener(v -> selectTab(R.id.nav_history));

        donutChart.setTrackColor(ContextCompat.getColor(requireContext(), R.color.tsm_surface_high));
        refreshAll();
    }

    @Override
    public void onResume() {
        super.onResume();
        if (isAdded() && getView() != null) {
            refreshAll();
        }
    }

    private void refreshAll() {
        if (!isAdded() || getView() == null) {
            return;
        }
        refreshIntegration();
        refreshStorage();
    }

    private void refreshIntegration() {
        IntegrationReport report = IntegrationInspector.inspect(requireContext());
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
                label = R.string.integration_status_ready;
                break;
            case READY_LIMITED:
                label = R.string.integration_status_ready;
                break;
            default:
                label = R.string.integration_status_error;
                break;
        }
        String text = getString(label);
        if (!report.getDetail().isEmpty()) {
            text = text + " · " + report.getDetail();
        }
        integrationStatus.setText(text);
    }

    private void refreshStorage() {
        StorageSnapshot device = DeviceStorageAnalyzer.read();
        long total = device.getDeviceTotalBytes();
        long used = device.getDeviceUsedBytes();
        long available = device.getDeviceAvailableBytes();

        if (total > 0L) {
            deviceSummary.setText(getString(R.string.device_storage_used,
                    Formatters.formatBytes(used), Formatters.formatBytes(total)));
            deviceAvailable.setText(getString(R.string.device_storage_available,
                    Formatters.formatBytes(available)));
            int progress = (int) Math.round(used * 100.0 / total);
            deviceProgress.setProgressCompat(Math.max(0, Math.min(100, progress)), true);
        } else {
            deviceSummary.setText(R.string.unknown);
            deviceAvailable.setText(R.string.not_available);
            deviceProgress.setProgressCompat(0, false);
        }

        List<DonutChartView.Slice> slices = new ArrayList<>();
        if (total > 0L) {
            slices.add(new DonutChartView.Slice(getString(R.string.storage_used_short), used,
                    ContextCompat.getColor(requireContext(), R.color.tsm_primary)));
            slices.add(new DonutChartView.Slice(getString(R.string.storage_available_short),
                    available,
                    ContextCompat.getColor(requireContext(), R.color.tsm_surface_high)));
        }
        donutChart.setData(slices, total > 0L ? Formatters.formatPercent(used, total) : "—",
                getString(R.string.storage_used_short));

        long home = settings.getLastTermuxHome();
        long prefix = settings.getLastTermuxPrefix();
        long reclaimable = settings.getLastReclaimable();
        long lastScan = settings.getLastScanAt();
        termuxHomeValue.setText(home < 0L ? getString(R.string.unknown)
                : Formatters.formatBytes(home));
        termuxPrefixValue.setText(prefix < 0L ? getString(R.string.unknown)
                : Formatters.formatBytes(prefix));
        reclaimableValue.setText(reclaimable < 0L ? getString(R.string.unknown)
                : Formatters.formatBytes(reclaimable));
        recoveredValue.setText(Formatters.formatBytes(historyDao.getTotalRecovered()));
        protectedCountValue.setText(String.format(Locale.US, "%d", protectedPaths.count()));
        lastScanValue.setText(lastScan <= 0L ? getString(R.string.last_scan_never)
                : Formatters.formatDateTime(lastScan));

        if (lastScan <= 0L) {
            breakdownNote.setText(R.string.termux_not_scanned);
            largestDirectoriesEmpty.setVisibility(View.VISIBLE);
            largestDirectoriesContainer.setVisibility(View.GONE);
        } else {
            breakdownNote.setText(R.string.storage_breakdown_device_only);
        }
    }

    private void runScan(View anchor) {
        scanButton.setEnabled(false);
        Snackbar progress = Snackbar.make(anchor, R.string.scan_in_progress,
                Snackbar.LENGTH_INDEFINITE);
        progress.show();
        bridge.send(HelperProtocol.COMMAND_SCAN, new JSONObject(),
                TermuxBridge.LONG_TIMEOUT_MS, new TermuxBridge.Callback() {
                    @Override
                    public void onResponse(JSONObject response) {
                        progress.dismiss();
                        View current = getView();
                        if (!isAdded() || current == null) {
                            return;
                        }
                        scanButton.setEnabled(true);
                        String error = HelperProtocol.responseError(response);
                        if (error != null) {
                            Snackbar.make(current, getString(R.string.scan_failed, error),
                                    Snackbar.LENGTH_LONG).show();
                            return;
                        }
                        JSONObject data = response.optJSONObject(HelperProtocol.FIELD_DATA);
                        ScanResult result = ScanResult.fromResponseData(data);
                        if (!result.isValid()) {
                            Snackbar.make(current, getString(R.string.scan_failed,
                                    getString(R.string.error_invalid_response)),
                                    Snackbar.LENGTH_LONG).show();
                            return;
                        }
                        new ScanStore(requireContext()).save(data);
                        settings.saveScanSummary(result.getScannedAtEpochMillis(),
                                result.getReclaimableBytes(), result.getHomeBytes(),
                                result.getPrefixBytes());
                        refreshAll();
                        int text = result.getCandidateCount() == 0
                                ? R.string.scan_completed_none : R.string.scan_completed;
                        Snackbar.make(current,
                                getString(text, Formatters.formatBytes(
                                        result.getReclaimableBytes()),
                                        result.getCandidateCount()),
                                Snackbar.LENGTH_LONG).show();
                    }

                    @Override
                    public void onFailure(String message) {
                        progress.dismiss();
                        View current = getView();
                        if (!isAdded() || current == null) {
                            return;
                        }
                        scanButton.setEnabled(true);
                        Snackbar.make(current, getString(R.string.scan_failed, message),
                                Snackbar.LENGTH_LONG)
                                .setAction(R.string.action_settings, v -> openSettings())
                                .show();
                    }
                });
    }

    private void selectTab(int itemId) {
        if (getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).selectTab(itemId);
        }
    }

    private void openSettings() {
        startActivity(new Intent(requireContext(), SettingsActivity.class));
    }

    @Override
    public void onDestroy() {
        if (bridge != null) {
            bridge.shutdown();
        }
        super.onDestroy();
    }
}
