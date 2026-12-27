package com.sam.sokoun;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.materialswitch.MaterialSwitch;

/** App-level switches and the Android permissions that keep it alive. */
public class SettingsActivity extends AppCompatActivity {

    private MaterialSwitch swAlways;
    private TextView exactState, updateState;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationIcon(R.drawable.ic_back);
        toolbar.setNavigationOnClickListener(v -> finish());

        swAlways = findViewById(R.id.swAlways);
        exactState = findViewById(R.id.exactState);
        TextView version = findViewById(R.id.version);
        updateState = findViewById(R.id.updateState);
        version.setText("سكون " + Updater.installedName(this));

        swAlways.setChecked(Prefs.alwaysOn(this));
        swAlways.setOnCheckedChangeListener((b, checked) -> {
            Prefs.setAlwaysOn(this, checked);
            SessionCtl.reconcile(this);
            refresh();
        });

        MaterialButton btnNotifications = findViewById(R.id.btnNotifications);
        btnNotifications.setOnClickListener(v -> {
            try {
                Intent i = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS);
                i.putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
                startActivity(i);
            } catch (ActivityNotFoundException e) {
                openAppDetails();
            }
        });

        MaterialButton btnBattery = findViewById(R.id.btnBattery);
        btnBattery.setOnClickListener(v -> {
            try {
                Intent i = new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS);
                startActivity(i);
            } catch (ActivityNotFoundException e) {
                openAppDetails();
            }
        });

        findViewById(R.id.btnCheckUpdate).setOnClickListener(v -> {
            updateState.setText("بيدوّر على تحديث…");
            Updater.check(this, true, new Updater.Callback() {
                @Override public void onResult(final Updater.Offer offer) {
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            updateState.setText(Updater.describe(SettingsActivity.this, offer));
                        }
                    });
                }
            });
        });

        MaterialButton btnExact = findViewById(R.id.btnExact);
        btnExact.setOnClickListener(v -> {
            if (Build.VERSION.SDK_INT >= 31) {
                try {
                    Intent i = new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                            Uri.parse("package:" + getPackageName()));
                    startActivity(i);
                    return;
                } catch (ActivityNotFoundException ignored) {
                }
            }
            Toast.makeText(this, "المنبّهات الدقيقة مش محتاجة إذن على النسخة دي", Toast.LENGTH_SHORT).show();
        });
    }

    private void openAppDetails() {
        try {
            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + getPackageName())));
        } catch (ActivityNotFoundException ignored) {
        }
    }

    @Override protected void onResume() {
        super.onResume();
        refresh();
    }

    private void refresh() {
        swAlways.setChecked(Prefs.alwaysOn(this));
        boolean exact = true;
        if (Build.VERSION.SDK_INT >= 31) {
            android.app.AlarmManager am = (android.app.AlarmManager) getSystemService(ALARM_SERVICE);
            exact = am == null || am.canScheduleExactAlarms();
        }
        exactState.setText(exact
                ? "المنبّهات الدقيقة شغّالة: الجداول هتبدأ في وقتها بالظبط."
                : "المنبّهات الدقيقة مقفولة: الجداول ممكن تتأخر شوية عن وقتها. دوس الزرار فوق واسمح.");
    }
}
