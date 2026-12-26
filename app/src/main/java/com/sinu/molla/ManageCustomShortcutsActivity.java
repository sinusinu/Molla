// Copyright 2022-2026 Woohyun Shin (sinusinu)
// SPDX-License-Identifier: GPL-3.0-only

package com.sinu.molla;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.sinu.molla.databinding.ActivityManageCustomShortcutsBinding;

import java.io.File;
import java.util.ArrayList;

public class ManageCustomShortcutsActivity extends AppCompatActivity {
    ActivityManageCustomShortcutsBinding binding;

    ArrayList<AppItem> items;
    AppItemListManageCustomAdapter adapter;

    boolean simple;
    boolean useFocusOutline;

    SharedPreferences pref;

    Runnable rUpdateCustomShortcuts;

    View.OnClickListener itemEditListener;
    View.OnClickListener itemDeleteListener;

    ActivityResultLauncher<Intent> pickCustomBanner;
    ConfigureCustomShortcutDialog activeCsd = null;

    @SuppressLint("NotifyDataSetChanged")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());

        binding = ActivityManageCustomShortcutsBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        pref = getSharedPreferences("com.sinu.molla.settings", Context.MODE_PRIVATE);
        simple = pref.getInt("simple_icon_bg", 0) == 1;
        useFocusOutline = pref.getInt("use_focus_outline", 0) == 1;

        items = new ArrayList<>();

        pickCustomBanner = registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), (result) -> {
            if (result.getResultCode() == Activity.RESULT_OK) {
                var data = result.getData();
                if (data != null) {
                    var uri = data.getData();
                    if (activeCsd != null) activeCsd.setCustomBannerImage(uri);
                }
            }
        });

        LinearLayoutManager manager = new LinearLayoutManager(this, LinearLayoutManager.VERTICAL, false);
        binding.rvManageCustomShortcutsShortcuts.setLayoutManager(manager);

        itemEditListener = (v) -> {
            var i = manager.getPosition(v);
            var item = items.get(i);
            if (item.customItemPSPackageName != null) {
                Toast.makeText(this, R.string.dialog_custom_item_error_cannot_edit_pinned_shortcut, Toast.LENGTH_SHORT).show();
                return;
            }
            activeCsd = new ConfigureCustomShortcutDialog(this, simple, useFocusOutline, item, (newItem) -> {
                ((MollaApplication)getApplication()).getCustomShortcutManager().replaceCustomShortcutAt(i, newItem);
                rUpdateCustomShortcuts.run();
            });
            activeCsd.show();
        };
        itemDeleteListener = (v) -> {
            var i = manager.getPosition(v);
            AlertDialog adConfirmDelete = new AlertDialog.Builder(this)
                    .setMessage(String.format(getString(R.string.manage_custom_shortcuts_delete_confirm), items.get(i).customItemDisplayName != null ? items.get(i).customItemDisplayName : items.get(i).displayName))
                    .setPositiveButton(R.string.common_yes, (d, ii) -> {
                        File bannerFile = new File(getFilesDir(), items.get(i).customItemIdentifier + ".webp");
                        //noinspection ResultOfMethodCallIgnored
                        bannerFile.delete();
                        ((MollaApplication)getApplication()).getCustomShortcutManager().removeCustomShortcutAt(i);
                        rUpdateCustomShortcuts.run();
                    })
                    .setNegativeButton(R.string.common_no, null)
                    .create();
            adConfirmDelete.show();
        };

        rUpdateCustomShortcuts = () -> {
            var cs = ((MollaApplication)getApplication()).getCustomShortcutManager().getCustomShortcuts();
            items.clear();
            items.addAll(cs);

            adapter = new AppItemListManageCustomAdapter(getApplicationContext(), items, itemEditListener, itemDeleteListener, simple, useFocusOutline);
            binding.rvManageCustomShortcutsShortcuts.setAdapter(adapter);

            binding.rvManageCustomShortcutsShortcuts.setVisibility(View.VISIBLE);
            binding.pbrManageCustomShortcutsLoading.setVisibility(View.GONE);

            adapter.notifyDataSetChanged();
        };

        rUpdateCustomShortcuts.run();

        var useFocusOutline = pref.getInt("use_focus_outline", 0) == 1;
        binding.ivManageCustomShortcutsBack.setBackgroundResource(useFocusOutline ? R.drawable.focus_outline : R.drawable.focus_highlight);
        binding.ivManageCustomShortcutsAdd.setBackgroundResource(useFocusOutline ? R.drawable.focus_outline : R.drawable.focus_highlight);

        binding.ivManageCustomShortcutsBack.setOnClickListener((v) -> {
            finish();
            overridePendingTransition(R.anim.no_anim, R.anim.no_anim);
        });

        binding.ivManageCustomShortcutsAdd.setOnClickListener((v) -> {
            activeCsd = new ConfigureCustomShortcutDialog(this, simple, useFocusOutline, null, (newItem) -> {
                ((MollaApplication)getApplication()).getCustomShortcutManager().addCustomShortcut(newItem);
                rUpdateCustomShortcuts.run();
            });
            activeCsd.show();
        });

        // setup system bars (hide/show on onResume)
        WindowInsetsControllerCompat windowInsetsController = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        windowInsetsController.setSystemBarsBehavior(WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
        windowInsetsController.setAppearanceLightStatusBars(false);

        var backCallback = new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                finish();
                overridePendingTransition(R.anim.no_anim, R.anim.no_anim);
            }
        };
        getOnBackPressedDispatcher().addCallback(this, backCallback);
    }

    @SuppressLint("SourceLockedOrientationActivity")
    @Override
    protected void onResume() {
        super.onResume();

        // enable system bar if goofy setting "use_system_bar" is enabled
        if (pref.getInt("use_system_bar", 0) == 1) {
            WindowInsetsControllerCompat windowInsetsController = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
            windowInsetsController.show(WindowInsetsCompat.Type.systemBars());

            ViewCompat.setOnApplyWindowInsetsListener(binding.clManageCustomShortcutsContent, (v, insets) -> {
                Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
                v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
                return WindowInsetsCompat.CONSUMED;
            });
        } else {
            WindowInsetsControllerCompat windowInsetsController = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
            windowInsetsController.hide(WindowInsetsCompat.Type.systemBars());

            ViewCompat.setOnApplyWindowInsetsListener(binding.clManageCustomShortcutsContent, (v, insets) -> {
                Insets bars = insets.getInsets(WindowInsetsCompat.Type.displayCutout());
                v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
                return WindowInsetsCompat.CONSUMED;
            });
        }

        String orient = pref.getString("forced_orientation", "disable");
        if ("landscape".equals(orient)) setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_USER_LANDSCAPE);
        else if ("portrait".equals(orient)) setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_USER_PORTRAIT);
        else setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);

        ((MollaApplication)getApplication()).getWallpaperCache().setWallpaperOnImageView(this, binding.ivManageCustomShortcutsWallpaper, false);
    }

    public void callCustomBannerImagePicker() {
        Intent intentPickMedia = new Intent(Intent.ACTION_PICK);
        intentPickMedia.setType("image/*");
        try {
            pickCustomBanner.launch(intentPickMedia);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, getString(R.string.dialog_custom_item_error_no_picker), Toast.LENGTH_LONG).show();
        }
    }
}