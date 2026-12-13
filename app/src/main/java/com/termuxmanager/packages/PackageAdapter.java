/*
 * Copyright (C) 2026 Termux Storage Manager contributors
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.termuxmanager.packages;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.termuxmanager.R;
import com.termuxmanager.models.PackageListResult;
import com.termuxmanager.utils.Formatters;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class PackageAdapter extends RecyclerView.Adapter<PackageAdapter.ViewHolder> {
    public interface OnRemoveListener {
        void onRemove(PackageListResult.PackageEntry entry);
    }

    private final List<PackageListResult.PackageEntry> items = new ArrayList<>();
    private final List<PackageListResult.PackageEntry> visible = new ArrayList<>();
    private final OnRemoveListener removeListener;
    private String query = "";

    public PackageAdapter(OnRemoveListener removeListener) {
        this.removeListener = removeListener;
    }

    public void setItems(List<PackageListResult.PackageEntry> entries) {
        items.clear();
        if (entries != null) {
            items.addAll(entries);
        }
        applyFilter();
    }

    public void setQuery(String value) {
        query = value == null ? "" : value.trim().toLowerCase(Locale.US);
        applyFilter();
    }

    private void applyFilter() {
        visible.clear();
        for (PackageListResult.PackageEntry entry : items) {
            if (query.isEmpty()
                    || entry.getName().toLowerCase(Locale.US).contains(query)
                    || entry.getVersion().toLowerCase(Locale.US).contains(query)) {
                visible.add(entry);
            }
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_package, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        PackageListResult.PackageEntry entry = visible.get(position);
        String version = entry.getVersion().isEmpty()
                ? holder.itemView.getContext().getString(R.string.packages_version_unknown)
                : entry.getVersion();
        String meta = holder.itemView.getContext().getString(R.string.packages_meta, version,
                Formatters.formatBytes(entry.getSizeBytes()));
        if (!entry.isRemovable()) {
            meta = meta + " · "
                    + holder.itemView.getContext().getString(R.string.packages_protected_label);
        }
        holder.name.setText(entry.getName());
        holder.meta.setText(meta);
        holder.remove.setText(entry.isRemovable()
                ? R.string.packages_remove
                : R.string.packages_locked);
        holder.remove.setEnabled(entry.isRemovable());
        holder.remove.setOnClickListener(v -> {
            if (removeListener != null) {
                removeListener.onRemove(entry);
            }
        });
    }

    @Override
    public int getItemCount() {
        return visible.size();
    }

    static final class ViewHolder extends RecyclerView.ViewHolder {
        final TextView name;
        final TextView meta;
        final MaterialButton remove;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            name = itemView.findViewById(R.id.item_package_name);
            meta = itemView.findViewById(R.id.item_package_meta);
            remove = itemView.findViewById(R.id.item_package_remove);
        }
    }
}
