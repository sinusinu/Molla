package com.sinu.molla;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;
import android.view.Window;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.resource.bitmap.DownsampleStrategy;
import com.bumptech.glide.request.FutureTarget;
import com.sinu.molla.databinding.ActivityBannerPickerBinding;

import java.io.File;
import java.io.FileOutputStream;
import java.util.concurrent.ExecutionException;

public class BannerPickerActivity extends AppCompatActivity {
    public static final String EXTRA_PACKAGE_NAME = "com.sinu.molla.BannerPickerActivity.EXTRA_PACKAGE_NAME";
    public static final String EXTRA_DISPLAY_NAME = "com.sinu.molla.BannerPickerActivity.EXTRA_DISPLAY_NAME";

    ActivityBannerPickerBinding binding;

    ActivityResultLauncher<Intent> pickMedia;

    String packageName;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());

        packageName = getIntent().getStringExtra(EXTRA_PACKAGE_NAME);
        String displayName = getIntent().getStringExtra(EXTRA_DISPLAY_NAME);

        binding = ActivityBannerPickerBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        pickMedia = registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), (result) -> {
            if (result.getResultCode() == Activity.RESULT_OK) {
                var data = result.getData();
                if (data != null) {
                    var uri = data.getData();
                    Thread tLoadBannerImage = new Thread(() -> {
                        try {
                            FutureTarget<Bitmap> bannerTarget = Glide.with(this)
                                    .asBitmap()
                                    .load(uri)
                                    .override(512, 512)
                                    .downsample(DownsampleStrategy.CENTER_OUTSIDE)
                                    .submit();

                            Bitmap banner = bannerTarget.get();

                            File cbDir = new File(getFilesDir(), "custom_banners");
                            if (!cbDir.exists()) {
                                //noinspection ResultOfMethodCallIgnored
                                cbDir.mkdirs();
                            }
                            File cbFile = new File(cbDir, packageName + ".webp");

                            try (FileOutputStream fos = new FileOutputStream(cbFile, false)) {
                                //noinspection deprecation
                                banner.compress(Bitmap.CompressFormat.WEBP, 90, fos);
                            } finally {
                                Glide.with(this).clear(bannerTarget);
                            }
                        } catch (Exception e) {
                            Log.w("Molla", "Failed to load banner image!");
                            Log.w("Molla", e.toString());
                            this.runOnUiThread(() -> {
                                Toast.makeText(this, R.string.dialog_banner_picker_error_invalid_banner, Toast.LENGTH_SHORT).show();
                            });
                        }
                    });
                    tLoadBannerImage.start();
                    try { tLoadBannerImage.join(); } catch (InterruptedException ignored) {}

                    // should be done now
                    ((MollaApplication)getApplication()).invalidateCachedAppIcon(packageName);
                    setResult(RESULT_OK);
                    finish();
                }
            }
        });

        binding.tvBannerPickerTitle.setText(String.format(getString(R.string.dialog_banner_picker_title), displayName));

        binding.tvBannerPickerImage.setOnClickListener((v) -> {
            callBannerImagePicker();
        });

        binding.tvBannerPickerUnset.setOnClickListener((v) -> {
            // clear custom banner if exists
            File cbDir = new File(getFilesDir(), "custom_banners");
            if (!cbDir.exists()) {
                //noinspection ResultOfMethodCallIgnored
                cbDir.mkdirs();
            }
            File cbFile = new File(cbDir, packageName + ".webp");
            if (cbFile.exists()) {
                //noinspection ResultOfMethodCallIgnored
                cbFile.delete();
            }

            setResult(RESULT_OK);
            finish();
        });

        binding.tvBannerPickerCancel.setOnClickListener((v) -> {
            setResult(RESULT_CANCELED);
            finish();
        });
    }

    private void callBannerImagePicker() {
        Intent intentPickMedia = new Intent(Intent.ACTION_PICK);
        intentPickMedia.setType("image/*");
        try {
            pickMedia.launch(intentPickMedia);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, getString(R.string.dialog_custom_item_error_no_picker), Toast.LENGTH_LONG).show();
        }
    }
}
