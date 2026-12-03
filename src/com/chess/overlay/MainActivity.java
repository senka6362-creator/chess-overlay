package com.chess.overlay;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.media.projection.MediaProjectionManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {

    private static final int REQ_OVERLAY_FOR_START = 3001;
    private static final int REQ_MEDIA_PROJECTION = 3002;

    private TextView statusView;
    private boolean pendingStartAfterOverlay = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setBackgroundColor(Color.parseColor("#0F1115"));
        root.setPadding(48, 48, 48, 48);

        TextView titleView = new TextView(this);
        titleView.setText("CHESS OVERLAY");
        titleView.setTextSize(26f);
        titleView.setTextColor(Color.WHITE);
        titleView.setGravity(Gravity.CENTER);

        statusView = new TextView(this);
        statusView.setTextSize(14f);
        statusView.setTextColor(Color.parseColor("#9CA3AF"));
        statusView.setGravity(Gravity.CENTER);
        statusView.setPadding(0, 16, 0, 36);

        Button btnStart = new Button(this);
        btnStart.setText("Начать чит");
        btnStart.setTextSize(17f);
        btnStart.setTextColor(Color.WHITE);
        GradientDrawable startBg = new GradientDrawable();
        startBg.setColor(Color.parseColor("#16A34A"));
        startBg.setCornerRadius(24f);
        btnStart.setBackground(startBg);
        btnStart.setPadding(40, 28, 40, 28);
        btnStart.setLayoutParams(new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ));
        btnStart.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                onStartCheatClicked();
            }
        });

        Button btnSettings = new Button(this);
        btnSettings.setText("Настройки");
        btnSettings.setTextSize(16f);
        btnSettings.setTextColor(Color.WHITE);
        GradientDrawable settingsBg = new GradientDrawable();
        settingsBg.setColor(Color.parseColor("#1F2937"));
        settingsBg.setCornerRadius(24f);
        settingsBg.setStroke(2, Color.parseColor("#374151"));
        btnSettings.setBackground(settingsBg);
        btnSettings.setPadding(40, 26, 40, 26);
        LinearLayout.LayoutParams settingsLp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        );
        settingsLp.topMargin = 20;
        btnSettings.setLayoutParams(settingsLp);
        btnSettings.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, SettingsActivity.class));
            }
        });

        Button btnStop = new Button(this);
        btnStop.setText("Остановить оверлей");
        btnStop.setTextSize(14f);
        btnStop.setTextColor(Color.parseColor("#FCA5A5"));
        GradientDrawable stopBg = new GradientDrawable();
        stopBg.setColor(Color.parseColor("#18181B"));
        stopBg.setCornerRadius(20f);
        stopBg.setStroke(2, Color.parseColor("#7F1D1D"));
        btnStop.setBackground(stopBg);
        btnStop.setPadding(32, 20, 32, 20);
        LinearLayout.LayoutParams stopLp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        );
        stopLp.topMargin = 20;
        btnStop.setLayoutParams(stopLp);
        btnStop.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                stopService(new Intent(MainActivity.this, OverlayService.class));
                AppPrefs.playDeactivateSound(MainActivity.this);
                Toast.makeText(MainActivity.this, "Оверлей остановлен", Toast.LENGTH_SHORT).show();
                refreshPermissionStatus();
            }
        });

        root.addView(titleView);
        root.addView(statusView);
        root.addView(btnStart);
        root.addView(btnSettings);
        root.addView(btnStop);

        setContentView(root);
        refreshPermissionStatus();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshPermissionStatus();
        if (pendingStartAfterOverlay && hasOverlayPermission()) {
            pendingStartAfterOverlay = false;
            launchScreenCapturePrompt();
        }
    }

    private void refreshPermissionStatus() {
        if (hasOverlayPermission()) {
            statusView.setText("Поверх других приложений: ВЫДАНО");
        } else {
            statusView.setText("Поверх других приложений: НЕ ВЫДАНО");
        }
    }

    private boolean hasOverlayPermission() {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(this);
    }

    private void onStartCheatClicked() {
        if (!hasOverlayPermission()) {
            pendingStartAfterOverlay = true;
            Toast.makeText(this, "Сначала выдай разрешение «Поверх других приложений»", Toast.LENGTH_LONG).show();
            openOverlayPermissionScreen(REQ_OVERLAY_FOR_START);
            return;
        }
        launchScreenCapturePrompt();
    }

    private void openOverlayPermissionScreen(int requestCode) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Intent intent = new Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:" + getPackageName())
            );
            startActivityForResult(intent, requestCode);
        }
    }

    private void launchScreenCapturePrompt() {
        MediaProjectionManager mpm = (MediaProjectionManager) getSystemService(MEDIA_PROJECTION_SERVICE);
        if (mpm != null) {
            startActivityForResult(mpm.createScreenCaptureIntent(), REQ_MEDIA_PROJECTION);
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_OVERLAY_FOR_START) {
            refreshPermissionStatus();
            if (hasOverlayPermission()) {
                pendingStartAfterOverlay = false;
                launchScreenCapturePrompt();
            } else {
                pendingStartAfterOverlay = false;
                Toast.makeText(this, "Без разрешения «Поверх других приложений» чит не запустится", Toast.LENGTH_SHORT).show();
            }
        } else if (requestCode == REQ_MEDIA_PROJECTION) {
            if (resultCode == RESULT_OK && data != null) {
                Intent svcIntent = new Intent(this, OverlayService.class);
                svcIntent.putExtra("resultCode", resultCode);
                svcIntent.putExtra("data", data);
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    startForegroundService(svcIntent);
                } else {
                    startService(svcIntent);
                }
                AppPrefs.playActivateSound(this);
                finish();
            } else {
                Toast.makeText(this, "Захват экрана отменён", Toast.LENGTH_SHORT).show();
            }
        }
    }
}
