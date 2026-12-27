package com.sam.sokoun;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.VpnService;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.MenuItem;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.content.ContextCompat;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.card.MaterialCardView;

import java.time.ZonedDateTime;
import java.util.List;
import java.util.Set;

/** The home screen: state, the focus session, and today's numbers. */
public class MainActivity extends AppCompatActivity {

    private static final int REQ_VPN = 10;
    private static final int REQ_NOTIF = 11;

    private TextView statusTitle, statusBig, statusSub, todayCount, todayLabel, appsCount, schedNext, noteText;
    private MaterialButton btnAction, btnApps, btnSchedules, btnLog;
    private MaterialButtonToggleGroup durGroup;
    private LinearLayout todayApps;
    private MaterialCardView cardUpdate;
    private TextView updateText;
    private int pendingMinutes = 25;
    private Updater.Offer currentOffer;

    private final Handler ticker = new Handler(Looper.getMainLooper());
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            render();
            ticker.postDelayed(this, 1000);
        }
    };

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        Notify.ensureChannels(this);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.inflateMenu(R.menu.menu_main);
        toolbar.setOnMenuItemClickListener(new Toolbar.OnMenuItemClickListener() {
            @Override public boolean onMenuItemClick(MenuItem item) {
                if (item.getItemId() == R.id.action_settings) {
                    startActivity(new Intent(MainActivity.this, SettingsActivity.class));
                    return true;
                }
                return false;
            }
        });

        statusTitle = findViewById(R.id.statusTitle);
        statusBig = findViewById(R.id.statusBig);
        statusSub = findViewById(R.id.statusSub);
        todayCount = findViewById(R.id.todayCount);
        todayLabel = findViewById(R.id.todayLabel);
        todayApps = findViewById(R.id.todayApps);
        appsCount = findViewById(R.id.appsCount);
        schedNext = findViewById(R.id.schedNext);
        noteText = findViewById(R.id.noteText);
        btnAction = findViewById(R.id.btnAction);
        btnApps = findViewById(R.id.btnApps);
        btnSchedules = findViewById(R.id.btnSchedules);
        btnLog = findViewById(R.id.btnLog);
        durGroup = findViewById(R.id.durGroup);
        cardUpdate = findViewById(R.id.cardUpdate);
        updateText = findViewById(R.id.updateText);

        durGroup.check(durationId(Prefs.lastDuration(this)));

        btnAction.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (SessionCtl.sessionActive(MainActivity.this)) {
                    SessionCtl.stopSession(MainActivity.this);
                    render();
                    return;
                }
                if (Prefs.blocked(MainActivity.this).isEmpty()) {
                    Toast.makeText(MainActivity.this, "اختار التطبيقات اللي عايز تحجبها الأول", Toast.LENGTH_SHORT).show();
                    startActivity(new Intent(MainActivity.this, AppsActivity.class));
                    return;
                }
                startProtection(selectedMinutes());
            }
        });

        btnApps.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { startActivity(new Intent(MainActivity.this, AppsActivity.class)); }
        });
        btnSchedules.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { startActivity(new Intent(MainActivity.this, SchedulesActivity.class)); }
        });
        btnLog.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { startActivity(new Intent(MainActivity.this, LogActivity.class)); }
        });

        findViewById(R.id.btnUpdate).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (currentOffer == null) return;
                if (!Updater.canInstall(MainActivity.this)) {
                    Toast.makeText(MainActivity.this, "أندرويد محتاج تسمح لسكون إنه يثبّت تحديث", Toast.LENGTH_LONG).show();
                    Updater.askInstallPermission(MainActivity.this);
                    return;
                }
                Toast.makeText(MainActivity.this, "بنزّل التحديث…", Toast.LENGTH_SHORT).show();
                Updater.downloadAndInstall(MainActivity.this, currentOffer, new Updater.Callback() {
                    @Override public void onResult(final Updater.Offer offer) {
                        runOnUiThread(new Runnable() {
                            @Override public void run() {
                                if ("installing".equals(offer.reason)) {
                                    cardUpdate.setVisibility(View.GONE);
                                } else {
                                    Toast.makeText(MainActivity.this, Updater.describe(MainActivity.this, offer),
                                            Toast.LENGTH_LONG).show();
                                }
                            }
                        });
                    }
                });
            }
        });
        findViewById(R.id.btnLater).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (currentOffer != null) {
                    Updater.prefs(MainActivity.this).edit().putInt("dismissed", currentOffer.versionCode).apply();
                }
                cardUpdate.setVisibility(View.GONE);
            }
        });

        if (Build.VERSION.SDK_INT >= 33
                && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIF);
        }
        SessionCtl.reconcile(this);
    }

    private int durationId(int minutes) {
        switch (minutes) {
            case 15: return R.id.dur15;
            case 45: return R.id.dur45;
            case 60: return R.id.dur60;
            case 90: return R.id.dur90;
            default: return R.id.dur25;
        }
    }

    private int selectedMinutes() {
        int id = durGroup.getCheckedButtonId();
        if (id == R.id.dur15) return 15;
        if (id == R.id.dur45) return 45;
        if (id == R.id.dur60) return 60;
        if (id == R.id.dur90) return 90;
        return 25;
    }

    private void startProtection(int minutes) {
        pendingMinutes = minutes;
        Intent prep = VpnService.prepare(this);
        if (prep != null) {
            try {
                startActivityForResult(prep, REQ_VPN);
            } catch (Throwable t) {
                Toast.makeText(this, "مش قادر أفتح شاشة إذن الـ VPN", Toast.LENGTH_LONG).show();
            }
            return;
        }
        SessionCtl.startSession(this, minutes, "جلسة تركيز");
        render();
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_VPN) {
            if (resultCode == RESULT_OK) {
                SessionCtl.startSession(this, pendingMinutes, "جلسة تركيز");
            } else {
                Toast.makeText(this, "من غير إذن الـ VPN مفيش حجب", Toast.LENGTH_LONG).show();
            }
            render();
        }
    }

    /** Shows a newer version if one was found, then checks in the background. */
    private void refreshUpdate() {
        Updater.Offer pending = Updater.pending(this);
        showOffer(pending);
        Updater.check(this, false, new Updater.Callback() {
            @Override public void onResult(final Updater.Offer offer) {
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (offer != null && offer.available) showOffer(offer);
                    }
                });
            }
        });
    }

    private void showOffer(Updater.Offer offer) {
        currentOffer = offer;
        if (offer == null || !offer.available) {
            cardUpdate.setVisibility(View.GONE);
            return;
        }
        int dismissed = Updater.prefs(this).getInt("dismissed", 0);
        if (offer.versionCode <= dismissed) {
            cardUpdate.setVisibility(View.GONE);
            return;
        }
        updateText.setText(Updater.describe(this, offer) + ". التنزيل من GitHub.");
        cardUpdate.setVisibility(View.VISIBLE);
    }

    @Override protected void onResume() {
        super.onResume();
        render();
        refreshUpdate();
        ticker.removeCallbacks(tick);
        ticker.post(tick);
    }

    @Override protected void onPause() {
        super.onPause();
        ticker.removeCallbacks(tick);
    }

    private void render() {
        Set<String> blocked = Prefs.blocked(this);
        boolean session = SessionCtl.sessionActive(this);
        String rule = SessionCtl.activeRuleLabel(this);
        List<Schedule> schedules = Schedule.parse(Prefs.schedulesJson(this));
        ZonedDateTime now = ZonedDateTime.now();

        if (session) {
            long end = Prefs.sessionEnd(this);
            statusTitle.setText("جلسة تركيز شغّالة");
            statusBig.setVisibility(View.VISIBLE);
            statusBig.setText(Fmt.dur(end - System.currentTimeMillis()));
            statusSub.setText("محجوب " + Fmt.apps(blocked.size()) + " لحد " + Fmt.clock(end));
            btnAction.setText("إيقاف الجلسة");
            btnAction.setIconResource(R.drawable.ic_stop);
            durGroup.setVisibility(View.GONE);
            findViewById(R.id.durHint).setVisibility(View.GONE);
        } else {
            statusBig.setVisibility(View.GONE);
            if (rule != null) {
                long change = ScheduleEngine.nextChangeAt(schedules, now);
                statusTitle.setText("الحماية شغّالة");
                statusSub.setText(rule + (change > 0 ? " لحد " + Fmt.clock(change) : "")
                        + " — محجوب " + Fmt.apps(blocked.size()));
            } else {
                statusTitle.setText("الحماية واقفة");
                statusSub.setText(blocked.isEmpty()
                        ? "اختار التطبيقات اللي بتشتتك، وابدأ جلسة تركيز"
                        : "محجوب " + Fmt.apps(blocked.size()) + ". ابدأ جلسة تركيز عشان يتقفلوا.");
            }
            btnAction.setText("ابدأ جلسة تركيز");
            btnAction.setIconResource(R.drawable.ic_play);
            durGroup.setVisibility(View.VISIBLE);
            findViewById(R.id.durHint).setVisibility(View.VISIBLE);
        }

        appsCount.setText(Fmt.apps(blocked.size()));

        long todayStart = Fmt.startOfToday();
        LogStore store = LogStore.get(this);
        int count = store.countSince(todayStart);
        todayCount.setText(Fmt.num(count));
        todayLabel.setText(Fmt.attemptsLabel(count));
        todayApps.removeAllViews();
        List<Attempt> top = store.topApps(todayStart, 3);
        if (!top.isEmpty()) {
            StringBuilder sb = new StringBuilder("أكترها: ");
            for (int i = 0; i < top.size(); i++) {
                if (i > 0) sb.append("، ");
                sb.append(AppCatalog.label(this, top.get(i).pkg));
            }
            TextView tv = new TextView(this);
            tv.setText(sb.toString());
            tv.setTextAppearance(R.style.TABodySmall);
            tv.setTextColor(ContextCompat.getColor(this, R.color.onSurfaceVariant));
            todayApps.addView(tv);
        }

        long nextStart = ScheduleEngine.nextStartAt(schedules, now);
        int enabled = 0;
        for (Schedule s : schedules) if (s.enabled) enabled++;
        if (schedules.isEmpty()) {
            schedNext.setText("مفيش جداول");
        } else {
            schedNext.setText(nextStart > 0
                    ? Fmt.schedules(enabled) + " شغّال — الجاي " + Fmt.dayLabel(nextStart) + " " + Fmt.clock(nextStart)
                    : "كل الجداول واقفة");
        }

        noteText.setText(note());
    }

    private String note() {
        if (otherVpnActive() && !BlockerService.running) {
            return "في VPN تاني شغّال دلوقتي. أندرويد بيسمح بواحد بس، فسكون مش قادر يحمي. اقفل التاني وشغّل الحماية.";
        }
        if (!Prefs.blocked(this).isEmpty() && VpnService.prepare(this) != null) {
            return "محتاج إذن الـ VPN من أندرويد مرة واحدة بس. اضغط ابدأ جلسة تركيز وهيطلبكه.";
        }
        return "أندرويد بيسمح بـ VPN واحد بس في نفس الوقت. لو شغّلت VPN تاني، واحد منهم هيقف.";
    }

    private boolean otherVpnActive() {
        try {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
            if (cm == null) return false;
            for (Network n : cm.getAllNetworks()) {
                NetworkCapabilities nc = cm.getNetworkCapabilities(n);
                if (nc != null && nc.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) return true;
            }
        } catch (Throwable ignored) {
        }
        return false;
    }
}
