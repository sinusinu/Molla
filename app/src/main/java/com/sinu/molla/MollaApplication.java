// Copyright 2022-2026 Woohyun Shin (sinusinu)
// SPDX-License-Identifier: GPL-3.0-only

package com.sinu.molla;

import android.app.Application;

import java.util.HashMap;

public class MollaApplication extends Application {
    private WallpaperCache wallpaperCache;
    private HashMap<String, AppItemIcon> iconCache;
    private CustomShortcutManager customShortcutManager;

    @Override
    public void onCreate() {
        super.onCreate();

        wallpaperCache = new WallpaperCache(getApplicationContext());
        iconCache = new HashMap<>();
        customShortcutManager = new CustomShortcutManager(this);
    }

    public WallpaperCache getWallpaperCache() {
        return wallpaperCache;
    }

    public AppItemIcon getCachedAppIcon(String key) {
        if (!iconCache.containsKey(key)) return null;
        return iconCache.get(key);
    }

    public void invalidateCachedAppIcon(String key) {
        iconCache.remove(key);
    }

    public void cacheAppIcon(String key, AppItemIcon value) {
        iconCache.put(key, value);
    }

    public CustomShortcutManager getCustomShortcutManager() {
        return customShortcutManager;
    }

    @Override
    public void onLowMemory() {
        super.onLowMemory();

        iconCache.clear();
    }
}
