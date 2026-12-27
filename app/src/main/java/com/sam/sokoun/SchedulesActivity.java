package com.sam.sokoun;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;

import java.util.ArrayList;
import java.util.List;

/** The recurring windows list. */
public class SchedulesActivity extends AppCompatActivity implements ScheduleAdapter.Listener {

    private ScheduleAdapter adapter;
    private TextView empty;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_schedules);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationIcon(R.drawable.ic_back);
        toolbar.setNavigationOnClickListener(v -> finish());

        empty = findViewById(R.id.empty);
        RecyclerView list = findViewById(R.id.list);
        list.setLayoutManager(new LinearLayoutManager(this));
        adapter = new ScheduleAdapter(this);
        list.setAdapter(adapter);

        ExtendedFloatingActionButton fab = findViewById(R.id.fab);
        fab.setOnClickListener(v -> startActivity(new Intent(this, ScheduleEditActivity.class)));
    }

    @Override protected void onResume() {
        super.onResume();
        List<Schedule> list = Schedule.parse(Prefs.schedulesJson(this));
        adapter.setData(list);
        empty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void save(List<Schedule> list) {
        Prefs.setSchedulesJson(this, Schedule.toJson(list));
        SessionCtl.reconcile(this);
        adapter.setData(list);
        empty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
    }

    @Override public void onToggle(Schedule s, boolean enabled) {
        List<Schedule> list = Schedule.parse(Prefs.schedulesJson(this));
        for (Schedule x : list) if (x.id.equals(s.id)) x.enabled = enabled;
        save(list);
    }

    @Override public void onOpen(Schedule s) {
        Intent i = new Intent(this, ScheduleEditActivity.class);
        i.putExtra("id", s.id);
        startActivity(i);
    }

    @Override public void onLong(Schedule s) {
        new AlertDialog.Builder(this)
                .setTitle("تمسح الجدول؟")
                .setMessage(s.name == null || s.name.isEmpty() ? "الجدول ده هيتشال." : "«" + s.name + "» هيتشال.")
                .setPositiveButton("امسح", (d, w) -> {
                    List<Schedule> list = Schedule.parse(Prefs.schedulesJson(this));
                    List<Schedule> next = new ArrayList<>();
                    for (Schedule x : list) if (!x.id.equals(s.id)) next.add(x);
                    save(next);
                })
                .setNegativeButton("بلاش", null)
                .show();
    }
}
