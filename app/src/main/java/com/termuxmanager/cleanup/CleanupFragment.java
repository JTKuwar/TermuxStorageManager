/*
 * Copyright (C) 2026 Termux Storage Manager contributors
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.termuxmanager.cleanup;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.snackbar.Snackbar;
import com.termuxmanager.R;
import com.termuxmanager.database.AppDatabase;
import com.termuxmanager.database.HistoryDao;
import com.termuxmanager.integration.HelperProtocol;
import com.termuxmanager.integration.TermuxBridge;
import com.termuxmanager.models.CleanupCandidate;
import com.termuxmanager.models.ScanResult;
import com.termuxmanager.models.ScanStore;
import com.termuxmanager.utils.Diagnostics;
import com.termuxmanager.utils.Formatters;
import com.termuxmanager.utils.SettingsRepository;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.LinkedHashMap;
import java.util.Map;

public final class CleanupFragment extends Fragment {
    private LinearLayout list;
    private TextView summary;
    private TextView empty;
    private MaterialButton previewButton;
    private MaterialButton selectAllButton;

    private final Map<String, Long> selected = new LinkedHashMap<>();
    private final Map<String, Long> available = new LinkedHashMap<>();
    private long totalAvailableBytes = 0L;

    private TermuxBridge bridge;
    private ScanStore scanStore;
    private HistoryDao historyDao;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        bridge = new TermuxBridge(requireContext());
        scanStore = new ScanStore(requireContext());
        historyDao = new HistoryDao(AppDatabase.getInstance(requireContext()));
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_cleanup, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        list = view.findViewById(R.id.cleanup_list);
        summary = view.findViewById(R.id.cleanup_summary);
        empty = view.findViewById(R.id.cleanup_empty);
        previewButton = view.findViewById(R.id.button_preview_cleanup);
        selectAllButton = view.findViewById(R.id.button_select_all);

        previewButton.setOnClickListener(v -> previewSelected());
        selectAllButton.setOnClickListener(v -> toggleSelectAll());
        view.findViewById(R.id.button_cleanup_rescan).setOnClickListener(v -> rescan());
        loadCandidates();
    }

    @Override
    public void onResume() {
        super.onResume();
        if (isAdded() && getView() != null) {
            loadCandidates();
        }
    }

    private void loadCandidates() {
        list.removeAllViews();
        selected.clear();
        available.clear();
        totalAvailableBytes = 0L;
        JSONObject data = scanStore.load();
        ScanResult result = data == null ? null : ScanResult.fromResponseData(data);
        if (result == null || result.getCandidates().isEmpty()) {
            summary.setText(R.string.cleanup_empty);
            empty.setVisibility(View.VISIBLE);
            setButtonsEnabled(false);
            return;
        }
        empty.setVisibility(View.GONE);
        long total = 0L;
        for (CleanupCandidate candidate : result.getCandidates()) {
            if (candidate.isSelectable()) {
                total += candidate.getSizeBytes();
                available.put(candidate.getPath(), candidate.getSizeBytes());
            }
            list.addView(buildRow(candidate));
        }
        totalAvailableBytes = total;
        updateSelectedSummary();
        setButtonsEnabled(!available.isEmpty());
    }

    private View buildRow(CleanupCandidate candidate) {
        LinearLayout row = new LinearLayout(requireContext());
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(dp(8), dp(8), dp(8), dp(8));

        CheckBox check = new CheckBox(requireContext());
        check.setText(candidate.getName() + " · " + Formatters.formatBytes(
                candidate.getSizeBytes()) + " · " + candidate.getSafetyLevel().getLabel());
        check.setTextAppearance(R.style.TextAppearance_TermuxManager_Body);
        check.setEnabled(candidate.isSelectable());
        check.setTag(candidate.getPath());
        check.setOnCheckedChangeListener((button, checked) -> {
            String path = (String) button.getTag();
            if (checked) {
                selected.put(path, candidate.getSizeBytes());
            } else {
                selected.remove(path);
            }
            updateSelectedSummary();
        });

        TextView pathView = new TextView(requireContext());
        pathView.setText(candidate.getPath());
        pathView.setTextAppearance(R.style.TextAppearance_TermuxManager_Mono);

        TextView detail = new TextView(requireContext());
        detail.setText(candidate.getConsequences().isEmpty()
                ? candidate.getReason()
                : candidate.getReason() + "\n" + candidate.getConsequences());
        detail.setTextAppearance(R.style.TextAppearance_TermuxManager_Body);

        row.addView(check);
        row.addView(pathView);
        row.addView(detail);
        return row;
    }

    private void updateSelectedSummary() {
        long bytes = 0L;
        for (Long value : selected.values()) {
            bytes += value;
        }
        if (selected.isEmpty()) {
            summary.setText(getString(R.string.cleanup_summary,
                    Formatters.formatBytes(totalAvailableBytes), available.size()));
        } else {
            summary.setText(getString(R.string.cleanup_selected, Formatters.formatBytes(bytes)));
        }
        previewButton.setEnabled(!selected.isEmpty());
    }

    private void toggleSelectAll() {
        boolean allSelected = !available.isEmpty() && selected.size() == available.size();
        for (int i = 0; i < list.getChildCount(); i++) {
            View row = list.getChildAt(i);
            if (row instanceof LinearLayout) {
                View first = ((LinearLayout) row).getChildAt(0);
                if (first instanceof CheckBox) {
                    ((CheckBox) first).setChecked(!allSelected);
                }
            }
        }
    }

    private void setButtonsEnabled(boolean enabled) {
        previewButton.setEnabled(enabled && !selected.isEmpty());
        selectAllButton.setEnabled(enabled);
    }

    private void previewSelected() {
        if (selected.isEmpty()) {
            Snackbar.make(requireView(), R.string.cleanup_none_selected,
                    Snackbar.LENGTH_LONG).show();
            return;
        }
        final JSONArray paths = new JSONArray();
        for (String path : selected.keySet()) {
            paths.put(path);
        }
        JSONObject params = new JSONObject();
        try {
            params.put("paths", paths);
        } catch (org.json.JSONException e) {
            return;
        }
        setBusy(true);
        bridge.send(HelperProtocol.COMMAND_CLEANUP_PREVIEW, params,
                TermuxBridge.LONG_TIMEOUT_MS, new TermuxBridge.Callback() {
                    @Override
                    public void onResponse(JSONObject response) {
                        try {
                            setBusy(false);
                            String error = HelperProtocol.responseError(response);
                            if (error != null) {
                                Snackbar.make(requireView(),
                                        getString(R.string.cleanup_preview_failed, error),
                                        Snackbar.LENGTH_LONG).show();
                                return;
                            }
                            JSONObject data = response.optJSONObject(HelperProtocol.FIELD_DATA);
                            long total = data == null ? 0L : data.optLong("totalBytes", 0L);
                            int count = data == null ? paths.length() : data.optInt("count", 0);
                            new AlertDialog.Builder(requireContext())
                                    .setTitle(R.string.cleanup_preview_title)
                                    .setMessage(getString(R.string.cleanup_preview_message,
                                            Formatters.formatBytes(total), count))
                                    .setNegativeButton(R.string.dialog_cancel, null)
                                    .setPositiveButton(R.string.cleanup_delete,
                                            (dialog, which) -> execute(paths))
                                    .show();
                        } catch (Throwable t) {
                            handleError(t);
                        }
                    }

                    @Override
                    public void onFailure(String message) {
                        try {
                            setBusy(false);
                            showMessage(getString(R.string.cleanup_preview_failed, message));
                        } catch (Throwable t) {
                            handleError(t);
                        }
                    }
                });
    }

    private void execute(JSONArray paths) {
        JSONObject params = new JSONObject();
        try {
            params.put("confirm", true);
            params.put("paths", paths);
        } catch (org.json.JSONException e) {
            return;
        }
        setBusy(true);
        bridge.send(HelperProtocol.COMMAND_CLEANUP_EXECUTE, params,
                TermuxBridge.LONG_TIMEOUT_MS, new TermuxBridge.Callback() {
                    @Override
                    public void onResponse(JSONObject response) {
                        try {
                            setBusy(false);
                            String error = HelperProtocol.responseError(response);
                            if (error != null) {
                                Snackbar.make(requireView(),
                                        getString(R.string.cleanup_failed, error),
                                        Snackbar.LENGTH_LONG).show();
                                return;
                            }
                            JSONObject data = response.optJSONObject(HelperProtocol.FIELD_DATA);
                            JSONArray deleted = data == null ? null : data.optJSONArray("deleted");
                            JSONArray failed = data == null ? null : data.optJSONArray("failed");
                            long recovered = data == null ? 0L : data.optLong("recoveredBytes", 0L);
                            int failedCount = failed == null ? 0 : failed.length();
                            if (deleted != null) {
                                for (int i = 0; i < deleted.length(); i++) {
                                    JSONObject item = deleted.optJSONObject(i);
                                    if (item == null) {
                                        continue;
                                    }
                                    historyDao.insert("cleanup", item.optString("path", ""),
                                            item.optLong("sizeBytes", 0L),
                                            item.optLong("sizeBytes", 0L), true, true, "", false);
                                }
                            }
                            new SettingsRepository(requireContext()).applyCleanup(recovered);
                            scanStore.clear();
                            loadCandidates();
                            Snackbar.make(requireView(),
                                    getString(R.string.cleanup_deleted,
                                            Formatters.formatBytes(recovered)),
                                    Snackbar.LENGTH_LONG).show();
                            if (failedCount > 0) {
                                Snackbar.make(requireView(),
                                        getString(R.string.cleanup_partial, failedCount),
                                        Snackbar.LENGTH_LONG).show();
                            }
                        } catch (Throwable t) {
                            handleError(t);
                        }
                    }

                    @Override
                    public void onFailure(String message) {
                        try {
                            setBusy(false);
                            showMessage(getString(R.string.cleanup_failed, message));
                        } catch (Throwable t) {
                            handleError(t);
                        }
                    }
                });
    }

    private void setBusy(boolean busy) {
        if (previewButton != null) {
            previewButton.setEnabled(!busy && !selected.isEmpty());
        }
        if (selectAllButton != null) {
            selectAllButton.setEnabled(!busy);
        }
    }

    private void showMessage(String message) {
        if (isAdded() && getView() != null) {
            Snackbar.make(requireView(), message, Snackbar.LENGTH_LONG).show();
        }
    }

    private void rescan() {
        if (getActivity() instanceof com.termuxmanager.MainActivity) {
            ((com.termuxmanager.MainActivity) getActivity()).selectTab(R.id.nav_dashboard);
        }
    }

    private void handleError(Throwable throwable) {
        if (!isAdded() || getView() == null) {
            return;
        }
        Diagnostics.record(requireContext(), "cleanup response", throwable);
        try {
            new AlertDialog.Builder(requireContext())
                    .setTitle(R.string.cleanup_failed_title)
                    .setMessage(throwable.toString()
                            + "\n\nDetails saved to setup/" + Diagnostics.CRASH_FILE)
                    .setPositiveButton(android.R.string.ok, null)
                    .show();
        } catch (Throwable ignored) {
            // The fragment may already be detached; the diagnostic file still helps.
        }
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
