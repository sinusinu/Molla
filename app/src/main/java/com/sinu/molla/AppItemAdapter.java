// Copyright 2022-2026 Woohyun Shin (sinusinu)
// SPDX-License-Identifier: GPL-3.0-only

package com.sinu.molla;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.Drawable;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.Animation;
import android.view.animation.AnimationUtils;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.cardview.widget.CardView;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import java.io.File;
import java.util.ArrayList;

public class AppItemAdapter extends RecyclerView.Adapter<AppItemAdapter.ViewHolder> {
    private final Context context;
    private final Activity activity;
    private final RecyclerView.LayoutManager manager;
    private final ArrayList<AppItem> list;

    private final Animation animScaleUp;
    private final Animation animScaleDown;
    private final Animation animScalePress;

    private Drawable drawableGeneric;
    boolean simple;
    boolean useFocusOutline;

    private OnAppItemFocusChangedListener focusChangedListener;
    private OnKioskUnlockRequestedListener kioskUnlockRequestedListener;
    private OnAppItemModifiedListener appItemModifiedListener;

    private final boolean shouldAddEditButton;

    private boolean kioskModeActive = false;

    public int selectedItem = -1;

    public ConfigureCustomShortcutDialog activeCsd = null;

    public AppItemAdapter(Context context, Activity activity, RecyclerView.LayoutManager manager, ArrayList<AppItem> list, boolean shouldAddEditButton, boolean simple, boolean useFocusOutline) {
        this.list = list;
        this.manager = manager;
        this.context = context;
        this.activity = activity;
        animScaleUp = AnimationUtils.loadAnimation(context, R.anim.scale_up);
        animScaleDown = AnimationUtils.loadAnimation(context, R.anim.scale_down);
        animScalePress = AnimationUtils.loadAnimation(context, R.anim.scale_press);
        animScaleUp.setFillAfter(true);

        drawableGeneric = ContextCompat.getDrawable(context, simple ? R.drawable.generic_simple : R.drawable.generic);
        this.simple = simple;
        this.useFocusOutline = useFocusOutline;

        this.shouldAddEditButton = shouldAddEditButton;
    }

    public void SetSimpleBackground(boolean simple) {
        drawableGeneric = ContextCompat.getDrawable(context, simple ? R.drawable.generic_simple : R.drawable.generic);
    }

    public void setKioskMode(boolean active) {
        if (shouldAddEditButton) {
            kioskModeActive = active;
            notifyItemChanged(list.size());
        }
    }

    public class ViewHolder extends RecyclerView.ViewHolder implements View.OnClickListener, View.OnHoverListener, View.OnFocusChangeListener, View.OnLongClickListener {
        public final FrameLayout fvBody;
        public final CardView cvCard;
        public final ImageView ivBanner;
        public final ImageView ivIcon;

        public Intent intent = null;
        public boolean isEdit = false;

        public boolean focused = false;

        public ViewHolder(@NonNull View v) {
            super(v);

            fvBody = v.findViewById(R.id.fv_appitem_body);
            cvCard = v.findViewById(R.id.cv_appitem_card);
            ivBanner = v.findViewById(R.id.iv_appitem_banner);
            ivIcon = v.findViewById(R.id.iv_appitem_icon);

            v.setOnFocusChangeListener(this);
            v.setOnHoverListener(this);
            v.setOnClickListener(this);
            v.setOnLongClickListener(this);
        }

        @Override
        public void onFocusChange(View view, boolean hasFocus) {
            if (hasFocus) {
                view.setZ(1f);
                ivBanner.setForeground(ContextCompat.getDrawable(context, R.drawable.outline));
                if (!focused) cvCard.startAnimation(animScaleUp);
                focused = true;
                selectedItem = manager.getPosition(view);
                if (focusChangedListener != null && selectedItem <= list.size()) {
                    String dispName = selectedItem == list.size() ? (kioskModeActive ? context.getString(R.string.main_kiosk_unlock) : context.getString(R.string.main_edit_fav)) : ((list.get(selectedItem).isCustomItem && list.get(selectedItem).customItemDisplayName != null) ? list.get(selectedItem).customItemDisplayName : list.get(selectedItem).displayName);
                    focusChangedListener.onAppItemFocusChanged(selectedItem, dispName);
                }
            } else {
                view.setZ(0f);
                ivBanner.setForeground(null);
                if (focused) cvCard.startAnimation(animScaleDown);
                focused = false;
                if (focusChangedListener != null) focusChangedListener.onAppItemFocusChanged(-1, null);
            }
        }

        @Override
        public boolean onHover(View view, MotionEvent motionEvent) {
            return false;
        }

        @Override
        public void onClick(View view) {
            view.startAnimation(animScalePress);
            if (isEdit) {
                if (kioskModeActive) {
                    if (kioskUnlockRequestedListener != null) kioskUnlockRequestedListener.onKioskUnlockRequested();
                } else {
                    activity.startActivity(intent);
                    activity.overridePendingTransition(R.anim.no_anim, R.anim.no_anim);
                    ((MainActivity) activity).isFavListUpdateReserved = true;
                }
            } else {
                var appItem = list.get(manager.getPosition(view));
                AppItem.launch(activity, appItem);
            }
        }

        @Override
        public boolean onLongClick(View view) {
            if (isEdit) return false;

            var appItemIndex = manager.getPosition(view);
            var appItem = list.get(appItemIndex);
            var viewDetailsDialog = activity.getLayoutInflater().inflate(R.layout.dialog_app_details, null);

            AlertDialog ad = new AlertDialog.Builder(activity)
                    .setView(viewDetailsDialog)
                    .create();

            boolean isNotUninstallable = UninstallabilityChecker.checkUninstallability(context, appItem.packageName) == UninstallabilityChecker.UNINSTALLABILITY_NOT_UNINSTALLABLE;

            ((TextView)(viewDetailsDialog.findViewById(R.id.tv_dialog_app_details_name))).setText(appItem.customItemDisplayName != null ? appItem.customItemDisplayName : appItem.displayName);
            var ci = AppItemIcon.getAppItemIcon((MollaApplication)context, appItem, false);
            viewDetailsDialog.findViewById(R.id.tv_dialog_app_details_custom_shortcut_indicator).setVisibility(appItem.isCustomItem ? View.VISIBLE : View.GONE);
            ((ImageView)(viewDetailsDialog.findViewById(R.id.iv_dialog_app_details_icon))).setImageDrawable(ci.drawable);
            ((TextView)(viewDetailsDialog.findViewById(R.id.tv_dialog_app_details_edit))).setText(appItem.isCustomItem ? R.string.dialog_app_details_edit_custom_shortcut : R.string.dialog_app_details_edit_banner);
            viewDetailsDialog.findViewById(R.id.iv_dialog_app_details_close).setOnClickListener((v) -> {
                ad.dismiss();
            });
            viewDetailsDialog.findViewById(R.id.ll_dialog_app_details_open).setOnClickListener((v) -> {
                AppItem.launch(activity, appItem);
                ad.dismiss();
            });
            viewDetailsDialog.findViewById(R.id.ll_dialog_app_details_edit).setOnClickListener((v) -> {
                if (appItem.isCustomItem) {
                    // edit custom shortcut
                    if (appItem.customItemPSPackageName != null) {
                        Toast.makeText(context, R.string.dialog_custom_item_error_cannot_edit_pinned_shortcut, Toast.LENGTH_SHORT).show();
                        return;
                    }
                    activeCsd = new ConfigureCustomShortcutDialog(activity, simple, useFocusOutline, appItem, (newItem) -> {
                        ((MollaApplication)activity.getApplication()).getCustomShortcutManager().replaceCustomShortcut(newItem);
                        if (appItemModifiedListener != null) appItemModifiedListener.onAppItemModified();
                    });
                    activeCsd.show();
                } else {
                    // set banner override
                    if (activity instanceof MainActivity) {
                        var ma = (MainActivity)activity;
                        ma.openAppBannerPicker(appItem);
                    }
                }
                ad.dismiss();
            });
            viewDetailsDialog.findViewById(R.id.ll_dialog_app_details_app_info).setOnClickListener((v) -> {
                if (activity instanceof MainActivity) ((MainActivity)activity).showAppInfo(appItemIndex);
                ad.dismiss();
            });
            if (appItem.isCustomItem) {
                viewDetailsDialog.findViewById(R.id.ll_dialog_app_details_uninstall).setVisibility(View.VISIBLE);
                viewDetailsDialog.findViewById(R.id.ll_dialog_app_details_uninstall).setOnClickListener((v) -> {
                    AlertDialog adConfirmDelete = new AlertDialog.Builder(activity)
                            .setMessage(String.format(context.getString(R.string.manage_custom_shortcuts_delete_confirm), appItem.customItemDisplayName != null ? appItem.customItemDisplayName : appItem.displayName))
                            .setPositiveButton(R.string.common_yes, (d, ii) -> {
                                File bannerFile = new File(context.getFilesDir(), appItem.customItemIdentifier + ".webp");
                                //noinspection ResultOfMethodCallIgnored
                                bannerFile.delete();
                                ((MollaApplication)activity.getApplication()).getCustomShortcutManager().removeCustomShortcut(appItem);
                                ad.dismiss();
                                if (appItemModifiedListener != null) appItemModifiedListener.onAppItemModified();
                            })
                            .setNegativeButton(R.string.common_no, null)
                            .create();
                    adConfirmDelete.show();
                });
            } else {
                if (isNotUninstallable) {
                    viewDetailsDialog.findViewById(R.id.ll_dialog_app_details_uninstall).setAlpha(0.3f);
                    viewDetailsDialog.findViewById(R.id.ll_dialog_app_details_uninstall).setEnabled(false);
                } else {
                    viewDetailsDialog.findViewById(R.id.ll_dialog_app_details_uninstall).setAlpha(1f);
                    viewDetailsDialog.findViewById(R.id.ll_dialog_app_details_uninstall).setEnabled(true);
                    viewDetailsDialog.findViewById(R.id.ll_dialog_app_details_uninstall).setOnClickListener((v) -> {
                        if (activity instanceof MainActivity) ((MainActivity)activity).askAppUninstall(appItemIndex);
                        ad.dismiss();
                    });
                }
            }

            ad.show();
            return true;
        }
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.layout_appitem, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        if (position == list.size()) {
            holder.ivBanner.setImageDrawable(drawableGeneric);
            if (kioskModeActive) {
                holder.ivIcon.setImageDrawable(ContextCompat.getDrawable(context, R.drawable.ic_lock));
                holder.fvBody.setContentDescription(context.getString(R.string.main_kiosk_unlock));
            } else {
                holder.ivIcon.setImageDrawable(ContextCompat.getDrawable(context, R.drawable.ic_edit));
                holder.fvBody.setContentDescription(context.getString(R.string.main_edit_fav));
            }
            holder.intent = new Intent(context, EditActivity.class);
            holder.isEdit = true;
        } else {
            holder.isEdit = false;
            Drawable appBanner = null;
            Drawable appIcon = null;

            holder.fvBody.setContentDescription(list.get(position).displayName);

            var ci = AppItemIcon.getAppItemIcon((MollaApplication)context, list.get(position));
            if (ci.type == AppItemIcon.IconType.LEANBACK) {
                appBanner = ci.drawable;
            } else {
                appBanner = drawableGeneric;
                appIcon = ci.drawable;
            }
            holder.ivBanner.setImageDrawable(appBanner);
            holder.ivIcon.setImageDrawable(appIcon);

            holder.intent = list.get(position).intent;
        }
    }

    @Override
    public int getItemCount() {
        if (shouldAddEditButton) return list.size() + 1;
        return list.size();
    }

    public interface OnAppItemFocusChangedListener {
        void onAppItemFocusChanged(int index, String displayName);
    }

    public void setOnAppItemFocusChangedListener(OnAppItemFocusChangedListener listener) {
        this.focusChangedListener = listener;
    }

    public interface OnKioskUnlockRequestedListener {
        void onKioskUnlockRequested();
    }

    public void setOnKioskUnlockRequestedListener(OnKioskUnlockRequestedListener listener) {
        this.kioskUnlockRequestedListener = listener;
    }

    public interface OnAppItemModifiedListener {
        void onAppItemModified();
    }

    public void setOnAppItemModifiedListener(OnAppItemModifiedListener listener) {
        this.appItemModifiedListener = listener;
    }
}
