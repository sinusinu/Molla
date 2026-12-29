// Copyright 2022-2026 Woohyun Shin (sinusinu)
// SPDX-License-Identifier: GPL-3.0-only

package com.sinu.molla;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.graphics.drawable.Drawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.Animation;
import android.view.animation.AnimationUtils;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import java.io.File;
import java.util.ArrayList;

public class AppItemListAdapter extends RecyclerView.Adapter<AppItemListAdapter.ViewHolder> {
    private final Context context;
    private final Activity activity;
    private final ArrayList<AppItem> list;

    private final Animation animScalePressWide;

    private final Drawable drawableGeneric;

    private final boolean simple;
    private final boolean useFocusOutline;

    public ConfigureCustomShortcutDialog activeCsd = null;
    private OnAppItemModifiedListener appItemModifiedListener;

    public AppItemListAdapter(Context context, Activity activity, ArrayList<AppItem> list, boolean simple, boolean useFocusOutline) {
        this.list = list;
        this.context = context;
        this.activity = activity;
        this.useFocusOutline = useFocusOutline;
        this.simple = simple;
        animScalePressWide = AnimationUtils.loadAnimation(context, R.anim.scale_press_wide);

        drawableGeneric = ContextCompat.getDrawable(context, simple ? R.drawable.generic_simple : R.drawable.generic);
    }

    public class ViewHolder extends RecyclerView.ViewHolder {
        public final ImageView ivBanner;
        public final ImageView ivIcon;
        public final TextView tvAppName;

        public ViewHolder(@NonNull View v) {
            super(v);

            ivBanner = v.findViewById(R.id.iv_appitem_list_banner);
            ivIcon = v.findViewById(R.id.iv_appitem_list_icon);
            tvAppName = v.findViewById(R.id.tv_appitem_list_app_name);

            if (useFocusOutline) v.setBackgroundResource(R.drawable.focus_outline);
        }
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.layout_appitem_list, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Drawable appBanner = null;
        Drawable appIcon = null;

        var ci = AppItemIcon.getAppItemIcon((MollaApplication)context, list.get(position));
        if (ci.type == AppItemIcon.IconType.LEANBACK) {
            appBanner = ci.drawable;
        } else {
            appBanner = drawableGeneric;
            appIcon = ci.drawable;
        }
        holder.ivBanner.setImageDrawable(appBanner);
        holder.ivIcon.setImageDrawable(appIcon);
        holder.tvAppName.setText(list.get(position).customItemDisplayName == null ? list.get(position).displayName : list.get(position).customItemDisplayName);
        holder.itemView.setOnClickListener(view -> {
            holder.itemView.startAnimation(animScalePressWide);
            AppItem.launch(activity, list.get(position));
        });
        holder.itemView.setOnLongClickListener(view -> {
            var appItem = list.get(position);
            var viewDetailsDialog = activity.getLayoutInflater().inflate(R.layout.dialog_app_details, null);

            AlertDialog ad = new AlertDialog.Builder(activity)
                    .setView(viewDetailsDialog)
                    .create();

            boolean isNotUninstallable = UninstallabilityChecker.checkUninstallability(context, appItem.packageName) == UninstallabilityChecker.UNINSTALLABILITY_NOT_UNINSTALLABLE;

            ((TextView)(viewDetailsDialog.findViewById(R.id.tv_dialog_app_details_name))).setText(appItem.customItemDisplayName != null ? appItem.customItemDisplayName : appItem.displayName);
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
                    if (activity instanceof AllAppsActivity) {
                        var aaa = (AllAppsActivity)activity;
                        aaa.openAppBannerPicker(appItem);
                    }
                }
                ad.dismiss();
            });
            viewDetailsDialog.findViewById(R.id.ll_dialog_app_details_app_info).setOnClickListener((v) -> {
                if (activity instanceof AllAppsActivity) ((AllAppsActivity)activity).showAppInfo(position);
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
                        if (activity instanceof AllAppsActivity)
                            ((AllAppsActivity) activity).askAppUninstall(position);
                        ad.dismiss();
                    });
                }
            }

            ad.show();
            return true;
        });
    }

    @Override
    public int getItemCount() {
        return list.size();
    }

    public interface OnAppItemModifiedListener {
        void onAppItemModified();
    }

    public void setOnAppItemModifiedListener(OnAppItemModifiedListener listener) {
        this.appItemModifiedListener = listener;
    }
}
