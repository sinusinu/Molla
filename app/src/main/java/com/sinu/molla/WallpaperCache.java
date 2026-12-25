// Copyright 2022-2026 Woohyun Shin (sinusinu)
// SPDX-License-Identifier: GPL-3.0-only

package com.sinu.molla;

import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.widget.ImageView;

import java.io.File;
import java.io.FileOutputStream;

public class WallpaperCache {
    private Drawable wallpaper = null;
    private boolean isWallpaperCached = false;

    public void setWallpaperOnImageView(Activity activity, ImageView wallpaperTarget, boolean shouldInvalidateCache) {
        if (shouldInvalidateCache || !isWallpaperCached) {
            if (new File(activity.getFilesDir(), "wallpaper.webp").exists()) {
                wallpaper = Drawable.createFromPath(new File(activity.getFilesDir(), "wallpaper.webp").getAbsolutePath());
            } else if (new File(activity.getFilesDir(), "wallpaper.jpg").exists()) {
                // NOTE: unlikely used code
                // found jpg wallpaper, convert to webp
                // jpg wallpaper will be used right now, but webp will be used next time updateWallpaper is called
                Bitmap b = BitmapFactory.decodeFile(new File(activity.getFilesDir(), "wallpaper.jpg").getAbsolutePath());
                wallpaper = new BitmapDrawable(activity.getResources(), b);

                try (FileOutputStream fos = new FileOutputStream(new File(activity.getFilesDir(), "wallpaper.webp"))) {
                    b.compress(Bitmap.CompressFormat.WEBP, 90, fos);
                } catch (Exception e) {
                    // in any case we land here, let's just keep using jpg wallpaper and try again next time
                    // noinspection ResultOfMethodCallIgnored
                    new File(activity.getFilesDir(), "wallpaper.webp").delete();
                }
            } else {
                wallpaper = null;
            }

            isWallpaperCached = true;
        }

        activity.runOnUiThread(() -> {
            wallpaperTarget.setImageDrawable(wallpaper);
        });
    }
}
