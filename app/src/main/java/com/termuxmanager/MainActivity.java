/*
 * Copyright (C) 2026 Termux Storage Manager contributors
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.termuxmanager;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.MenuItem;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.snackbar.Snackbar;
import com.termuxmanager.cleanup.CleanupFragment;
import com.termuxmanager.dashboard.DashboardFragment;
import com.termuxmanager.history.HistoryFragment;
import com.termuxmanager.packages.PackagesFragment;
import com.termuxmanager.scanner.ScannerFragment;
import com.termuxmanager.settings.SettingsActivity;

public final class MainActivity extends AppCompatActivity {
    private static final int REQUEST_NOTIFICATIONS = 41;
    private static final String STATE_SELECTED = "selected_item";

    private MaterialToolbar toolbar;
    private BottomNavigationView bottomNavigation;
    private int selectedItemId = R.id.nav_dashboard;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        setContentView(R.layout.activity_main);

        toolbar = findViewById(R.id.toolbar);
        bottomNavigation = findViewById(R.id.bottom_navigation);
        toolbar.setOnMenuItemClickListener(this::onToolbarMenu);

        bottomNavigation.setOnItemSelectedListener(item -> {
            showFragment(item.getItemId());
            return true;
        });

        applyInsets();
        requestNotificationPermissionIfNeeded();

        if (savedInstanceState != null) {
            selectedItemId = savedInstanceState.getInt(STATE_SELECTED, R.id.nav_dashboard);
        }
        if (bottomNavigation.getSelectedItemId() != selectedItemId) {
            bottomNavigation.setSelectedItemId(selectedItemId);
        } else {
            showFragment(selectedItemId);
        }
    }

    private void applyInsets() {
        View root = findViewById(R.id.main_root);
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, windowInsets) -> {
            Insets bars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
            view.setPadding(bars.left, bars.top, bars.right, 0);
            bottomNavigation.setPadding(bars.left, 0, bars.right, bars.bottom);
            return windowInsets;
        });
        ViewCompat.requestApplyInsets(root);
    }

    private boolean onToolbarMenu(MenuItem item) {
        if (item.getItemId() == R.id.action_settings) {
            openSettings();
            return true;
        }
        return false;
    }

    private void openSettings() {
        startActivity(new Intent(this, SettingsActivity.class));
    }

    public void selectTab(int itemId) {
        if (bottomNavigation.getSelectedItemId() == itemId) {
            showFragment(itemId);
        } else {
            bottomNavigation.setSelectedItemId(itemId);
        }
    }

    private void showFragment(int itemId) {
        selectedItemId = itemId;
        String tag = "tab-" + itemId;
        Fragment existing = getSupportFragmentManager().findFragmentByTag(tag);
        Fragment fragment;
        if (existing != null) {
            fragment = existing;
        } else if (itemId == R.id.nav_dashboard) {
            fragment = new DashboardFragment();
        } else if (itemId == R.id.nav_scanner) {
            fragment = new ScannerFragment();
        } else if (itemId == R.id.nav_cleanup) {
            fragment = new CleanupFragment();
        } else if (itemId == R.id.nav_packages) {
            fragment = new PackagesFragment();
        } else if (itemId == R.id.nav_history) {
            fragment = new HistoryFragment();
        } else {
            fragment = new DashboardFragment();
        }
        getSupportFragmentManager().beginTransaction()
                .replace(R.id.fragment_container, fragment, tag)
                .commitNowAllowingStateLoss();
    }

    private String titleFor(int itemId) {
        if (itemId == R.id.nav_scanner) {
            return getString(R.string.nav_scanner);
        }
        if (itemId == R.id.nav_cleanup) {
            return getString(R.string.nav_cleanup);
        }
        if (itemId == R.id.nav_packages) {
            return getString(R.string.nav_packages);
        }
        if (itemId == R.id.nav_history) {
            return getString(R.string.nav_history);
        }
        return getString(R.string.app_name);
    }

    private void requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ActivityCompat.checkSelfPermission(this,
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
        if (requestCode == REQUEST_NOTIFICATIONS) {
            if (grantResults.length > 0
                    && grantResults[0] != PackageManager.PERMISSION_GRANTED) {
                Snackbar.make(findViewById(R.id.main_root),
                        R.string.notification_permission_denied,
                        Snackbar.LENGTH_LONG).show();
            }
        }
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        outState.putInt(STATE_SELECTED, selectedItemId);
        super.onSaveInstanceState(outState);
    }
}
