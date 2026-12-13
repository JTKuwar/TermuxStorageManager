/*
 * Copyright (C) 2026 Termux Storage Manager contributors
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.termuxmanager.packages;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputEditText;
import com.termuxmanager.R;
import com.termuxmanager.database.AppDatabase;
import com.termuxmanager.database.HistoryDao;
import com.termuxmanager.integration.HelperProtocol;
import com.termuxmanager.integration.TermuxBridge;
import com.termuxmanager.models.PackageListResult;
import com.termuxmanager.utils.Formatters;
import com.termuxmanager.utils.SettingsRepository;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.Collections;
import java.util.List;

public final class PackagesFragment extends Fragment {
    private TextView summary;
    private TextView cache;
    private TextView empty;
    private RecyclerView list;
    private MaterialButton refresh;
    private MaterialButton clearCache;
    private TextInputEditText search;
    private PackageAdapter adapter;

    private TermuxBridge bridge;
    private HistoryDao historyDao;
    private SettingsRepository settings;
    private List<PackageListResult.PackageEntry> packages = Collections.emptyList();
    private long cacheBytes;
    private boolean loading;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        bridge = new TermuxBridge(requireContext());
        historyDao = new HistoryDao(AppDatabase.getInstance(requireContext()));
        settings = new SettingsRepository(requireContext());
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_packages, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        summary = view.findViewById(R.id.packages_summary);
        cache = view.findViewById(R.id.packages_cache);
        empty = view.findViewById(R.id.packages_empty);
        list = view.findViewById(R.id.packages_recycler);
        refresh = view.findViewById(R.id.button_packages_refresh);
        clearCache = view.findViewById(R.id.button_packages_clear_cache);
        search = view.findViewById(R.id.packages_search);

        adapter = new PackageAdapter(this::confirmRemove);
        list.setLayoutManager(new LinearLayoutManager(requireContext()));
        list.setAdapter(adapter);

        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                adapter.setQuery(s == null ? "" : s.toString());
                updateEmptyState();
            }
        });
        refresh.setOnClickListener(v -> load());
        clearCache.setOnClickListener(v -> confirmClearCache());
        load();
    }

    private void load() {
        if (loading) {
            return;
        }
        loading = true;
        refresh.setEnabled(false);
        clearCache.setEnabled(false);
        summary.setText(R.string.packages_loading);
        cache.setText("");
        empty.setVisibility(View.GONE);
        bridge.send(HelperProtocol.COMMAND_PACKAGE_LIST, new JSONObject(),
                TermuxBridge.LONG_TIMEOUT_MS, new TermuxBridge.Callback() {
                    @Override
                    public void onResponse(JSONObject response) {
                        if (!isAdded() || getView() == null) {
                            return;
                        }
                        loading = false;
                        refresh.setEnabled(true);
                        String error = HelperProtocol.responseError(response);
                        if (error != null) {
                            showFailure(error);
                            return;
                        }
                        PackageListResult result = PackageListResult.fromResponseData(
                                response.optJSONObject(HelperProtocol.FIELD_DATA));
                        if (!result.isValid()) {
                            showFailure(getString(R.string.error_invalid_response));
                            return;
                        }
                        render(result);
                    }

                    @Override
                    public void onFailure(String message) {
                        if (!isAdded() || getView() == null) {
                            return;
                        }
                        loading = false;
                        refresh.setEnabled(true);
                        showFailure(message);
                    }
                });
    }

    private void render(PackageListResult result) {
        packages = result.getPackages();
        cacheBytes = result.getCacheBytes();
        summary.setText(getString(R.string.packages_summary, result.getPackageCount(),
                Formatters.formatBytes(result.getTotalInstalledBytes())));
        cache.setText(getString(R.string.packages_cache,
                Formatters.formatBytes(cacheBytes)));
        adapter.setItems(packages);
        clearCache.setEnabled(cacheBytes > 0L);
        updateEmptyState();
    }

    private void updateEmptyState() {
        if (empty == null || list == null) {
            return;
        }
        boolean none = adapter.getItemCount() == 0;
        empty.setText(packages.isEmpty()
                ? R.string.packages_empty
                : R.string.packages_no_results);
        empty.setVisibility(none ? View.VISIBLE : View.GONE);
        list.setVisibility(none ? View.GONE : View.VISIBLE);
    }

    private void confirmRemove(PackageListResult.PackageEntry entry) {
        if (!entry.isRemovable()) {
            showMessage(getString(R.string.packages_remove_blocked, entry.getName()));
            return;
        }
        new AlertDialog.Builder(requireContext())
                .setTitle(getString(R.string.packages_remove_title, entry.getName()))
                .setMessage(getString(R.string.packages_remove_message, entry.getName(),
                        Formatters.formatBytes(entry.getSizeBytes())))
                .setNegativeButton(R.string.dialog_cancel, null)
                .setPositiveButton(R.string.packages_remove,
                        (dialog, which) -> removePackage(entry))
                .show();
    }

    private void removePackage(PackageListResult.PackageEntry entry) {
        JSONObject params = new JSONObject();
        try {
            params.put("confirm", true);
            params.put("name", entry.getName());
        } catch (JSONException e) {
            return;
        }
        setBusy(true);
        bridge.send(HelperProtocol.COMMAND_PACKAGE_REMOVE, params,
                TermuxBridge.LONG_TIMEOUT_MS, new TermuxBridge.Callback() {
                    @Override
                    public void onResponse(JSONObject response) {
                        if (!isAdded() || getView() == null) {
                            return;
                        }
                        String error = HelperProtocol.responseError(response);
                        if (error != null) {
                            setBusy(false);
                            showMessage(getString(R.string.packages_remove_failed, error));
                            return;
                        }
                        JSONObject data = response.optJSONObject(HelperProtocol.FIELD_DATA);
                        long freed = data == null ? 0L : data.optLong("freedBytes", 0L);
                        historyDao.insert("package", entry.getName(), entry.getSizeBytes(),
                                freed, true, true, "", false);
                        settings.applyCleanup(freed);
                        showMessage(getString(R.string.packages_removed, entry.getName(),
                                Formatters.formatBytes(freed)));
                        load();
                    }

                    @Override
                    public void onFailure(String message) {
                        if (!isAdded() || getView() == null) {
                            return;
                        }
                        setBusy(false);
                        showMessage(getString(R.string.packages_remove_failed, message));
                    }
                });
    }

    private void confirmClearCache() {
        if (cacheBytes <= 0L) {
            showMessage(getString(R.string.packages_no_cache));
            return;
        }
        final long bytes = cacheBytes;
        new AlertDialog.Builder(requireContext())
                .setTitle(R.string.packages_clear_cache_title)
                .setMessage(getString(R.string.packages_clear_cache_message,
                        Formatters.formatBytes(bytes)))
                .setNegativeButton(R.string.dialog_cancel, null)
                .setPositiveButton(R.string.packages_clear_cache,
                        (dialog, which) -> clearCache(bytes))
                .show();
    }

    private void clearCache(long bytes) {
        JSONObject params = new JSONObject();
        try {
            params.put("confirm", true);
        } catch (JSONException e) {
            return;
        }
        setBusy(true);
        bridge.send(HelperProtocol.COMMAND_PACKAGE_CLEAN_CACHE, params,
                TermuxBridge.LONG_TIMEOUT_MS, new TermuxBridge.Callback() {
                    @Override
                    public void onResponse(JSONObject response) {
                        if (!isAdded() || getView() == null) {
                            return;
                        }
                        String error = HelperProtocol.responseError(response);
                        if (error != null) {
                            setBusy(false);
                            showMessage(getString(R.string.packages_cache_clear_failed, error));
                            return;
                        }
                        JSONObject data = response.optJSONObject(HelperProtocol.FIELD_DATA);
                        long freed = data == null ? 0L : data.optLong("freedBytes", 0L);
                        historyDao.insert("cache", "APT cache", bytes, freed, true, true, "",
                                false);
                        settings.applyCleanup(freed);
                        showMessage(getString(R.string.packages_cache_cleared,
                                Formatters.formatBytes(freed)));
                        load();
                    }

                    @Override
                    public void onFailure(String message) {
                        if (!isAdded() || getView() == null) {
                            return;
                        }
                        setBusy(false);
                        showMessage(getString(R.string.packages_cache_clear_failed, message));
                    }
                });
    }

    private void setBusy(boolean busy) {
        if (refresh != null) {
            refresh.setEnabled(!busy);
        }
        if (clearCache != null) {
            clearCache.setEnabled(!busy && cacheBytes > 0L);
        }
    }

    private void showFailure(String message) {
        summary.setText(getString(R.string.packages_failed, message));
        showMessage(getString(R.string.packages_failed, message));
    }

    private void showMessage(String message) {
        if (isAdded() && getView() != null) {
            Snackbar.make(requireView(), message, Snackbar.LENGTH_LONG).show();
        }
    }

    @Override
    public void onDestroy() {
        if (bridge != null) {
            bridge.shutdown();
        }
        super.onDestroy();
    }
}
