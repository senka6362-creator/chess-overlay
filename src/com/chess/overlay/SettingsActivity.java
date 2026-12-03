package com.chess.overlay;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.List;

public class SettingsActivity extends Activity {

    private TextView overlayPermRowValue;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.parseColor("#0F1115"));

        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(36, 36, 36, 48);

        TextView header = new TextView(this);
        header.setText("НАСТРОЙКИ");
        header.setTextSize(24f);
        header.setTextColor(Color.WHITE);
        header.setPadding(0, 0, 0, 24);
        container.addView(header);

        container.addView(sectionTitle("Проверка разрешений"));

        LinearLayout permBox = new LinearLayout(this);
        permBox.setOrientation(LinearLayout.VERTICAL);
        permBox.setBackground(cardDrawable());
        permBox.setPadding(20, 16, 20, 16);

        LinearLayout overlayRow = new LinearLayout(this);
        overlayRow.setOrientation(LinearLayout.HORIZONTAL);
        overlayRow.setGravity(Gravity.CENTER_VERTICAL);
        overlayRow.setPadding(12, 18, 12, 18);
        overlayRow.setClickable(true);
        overlayRow.setFocusable(true);
        overlayRow.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openOverlayPermissionsList();
            }
        });

        TextView overlayRowTitle = new TextView(this);
        overlayRowTitle.setText("Поверх других приложений ->");
        overlayRowTitle.setTextSize(15f);
        overlayRowTitle.setTextColor(Color.WHITE);
        overlayRowTitle.setLayoutParams(new LinearLayout.LayoutParams(
            0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f
        ));

        overlayPermRowValue = new TextView(this);
        overlayPermRowValue.setTextSize(13f);
        overlayPermRowValue.setPadding(16, 0, 0, 0);

        overlayRow.addView(overlayRowTitle);
        overlayRow.addView(overlayPermRowValue);
        permBox.addView(overlayRow);
        container.addView(permBox);

        container.addView(sectionTitle("Выбор цветов"));
        container.addView(colorPickerCard("Цвет Атаки", AppPrefs.getAtkColor(this), true, 0));
        container.addView(colorPickerCard("Цвет Защиты", AppPrefs.getDefColor(this), true, 1));
        container.addView(colorPickerCard("Цвет Бриллиантового хода", AppPrefs.getBrillColor(this), true, 2));

        container.addView(sectionTitle("Звуки"));

        LinearLayout soundsBox = new LinearLayout(this);
        soundsBox.setOrientation(LinearLayout.VERTICAL);
        soundsBox.setBackground(cardDrawable());
        soundsBox.setPadding(24, 16, 24, 16);

        soundsBox.addView(soundCheckbox("Звук при активации чита", AppPrefs.isSoundOnEnabled(this), 0));
        soundsBox.addView(soundCheckbox("Звук при выключении чита", AppPrefs.isSoundOffEnabled(this), 1));
        soundsBox.addView(soundCheckbox("Звук при обнаружении доски", AppPrefs.isSoundBoardEnabled(this), 2));

        container.addView(soundsBox);

        Button btnBack = new Button(this);
        btnBack.setText("Назад в меню");
        btnBack.setTextSize(15f);
        btnBack.setTextColor(Color.WHITE);
        GradientDrawable backBg = new GradientDrawable();
        backBg.setColor(Color.parseColor("#2563EB"));
        backBg.setCornerRadius(22f);
        btnBack.setBackground(backBg);
        btnBack.setPadding(32, 24, 32, 24);
        LinearLayout.LayoutParams backLp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        );
        backLp.topMargin = 32;
        btnBack.setLayoutParams(backLp);
        btnBack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        container.addView(btnBack);

        scroll.addView(container);
        setContentView(scroll);
        refreshPermissions();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshPermissions();
    }

    private void refreshPermissions() {
        boolean granted = Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(this);
        if (granted) {
            overlayPermRowValue.setText("ВЫДАНО");
            overlayPermRowValue.setTextColor(Color.parseColor("#4ADE80"));
        } else {
            overlayPermRowValue.setText("НЕ ВЫДАНО");
            overlayPermRowValue.setTextColor(Color.parseColor("#F87171"));
        }
    }

    private void openOverlayPermissionsList() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            try {
                Intent intent = new Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName())
                );
                startActivity(intent);
                return;
            } catch (Throwable ignored) {
            }
        }
        try {
            startActivity(new Intent(Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS));
        } catch (Throwable ignored) {
            Toast.makeText(this, "Открой настройки приложений вручную", Toast.LENGTH_SHORT).show();
        }
    }

    private TextView sectionTitle(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(15f);
        tv.setTextColor(Color.parseColor("#9CA3AF"));
        tv.setPadding(4, 24, 0, 12);
        return tv;
    }

    private GradientDrawable cardDrawable() {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(Color.parseColor("#161920"));
        gd.setCornerRadius(20f);
        gd.setStroke(2, Color.parseColor("#262B36"));
        return gd;
    }

    private CheckBox soundCheckbox(String title, boolean checked, final int mode) {
        CheckBox cb = new CheckBox(this);
        cb.setText(title);
        cb.setTextSize(15f);
        cb.setTextColor(Color.WHITE);
        cb.setChecked(checked);
        cb.setPadding(8, 14, 8, 14);
        cb.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                if (mode == 0) {
                    AppPrefs.setSoundOnEnabled(SettingsActivity.this, isChecked);
                    if (isChecked) AppPrefs.playActivateSound(SettingsActivity.this);
                } else if (mode == 1) {
                    AppPrefs.setSoundOffEnabled(SettingsActivity.this, isChecked);
                    if (isChecked) AppPrefs.playDeactivateSound(SettingsActivity.this);
                } else {
                    AppPrefs.setSoundBoardEnabled(SettingsActivity.this, isChecked);
                    if (isChecked) AppPrefs.playBoardFoundSound(SettingsActivity.this);
                }
            }
        });
        return cb;
    }

    private LinearLayout colorPickerCard(final String label, String initialHex, boolean unused, final int slot) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(cardDrawable());
        box.setPadding(20, 16, 20, 16);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        );
        lp.bottomMargin = 14;
        box.setLayoutParams(lp);

        final TextView title = new TextView(this);
        title.setText(label + " (" + initialHex + ")");
        title.setTextSize(14f);
        title.setTextColor(Color.WHITE);
        title.setPadding(4, 0, 0, 12);
        box.addView(title);

        HorizontalScrollView hScroll = new HorizontalScrollView(this);
        hScroll.setHorizontalScrollBarEnabled(false);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);

        final List<Button> buttons = new ArrayList<>();

        for (int i = 0; i < AppPrefs.COLOR_HEXES.length; i++) {
            final String name = AppPrefs.COLOR_NAMES[i];
            final String hex = AppPrefs.COLOR_HEXES[i];
            final Button swatchBtn = new Button(this);
            swatchBtn.setText(name);
            swatchBtn.setTextSize(12f);
            boolean lightBg = "#FFFFFF".equalsIgnoreCase(hex) || "#FACC15".equalsIgnoreCase(hex);
            swatchBtn.setTextColor(lightBg ? Color.BLACK : Color.WHITE);

            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, 84
            );
            blp.rightMargin = 12;
            swatchBtn.setLayoutParams(blp);
            swatchBtn.setPadding(20, 0, 20, 0);
            swatchBtn.setTag(hex);

            swatchBtn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (slot == 0) AppPrefs.setAtkColor(SettingsActivity.this, hex);
                    else if (slot == 1) AppPrefs.setDefColor(SettingsActivity.this, hex);
                    else AppPrefs.setBrillColor(SettingsActivity.this, hex);

                    title.setText(label + " (" + hex + ")");
                    for (Button b : buttons) {
                        String bHex = (String) b.getTag();
                        boolean sel = hex.equalsIgnoreCase(bHex);
                        GradientDrawable gd = new GradientDrawable();
                        gd.setColor(Color.parseColor(bHex));
                        gd.setCornerRadius(16f);
                        gd.setStroke(sel ? 6 : 2, sel ? Color.WHITE : Color.parseColor("#374151"));
                        b.setBackground(gd);
                    }
                }
            });

            boolean isSel = hex.equalsIgnoreCase(initialHex);
            GradientDrawable gd = new GradientDrawable();
            gd.setColor(Color.parseColor(hex));
            gd.setCornerRadius(16f);
            gd.setStroke(isSel ? 6 : 2, isSel ? Color.WHITE : Color.parseColor("#374151"));
            swatchBtn.setBackground(gd);

            buttons.add(swatchBtn);
            row.addView(swatchBtn);
        }

        hScroll.addView(row);
        box.addView(hScroll);
        return box;
    }
}
