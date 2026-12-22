// Copyright 2022-2026 Woohyun Shin (sinusinu)
// SPDX-License-Identifier: GPL-3.0-only

package com.sinu.molla;

import android.annotation.SuppressLint;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.RadioButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.recyclerview.widget.SimpleItemAnimator;

import com.sinu.molla.databinding.ActivitySettingsBinding;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Objects;

public class SettingsActivity extends AppCompatActivity {
    private final int PICK_WALLPAPER = 1;

    ActivitySettingsBinding binding;

    SharedPreferences pref;

    int aboutPressCount = 0;

    boolean useFocusOutline;

    StringBuilder sbNewPin;
    String newPin;

    @SuppressLint("NotifyDataSetChanged")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());

        binding = ActivitySettingsBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        pref = getSharedPreferences("com.sinu.molla.settings", Context.MODE_PRIVATE);

        useFocusOutline = pref.getInt("use_focus_outline", 0) == 1;
        if (useFocusOutline) binding.ivSettingsBack.setBackgroundResource(R.drawable.focus_outline);

        LinearLayoutManager manager = new LinearLayoutManager(this, LinearLayoutManager.VERTICAL, false);
        SettingsAdapter adapter = new SettingsAdapter(this, pref, manager);
        binding.rvSettingsAllapps.setLayoutManager(manager);
        binding.rvSettingsAllapps.setAdapter(adapter);
        if (binding.rvSettingsAllapps.getItemAnimator() != null) {
            ((SimpleItemAnimator)binding.rvSettingsAllapps.getItemAnimator()).setSupportsChangeAnimations(false);
        }

        // update last boot timestamp so disabling alternative boot detection doesn't trigger the auto-launch
        pref.edit().putLong("last_boot_timestamp", System.currentTimeMillis() - SystemClock.elapsedRealtime()).apply();

        adapter.setOnSettingsClickedListener((idx, key) -> {
            switch (key) {
                case "wallpaper":
                    try {
                        Intent photoPickerIntent = new Intent(Intent.ACTION_PICK);
                        photoPickerIntent.setType("image/*");
                        startActivityForResult(photoPickerIntent, PICK_WALLPAPER);
                    } catch (ActivityNotFoundException e) {
                        Toast.makeText(this, getString(R.string.settings_error_wallpaper_no_picker), Toast.LENGTH_LONG).show();
                    } catch (SecurityException e) {
                        Toast.makeText(this, getString(R.string.settings_error_wallpaper_no_permission), Toast.LENGTH_LONG).show();
                    }
                    break;
                case "hide_non_tv":
                case "closeable":
                case "simple_icon_bg":
                case "use_system_bar":
                case "autolaunch_alt_detect":
                case "use_focus_outline":
                case "hold_settings_opens_system_settings":
                case "prevent_indicator_focus":
                    adapter.settings[idx].fetch(pref);
                    if (adapter.settings[idx].value == 0) {
                        adapter.settings[idx].set(pref, 1);
                    } else {
                        adapter.settings[idx].set(pref, 0);
                    }
                    adapter.notifyItemChanged(idx);
                    break;
                case "autostart":
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !Settings.canDrawOverlays(this)) {
                        var adAutoStartPermNotify = new AlertDialog.Builder(this)
                                .setTitle(R.string.settings_autostart_at_boot_perm_title)
                                .setMessage(R.string.settings_autostart_at_boot_perm_content)
                                .setPositiveButton(R.string.common_ok, (d, i) -> {
                                    Intent overlayPermScreen = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION);
                                    startActivity(overlayPermScreen);
                                })
                                .setNegativeButton(R.string.common_cancel, (d, i) -> {})
                                .create();
                        adAutoStartPermNotify.show();
                    } else {
                        adapter.settings[idx].fetch(pref);
                        if (adapter.settings[idx].value == 0) {
                            adapter.settings[idx].set(pref, 1);
                        } else {
                            adapter.settings[idx].set(pref, 0);
                        }
                        adapter.notifyItemChanged(idx);
                    }
                    break;
                case "indicator":
                    final var dialogCustomizeIndicators = getLayoutInflater().inflate(R.layout.dialog_customize_indicators, null);
                    var adCustomizeIndicator = new AlertDialog.Builder(this)
                            .setView(dialogCustomizeIndicators)
                            .setPositiveButton(R.string.common_ok, (d, i) -> {
                                boolean showBt = ((CheckBox)dialogCustomizeIndicators.findViewById(R.id.cb_dialog_bt)).isChecked();
                                boolean showNet = ((CheckBox)dialogCustomizeIndicators.findViewById(R.id.cb_dialog_net)).isChecked();
                                boolean showBat = ((CheckBox)dialogCustomizeIndicators.findViewById(R.id.cb_dialog_bat)).isChecked();
                                boolean showTime = ((CheckBox)dialogCustomizeIndicators.findViewById(R.id.cb_dialog_time)).isChecked();
                                pref.edit()
                                        .putBoolean("indicator_show_bt", showBt)
                                        .putBoolean("indicator_show_net", showNet)
                                        .putBoolean("indicator_show_bat", showBat)
                                        .putBoolean("indicator_show_time", showTime)
                                        .apply();
                            })
                            .setNegativeButton(R.string.common_cancel, (d, i) -> {})
                            .create();
                    adCustomizeIndicator.show();
                    boolean showBt = pref.getBoolean("indicator_show_bt", true);
                    boolean showNet = pref.getBoolean("indicator_show_net", true);
                    boolean showBat = pref.getBoolean("indicator_show_bat", true);
                    boolean showTime = pref.getBoolean("indicator_show_time", true);
                    ((CheckBox)dialogCustomizeIndicators.findViewById(R.id.cb_dialog_bt)).setOnCheckedChangeListener((b, v) -> {
                        dialogCustomizeIndicators.findViewById(R.id.iv_dialog_ci_preview_bt).setVisibility(v ? View.VISIBLE : View.GONE);
                    });
                    ((CheckBox)dialogCustomizeIndicators.findViewById(R.id.cb_dialog_bt)).setChecked(showBt);
                    dialogCustomizeIndicators.findViewById(R.id.iv_dialog_ci_preview_bt).setVisibility(showBt ? View.VISIBLE : View.GONE);
                    ((CheckBox)dialogCustomizeIndicators.findViewById(R.id.cb_dialog_net)).setOnCheckedChangeListener((b, v) -> {
                        dialogCustomizeIndicators.findViewById(R.id.iv_dialog_ci_preview_net).setVisibility(v ? View.VISIBLE : View.GONE);
                    });
                    ((CheckBox)dialogCustomizeIndicators.findViewById(R.id.cb_dialog_net)).setChecked(showNet);
                    dialogCustomizeIndicators.findViewById(R.id.iv_dialog_ci_preview_net).setVisibility(showNet ? View.VISIBLE : View.GONE);
                    ((CheckBox)dialogCustomizeIndicators.findViewById(R.id.cb_dialog_bat)).setOnCheckedChangeListener((b, v) -> {
                        dialogCustomizeIndicators.findViewById(R.id.iv_dialog_ci_preview_bat).setVisibility(v ? View.VISIBLE : View.GONE);
                        dialogCustomizeIndicators.findViewById(R.id.tv_dialog_ci_preview_bat_perc).setVisibility(v ? View.VISIBLE : View.GONE);
                    });
                    ((CheckBox)dialogCustomizeIndicators.findViewById(R.id.cb_dialog_bat)).setChecked(showBat);
                    dialogCustomizeIndicators.findViewById(R.id.iv_dialog_ci_preview_bat).setVisibility(showBat ? View.VISIBLE : View.GONE);
                    dialogCustomizeIndicators.findViewById(R.id.tv_dialog_ci_preview_bat_perc).setVisibility(showBat ? View.VISIBLE : View.GONE);
                    ((CheckBox)dialogCustomizeIndicators.findViewById(R.id.cb_dialog_time)).setOnCheckedChangeListener((b, v) -> {
                        dialogCustomizeIndicators.findViewById(R.id.tv_dialog_ci_preview_time).setVisibility(v ? View.VISIBLE : View.GONE);
                    });
                    ((CheckBox)dialogCustomizeIndicators.findViewById(R.id.cb_dialog_time)).setChecked(showTime);
                    dialogCustomizeIndicators.findViewById(R.id.tv_dialog_ci_preview_time).setVisibility(showTime ? View.VISIBLE : View.GONE);
                    break;
                case "orientation":
                    final var dialogOrientation = getLayoutInflater().inflate(R.layout.dialog_orientation, null);
                    @SuppressLint("SourceLockedOrientationActivity")
                    var adOrientation = new AlertDialog.Builder(this)
                            .setView(dialogOrientation)
                            .setPositiveButton(R.string.common_ok, (d, i) -> {
                                boolean orientDisable = ((RadioButton)dialogOrientation.findViewById(R.id.rb_dialog_orient_disable)).isChecked();
                                boolean orientLandscape = ((RadioButton)dialogOrientation.findViewById(R.id.rb_dialog_orient_landscape)).isChecked();
                                boolean orientPortrait = ((RadioButton)dialogOrientation.findViewById(R.id.rb_dialog_orient_portrait)).isChecked();
                                String newOrient = orientLandscape ? "landscape" : (orientPortrait ? "portrait" : "disable");
                                pref.edit()
                                        .putString("forced_orientation", newOrient)
                                        .apply();
                                if (orientLandscape) setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_USER_LANDSCAPE);
                                else if (orientPortrait) setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_USER_PORTRAIT);
                                else setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
                            })
                            .setNegativeButton(R.string.common_cancel, (d, i) -> {})
                            .create();
                    adOrientation.show();
                    String currentOrient = pref.getString("forced_orientation", "disable");
                    ((RadioButton)dialogOrientation.findViewById(R.id.rb_dialog_orient_disable)).setChecked("disable".equals(currentOrient));
                    ((RadioButton)dialogOrientation.findViewById(R.id.rb_dialog_orient_landscape)).setChecked("landscape".equals(currentOrient));
                    ((RadioButton)dialogOrientation.findViewById(R.id.rb_dialog_orient_portrait)).setChecked("portrait".equals(currentOrient));
                    break;
                case "kiosk_mode":
                    if (adapter.settings[idx].value == 0) {
                        var adKioskAskPin = new AlertDialog.Builder(this)
                                .setTitle(R.string.settings_kiosk_set_pin_title)
                                .setMessage(R.string.settings_kiosk_set_pin_content)
                                .setPositiveButton(R.string.common_yes, (d, i) -> {
                                    if (sbNewPin == null) sbNewPin = new StringBuilder();
                                    else sbNewPin.setLength(0);
                                    newPin = null;
                                    var viewKioskPin = getLayoutInflater().inflate(R.layout.dialog_kiosk_pin, null, false);
                                    int[] buttons = { R.id.btn_dialog_kiosk_pin_0, R.id.btn_dialog_kiosk_pin_1, R.id.btn_dialog_kiosk_pin_2, R.id.btn_dialog_kiosk_pin_3, R.id.btn_dialog_kiosk_pin_4, R.id.btn_dialog_kiosk_pin_5, R.id.btn_dialog_kiosk_pin_6, R.id.btn_dialog_kiosk_pin_7, R.id.btn_dialog_kiosk_pin_8, R.id.btn_dialog_kiosk_pin_9 };
                                    for (int j = 0; j < buttons.length; j++) {
                                        int fi = j;
                                        View v = viewKioskPin.findViewById(buttons[j]);
                                        v.setOnClickListener((vv) -> {
                                            if (sbNewPin.length() < 6) {
                                                sbNewPin.append(fi);
                                                ((TextView)viewKioskPin.findViewById(R.id.tv_dialog_kiosk_pin_display)).setText(sbNewPin.toString());
                                            }
                                        });
                                        v.setOnKeyListener((view, code, event) -> false);
                                        v.setBackgroundResource(useFocusOutline ? R.drawable.focus_outline : R.drawable.focus_highlight);
                                    }
                                    var ivBksp = viewKioskPin.findViewById(R.id.iv_dialog_kiosk_pin_bksp);
                                    ivBksp.setOnClickListener((v) -> {
                                        if (sbNewPin.length() > 0) {
                                            sbNewPin.setLength(sbNewPin.length() - 1);
                                            ((TextView)viewKioskPin.findViewById(R.id.tv_dialog_kiosk_pin_display)).setText(sbNewPin.toString());
                                        }
                                    });
                                    ivBksp.setOnKeyListener((view, code, event) -> false);
                                    ivBksp.setBackgroundResource(useFocusOutline ? R.drawable.focus_outline : R.drawable.focus_highlight);
                                    var adKioskPin = new AlertDialog.Builder(this)
                                            .setView(viewKioskPin)
                                            .setPositiveButton(R.string.common_ok, null)
                                            .setNegativeButton(R.string.common_cancel, (dd, ii) -> {
                                                pref.edit().putInt("kiosk_mode", 0).remove("kiosk_mode_pin").apply();
                                                adapter.settings[idx].fetch(pref);
                                                adapter.notifyItemChanged(idx);
                                            })
                                            .create();
                                    adKioskPin.setOnKeyListener((view, code, event) -> {
                                        if (event.getAction() == KeyEvent.ACTION_DOWN) {
                                            if (code >= KeyEvent.KEYCODE_0 && code <= KeyEvent.KEYCODE_9) {
                                                int number = code - KeyEvent.KEYCODE_0;
                                                if (sbNewPin.length() < 6) {
                                                    sbNewPin.append(number);
                                                    ((TextView)viewKioskPin.findViewById(R.id.tv_dialog_kiosk_pin_display)).setText(sbNewPin.toString());
                                                }
                                                return true;
                                            } else if (code == KeyEvent.KEYCODE_DEL) {
                                                if (sbNewPin.length() > 0) {
                                                    sbNewPin.setLength(sbNewPin.length() - 1);
                                                    ((TextView) viewKioskPin.findViewById(R.id.tv_dialog_kiosk_pin_display)).setText(sbNewPin.toString());
                                                }
                                                return true;
                                            }
                                        }
                                        return false;
                                    });
                                    adKioskPin.show();
                                    adKioskPin.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener((v) -> {
                                        if (sbNewPin.length() == 0) return;
                                        if (newPin == null) {
                                            // ask user to repeat
                                            newPin = sbNewPin.toString();
                                            sbNewPin.setLength(0);
                                            ((TextView)viewKioskPin.findViewById(R.id.tv_dialog_kiosk_pin_title)).setText(R.string.dialog_kiosk_pin_title_repeat);
                                            ((TextView)viewKioskPin.findViewById(R.id.tv_dialog_kiosk_pin_display)).setText("");
                                        } else {
                                            // check if repeated pin is correct
                                            if (newPin.equals(sbNewPin.toString())) {
                                                adKioskPin.dismiss();
                                                pref.edit().putInt("kiosk_mode", 1).putString("kiosk_mode_pin", newPin).apply();
                                                adapter.settings[idx].fetch(pref);
                                                adapter.notifyItemChanged(idx);
                                            } else {
                                                Toast.makeText(this, R.string.dialog_kiosk_pin_repeat_mismatch, Toast.LENGTH_SHORT).show();
                                                newPin = null;
                                                sbNewPin.setLength(0);
                                                ((TextView)viewKioskPin.findViewById(R.id.tv_dialog_kiosk_pin_title)).setText(R.string.dialog_kiosk_pin_title);
                                                ((TextView)viewKioskPin.findViewById(R.id.tv_dialog_kiosk_pin_display)).setText("");
                                            }
                                        }
                                    });
                                })
                                .setNegativeButton(R.string.common_no, (d, i) -> {
                                    pref.edit().putInt("kiosk_mode", 1).remove("kiosk_mode_pin").apply();
                                    adapter.settings[idx].fetch(pref);
                                    adapter.notifyItemChanged(idx);
                                })
                                .setNeutralButton(R.string.common_cancel,  (d, i) -> {})
                                .create();
                        adKioskAskPin.show();
                    } else {
                        pref.edit().putInt("kiosk_mode", 0).remove("kiosk_mode_pin").apply();
                        adapter.settings[idx].fetch(pref);
                        adapter.notifyItemChanged(idx);
                    }
                    break;
                case "autolaunch_app":
                    final var dialogAutolaunchSelect = getLayoutInflater().inflate(R.layout.dialog_autolaunch_select, null);
                    var adAutolaunchSelect = new AlertDialog.Builder(this)
                            .setView(dialogAutolaunchSelect)
                            .create();
                    adAutolaunchSelect.show();
                    var rvAutolaunchSelectList = (RecyclerView)adAutolaunchSelect.findViewById(R.id.rv_dialog_autolaunch_select_list);
                    if (rvAutolaunchSelectList == null) {
                        adAutolaunchSelect.dismiss();
                    } else {
                        ArrayList<AppItem> autolaunchItems = new ArrayList<>();
                        var autolaunchSelectListManager = new LinearLayoutManager(this, LinearLayoutManager.VERTICAL, false);
                        var adapterAutolaunchSelectList = new AppItemSingleSelectAdapter(getApplicationContext(), autolaunchItems, (v) -> {
                            int autolaunchSelectListIdx = manager.getPosition(v);
                            AppItem si = autolaunchItems.get(autolaunchSelectListIdx);
                            if (si == null) {
                                pref.edit().remove("autolaunch_package").apply();
                            } else {
                                if (si.isCustomItem) {
                                    pref.edit().putString("autolaunch_package", "custom:" + si.customItemIdentifier).apply();
                                } else {
                                    pref.edit().putString("autolaunch_package", si.packageName).apply();
                                }
                            }
                            adAutolaunchSelect.dismiss();
                        }, useFocusOutline);
                        String currentAutolaunch = pref.getString("autolaunch_package", null);
                        adapterAutolaunchSelectList.setSelectedItem(null);
                        rvAutolaunchSelectList.setLayoutManager(autolaunchSelectListManager);
                        rvAutolaunchSelectList.setAdapter(adapterAutolaunchSelectList);
                        new Thread(() -> {
                            AppItem.fetchAllAppsAsync(this, (items) -> {
                                runOnUiThread(() -> {
                                    var customItems = ((MollaApplication)getApplication()).getCustomShortcutManager().getCustomShortcuts();
                                    items.addAll(customItems);
                                    Collections.sort(items, AppItem::compareByDisplayName);
                                    Objects.requireNonNull((View)adAutolaunchSelect.findViewById(R.id.pbr_dialog_autolaunch_select_loading)).setVisibility(View.GONE);
                                    rvAutolaunchSelectList.setVisibility(View.VISIBLE);
                                    autolaunchItems.add(null);
                                    autolaunchItems.addAll(items);
                                    if (currentAutolaunch != null) {
                                        for (int i = 0; i < items.size(); i++) {
                                            if (currentAutolaunch.startsWith("custom:")) {
                                                String customItemId = currentAutolaunch.substring(7);
                                                if (items.get(i).isCustomItem && items.get(i).customItemIdentifier.equals(customItemId)) {
                                                    adapterAutolaunchSelectList.setSelectedItem(items.get(i));
                                                    break;
                                                }
                                            } else {
                                                if (!items.get(i).isCustomItem && items.get(i).packageName.equals(currentAutolaunch)) {
                                                    adapterAutolaunchSelectList.setSelectedItem(items.get(i));
                                                    break;
                                                }
                                            }
                                        }
                                    }
                                    adapterAutolaunchSelectList.notifyDataSetChanged();
                                    Objects.requireNonNull(adAutolaunchSelect.getWindow()).setLayout(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                                });
                            });
                        }).start();
                    }
                    break;
                case "autolaunch_delay":
                    final String[] delayItems = {
                            getString(R.string.dialog_autolaunch_delay_immediate),
                            getString(R.string.dialog_autolaunch_delay_3s),
                            getString(R.string.dialog_autolaunch_delay_5s),
                            getString(R.string.dialog_autolaunch_delay_10s),
                    };
                    final int delaySelected = pref.getInt("autolaunch_delay", 0);
                    @SuppressLint("InflateParams")
                    var adAutolaunchDelay = new AlertDialog.Builder(this)
                            .setCustomTitle(getLayoutInflater().inflate(R.layout.dialog_autolaunch_delay, null))
                            .setSingleChoiceItems(delayItems, delaySelected, (d, i) -> {
                                pref.edit().putInt("autolaunch_delay", i).apply();
                                d.dismiss();
                            })
                            .create();
                    adAutolaunchDelay.show();
                    break;
                case "about":
                    aboutPressCount++;
                    if (aboutPressCount == 7) {
                        aboutPressCount = 0;
                        var currentShowGoofy = pref.getInt("show_goofy", 0);
                        if (currentShowGoofy == 0) {
                            pref.edit().putInt("show_goofy", 1).apply();
                            adapter.setShowGoofy(true);
                            adapter.notifyDataSetChanged();
                            Toast.makeText(this, R.string.settings_about_secret_enabled, Toast.LENGTH_LONG).show();
                        } else {
                            pref.edit().putInt("show_goofy", 0).apply();
                            adapter.setShowGoofy(false);
                            adapter.notifyDataSetChanged();
                            Toast.makeText(this, R.string.settings_about_secret_disabled, Toast.LENGTH_LONG).show();
                        }
                    }
                    break;
                case "open_set":
                    try {
                        Intent settingsIntent = new Intent(Settings.ACTION_SETTINGS);
                        startActivity(settingsIntent);
                    } catch (ActivityNotFoundException e) {
                        Toast.makeText(this, getString(R.string.settings_error_settings_no_activity), Toast.LENGTH_LONG).show();
                    } catch (SecurityException e) {
                        Toast.makeText(this, getString(R.string.settings_error_settings_security_error), Toast.LENGTH_LONG).show();
                    }
                    break;
                case "open_set_disp":
                    try {
                        Intent settingsIntent = new Intent(Settings.ACTION_DISPLAY_SETTINGS);
                        startActivity(settingsIntent);
                    } catch (ActivityNotFoundException e) {
                        Toast.makeText(this, getString(R.string.settings_error_settings_no_activity), Toast.LENGTH_LONG).show();
                    } catch (SecurityException e) {
                        Toast.makeText(this, getString(R.string.settings_error_settings_security_error), Toast.LENGTH_LONG).show();
                    }
                    break;
                case "open_set_apps":
                    try {
                        Intent settingsIntent = new Intent(Settings.ACTION_APPLICATION_SETTINGS);
                        startActivity(settingsIntent);
                    } catch (ActivityNotFoundException e) {
                        Toast.makeText(this, getString(R.string.settings_error_settings_no_activity), Toast.LENGTH_LONG).show();
                    } catch (SecurityException e) {
                        Toast.makeText(this, getString(R.string.settings_error_settings_security_error), Toast.LENGTH_LONG).show();
                    }
                    break;
            }
        });

        adapter.setOnSettingsLongClickedListener((idx, key) -> {
            if ("wallpaper".equals(key)) {
                File wpFile = new File(getFilesDir(), "wallpaper.webp");
                if (wpFile.exists()) {
                    // noinspection ResultOfMethodCallIgnored
                    wpFile.delete();
                }

                // also delete jpg file if exists
                File wpFileJ = new File(getFilesDir(), "wallpaper.jpg");
                if (wpFileJ.exists()) {
                    // noinspection ResultOfMethodCallIgnored
                    wpFileJ.delete();
                }

                ((MollaApplication)getApplication()).getWallpaperCache().setWallpaperOnImageView(binding.ivSettingsWallpaper, true);
            }
        });

        binding.ivSettingsBack.setOnClickListener((v) -> {
            finish();
            //noinspection deprecation
            overridePendingTransition(R.anim.no_anim, R.anim.no_anim);
        });

        // setup system bars (hide/show on onResume)
        WindowInsetsControllerCompat windowInsetsController = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        windowInsetsController.setSystemBarsBehavior(WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
        windowInsetsController.setAppearanceLightStatusBars(false);

        var backCallback = new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                finish();
                //noinspection deprecation
                overridePendingTransition(R.anim.no_anim, R.anim.no_anim);
            }
        };
        getOnBackPressedDispatcher().addCallback(this, backCallback);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == PICK_WALLPAPER && resultCode == RESULT_OK) {
            try {
                if (data == null) {
                    Toast.makeText(this, R.string.settings_error_wallpaper_image_read_fail, Toast.LENGTH_SHORT).show();
                    return;
                }
                final Uri imageUri = data.getData();
                if (imageUri == null) {
                    Toast.makeText(this, R.string.settings_error_wallpaper_image_read_fail, Toast.LENGTH_SHORT).show();
                    return;
                }
                final InputStream imageStream = getContentResolver().openInputStream(imageUri);
                if (imageStream == null) {
                    Toast.makeText(this, R.string.settings_error_wallpaper_image_read_fail, Toast.LENGTH_SHORT).show();
                    return;
                }
                Bitmap selectedImage = BitmapFactory.decodeStream(imageStream);
                if (selectedImage == null) {
                    Toast.makeText(this, R.string.settings_error_wallpaper_image_read_fail, Toast.LENGTH_SHORT).show();
                    return;
                }

                // downscale the bitmap if it's larger than screen size
                DisplayMetrics displayMetrics = new DisplayMetrics();
                getWindowManager().getDefaultDisplay().getMetrics(displayMetrics);
                int screenWidth = displayMetrics.widthPixels;
                int screenHeight = displayMetrics.heightPixels;
                if (selectedImage.getWidth() > selectedImage.getHeight()) {
                    if (selectedImage.getWidth() > screenWidth) {
                        Bitmap o = selectedImage;
                        selectedImage = Bitmap.createScaledBitmap(o, screenWidth, screenWidth * o.getHeight() / o.getWidth(), true);
                        o.recycle();
                    }
                } else {
                    if (selectedImage.getHeight() > screenHeight) {
                        Bitmap o = selectedImage;
                        selectedImage = Bitmap.createScaledBitmap(o, screenHeight * o.getWidth() / o.getHeight(), screenHeight, true);
                        o.recycle();
                    }
                }

                try (FileOutputStream fos = new FileOutputStream(new File(getFilesDir(), "wallpaper.webp"))) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        selectedImage.compress(Bitmap.CompressFormat.WEBP_LOSSY, 90, fos);
                    } else {
                        //noinspection deprecation
                        selectedImage.compress(Bitmap.CompressFormat.WEBP, 90, fos);
                    }
                } catch (IOException e) {
                    //e.printStackTrace();
                    Toast.makeText(this, "Failed to set wallpaper", Toast.LENGTH_LONG).show();
                    // Delete the file in case of it being corrupted, deletion result isn't important
                    // noinspection ResultOfMethodCallIgnored
                    new File(getFilesDir(), "wallpaper.webp").delete();
                }

                ((MollaApplication)getApplication()).getWallpaperCache().setWallpaperOnImageView(binding.ivSettingsWallpaper, true);

                selectedImage.recycle();
            } catch (FileNotFoundException e) {
                //e.printStackTrace();
                Toast.makeText(this, "Failed to set wallpaper", Toast.LENGTH_LONG).show();
            }
        }
    }

    @SuppressLint("SourceLockedOrientationActivity")
    @Override
    protected void onResume() {
        super.onResume();

        // enable system bar if goofy setting "use_system_bar" is enabled
        if (pref.getInt("use_system_bar", 0) == 1) {
            WindowInsetsControllerCompat windowInsetsController = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
            windowInsetsController.show(WindowInsetsCompat.Type.systemBars());

            ViewCompat.setOnApplyWindowInsetsListener(binding.clSettingsContent, (v, insets) -> {
                Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
                v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
                return WindowInsetsCompat.CONSUMED;
            });
        } else {
            WindowInsetsControllerCompat windowInsetsController = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
            windowInsetsController.hide(WindowInsetsCompat.Type.systemBars());

            ViewCompat.setOnApplyWindowInsetsListener(binding.clSettingsContent, (v, insets) -> {
                Insets bars = insets.getInsets(WindowInsetsCompat.Type.displayCutout());
                v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
                return WindowInsetsCompat.CONSUMED;
            });
        }

        String orient = pref.getString("forced_orientation", "disable");
        if ("landscape".equals(orient)) setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_USER_LANDSCAPE);
        else if ("portrait".equals(orient)) setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_USER_PORTRAIT);
        else setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);

        ((MollaApplication)getApplication()).getWallpaperCache().setWallpaperOnImageView(binding.ivSettingsWallpaper, false);
    }
}