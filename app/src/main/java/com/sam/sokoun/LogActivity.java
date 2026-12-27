package com.sam.sokoun;

import android.os.Bundle;
import android.view.MenuItem;
import android.view.View;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButtonToggleGroup;

import java.util.List;

/** Reviewing what was blocked, when and by which rule. */
public class LogActivity extends AppCompatActivity {

    private LogAdapter adapter;
    private TextView sumCount, sumApps, sumLabel, empty;
    private MaterialButtonToggleGroup rangeGroup;
    private long since = 0L;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_log);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationIcon(R.drawable.ic_back);
        toolbar.setNavigationOnClickListener(v -> finish());
        toolbar.inflateMenu(R.menu.menu_log);
        toolbar.setOnMenuItemClickListener(new Toolbar.OnMenuItemClickListener() {
            @Override public boolean onMenuItemClick(MenuItem item) {
                if (item.getItemId() == R.id.action_clear) {
                    confirmClear();
                    return true;
                }
                return false;
            }
        });

        sumCount = findViewById(R.id.sumCount);
        sumApps = findViewById(R.id.sumApps);
        sumLabel = findViewById(R.id.sumLabel);
        empty = findViewById(R.id.empty);
        rangeGroup = findViewById(R.id.rangeGroup);

        RecyclerView list = findViewById(R.id.logList);
        list.setLayoutManager(new LinearLayoutManager(this));
        adapter = new LogAdapter(this);
        list.setAdapter(adapter);

        rangeGroup.check(R.id.rangeToday);
        rangeGroup.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (!isChecked) return;
            if (checkedId == R.id.rangeToday) since = Fmt.startOfToday();
            else if (checkedId == R.id.rangeWeek) since = System.currentTimeMillis() - 7L * 24 * 3600 * 1000;
            else since = 0L;
            load();
        });
        since = Fmt.startOfToday();
    }

    private void confirmClear() {
        new AlertDialog.Builder(this)
                .setTitle("تمسح السجل؟")
                .setMessage("كل اللي اتمنع هيتشال من السجل. الحجب نفسه مش هيتأثر.")
                .setPositiveButton("امسح", (d, w) -> {
                    LogStore.get(this).clear();
                    load();
                })
                .setNegativeButton("بلاش", null)
                .show();
    }

    @Override protected void onResume() {
        super.onResume();
        load();
    }

    private void load() {
        LogStore store = LogStore.get(this);
        int count = store.countSince(since);
        int apps = store.appsSince(since);
        sumCount.setText(Fmt.num(count));
        sumLabel.setText(Fmt.attemptsLabel(count));
        sumApps.setText(apps == 0 ? "لسه مفيش حاجة" : "من " + Fmt.apps(apps));
        List<Attempt> rows = store.recent(since, null, 300);
        adapter.setData(rows);
        empty.setVisibility(rows.isEmpty() ? View.VISIBLE : View.GONE);
    }
}
