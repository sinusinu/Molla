package com.sinu.molla;

import android.content.pm.LauncherApps;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Build;
import android.os.Bundle;
import android.os.UserManager;
import android.util.Log;
import android.widget.Toast;

import androidx.annotation.RequiresApi;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.bumptech.glide.Glide;
import com.sinu.molla.databinding.ActivityPinShortcutBinding;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.UUID;

@RequiresApi(Build.VERSION_CODES.O)
public class PinShortcutActivity extends AppCompatActivity {
    ActivityPinShortcutBinding binding;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());

        binding = ActivityPinShortcutBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        var launcherApps = getSystemService(LauncherApps.class);
        var request = launcherApps.getPinItemRequest(getIntent());

        if (request == null || !request.isValid() || request.getRequestType() != LauncherApps.PinItemRequest.REQUEST_TYPE_SHORTCUT) {
            finish();
            return;
        }

        var shortcutInfo = request.getShortcutInfo();
        if (shortcutInfo == null) {
            finish();
            return;
        }

        AppItem.fetchAllAppsAsync(this, (items) -> {
            String packageName = shortcutInfo.getPackage();
            AppItem providerAppItem = null;
            for (var item : items) {
                if (packageName.equals(item.packageName)) {
                    providerAppItem = item;
                    break;
                }
            }
            if (providerAppItem == null) {
                finish();
                return;
            }
            String uuid = UUID.randomUUID().toString();
            String activityClassName = null;
            if (shortcutInfo.getActivity() != null) activityClassName = shortcutInfo.getActivity().getClassName();
            if (activityClassName == null) activityClassName = providerAppItem.activityName;

            // extract icon
            var shortcutDrawable = launcherApps.getShortcutIconDrawable(shortcutInfo, 0);
            if (shortcutDrawable != null) {
                int iconWidth = shortcutDrawable.getIntrinsicWidth();
                int iconHeight = shortcutDrawable.getIntrinsicHeight();
                if (iconWidth < 0 || iconHeight < 0) {
                    iconWidth = 128;
                    iconHeight = 128;
                }
                Bitmap iconBitmap = Bitmap.createBitmap(iconWidth, iconHeight, Bitmap.Config.ARGB_8888);
                Canvas canvas = new Canvas(iconBitmap);
                shortcutDrawable.setBounds(0, 0, canvas.getWidth(), canvas.getHeight());
                shortcutDrawable.draw(canvas);
                File f = new File(getFilesDir(), uuid + ".webp");
                try (FileOutputStream fos = new FileOutputStream(f, false)) {
                    //noinspection deprecation
                    iconBitmap.compress(Bitmap.CompressFormat.WEBP, 90, fos);
                } catch (Exception ignored) {
                } finally {
                    iconBitmap.recycle();
                }
            }

            // extract other thingies
            String label = (String)shortcutInfo.getShortLabel();
            if (label == null) label = providerAppItem.displayName;

            UserManager um = getSystemService(UserManager.class);
            long userSerial = um.getSerialNumberForUser(shortcutInfo.getUserHandle());

            AppItem newItem = new AppItem(
                    uuid,
                    providerAppItem.displayName,
                    label,
                    packageName,
                    providerAppItem.activityName,
                    activityClassName,
                    new ArrayList<>(),
                    shortcutInfo.getPackage(),
                    shortcutInfo.getId(),
                    userSerial
            );

            ((MollaApplication)getApplication()).getCustomShortcutManager().addCustomShortcut(newItem);

            request.accept();

            runOnUiThread(() -> {
                Toast.makeText(this, R.string.pin_shortcut_added, Toast.LENGTH_SHORT).show();
                finish();
            });
        }, true);
    }
}