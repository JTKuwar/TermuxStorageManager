/*
 * Copyright (C) 2026 Termux Storage Manager contributors
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.termuxmanager.history;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.termuxmanager.R;
import com.termuxmanager.database.AppDatabase;
import com.termuxmanager.database.HistoryDao;
import com.termuxmanager.models.HistoryEntry;
import com.termuxmanager.utils.Formatters;

import java.util.List;

public final class HistoryFragment extends Fragment {
    private TextView summary;
    private LinearLayout list;
    private TextView empty;
    private HistoryDao historyDao;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        historyDao = new HistoryDao(AppDatabase.getInstance(requireContext()));
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_history, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        summary = view.findViewById(R.id.history_summary);
        list = view.findViewById(R.id.history_list);
        empty = view.findViewById(R.id.history_empty);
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
        list.removeAllViews();
        List<HistoryEntry> entries = historyDao.getRecent(100);
        summary.setText(getString(R.string.history_summary,
                Formatters.formatBytes(historyDao.getTotalRecovered()),
                historyDao.getOperationCount()));
        empty.setVisibility(entries.isEmpty() ? View.VISIBLE : View.GONE);
        for (HistoryEntry entry : entries) {
            LinearLayout row = new LinearLayout(requireContext());
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(0, dp(8), 0, dp(8));

            TextView title = new TextView(requireContext());
            title.setText(getString(R.string.history_entry_title, entry.getOperation(),
                    Formatters.formatDateTime(entry.getOccurredAtEpochMillis())));
            title.setTextAppearance(R.style.TextAppearance_TermuxManager_Body);

            TextView path = new TextView(requireContext());
            path.setText(entry.getTargetPath());
            path.setTextAppearance(R.style.TextAppearance_TermuxManager_Mono);

            TextView detail = new TextView(requireContext());
            if (entry.isSuccess()) {
                detail.setText(getString(R.string.history_entry_success,
                        Formatters.formatBytes(entry.getRecoveredSizeBytes())));
            } else {
                detail.setText(getString(R.string.history_entry_failed,
                        entry.getError().isEmpty() ? getString(R.string.unknown)
                                : entry.getError()));
            }
            detail.setTextAppearance(R.style.TextAppearance_TermuxManager_Body);

            row.addView(title);
            row.addView(path);
            row.addView(detail);
            list.addView(row);
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
