package com.sam.sokoun;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.timepicker.MaterialTimePicker;
import com.google.android.material.timepicker.TimeFormat;

import java.util.ArrayList;
import java.util.List;

/** Creating or editing one recurring window. */
public class ScheduleEditActivity extends AppCompatActivity {

    private static final int[] DAY_IDS = {R.id.d0, R.id.d1, R.id.d2, R.id.d3, R.id.d4, R.id.d5, R.id.d6};

    private Schedule schedule;
    private TextInputEditText nameInput;
    private MaterialButtonToggleGroup dayGroup;
    private MaterialButton btnStart, btnEnd, btnDelete;
    private TextView whenHint;
    private boolean isNew = true;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_schedule_edit);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationIcon(R.drawable.ic_back);
        toolbar.setNavigationOnClickListener(v -> finish());

        nameInput = findViewById(R.id.nameInput);
        dayGroup = findViewById(R.id.dayGroup);
        btnStart = findViewById(R.id.btnStart);
        btnEnd = findViewById(R.id.btnEnd);
        btnDelete = findViewById(R.id.btnDelete);
        whenHint = findViewById(R.id.whenHint);

        String id = getIntent().getStringExtra("id");
        List<Schedule> all = Schedule.parse(Prefs.schedulesJson(this));
        for (Schedule s : all) {
            if (s.id.equals(id)) {
                schedule = s;
                isNew = false;
            }
        }
        if (schedule == null) {
            schedule = new Schedule();
            schedule.name = "";
            schedule.dayMask = 0x7F;
            schedule.startMin = 9 * 60;
            schedule.endMin = 12 * 60;
        }

        toolbar.setTitle(isNew ? "جدول جديد" : "تعديل الجدول");
        nameInput.setText(schedule.name);
        for (int ui = 0; ui < 7; ui++) {
            int bit = Fmt.uiIndexToBit(ui);
            if ((schedule.dayMask & (1 << bit)) != 0) dayGroup.check(DAY_IDS[ui]);
        }
        btnDelete.setVisibility(isNew ? View.GONE : View.VISIBLE);

        btnStart.setOnClickListener(v -> pickTime(true));
        btnEnd.setOnClickListener(v -> pickTime(false));
        findViewById(R.id.btnSave).setOnClickListener(v -> save());
        btnDelete.setOnClickListener(v -> delete());

        refreshLabels();
    }

    private void pickTime(boolean start) {
        int minutes = start ? schedule.startMin : schedule.endMin;
        MaterialTimePicker picker = new MaterialTimePicker.Builder()
                .setTimeFormat(TimeFormat.CLOCK_12H)
                .setHour(minutes / 60)
                .setMinute(minutes % 60)
                .setTitleText(start ? "وقت البداية" : "وقت النهاية")
                .build();
        picker.addOnPositiveButtonClickListener(v -> {
            int m = picker.getHour() * 60 + picker.getMinute();
            if (start) schedule.startMin = m; else schedule.endMin = m;
            refreshLabels();
        });
        picker.show(getSupportFragmentManager(), "time");
    }

    private void refreshLabels() {
        btnStart.setText("من " + Fmt.time(schedule.startMin));
        btnEnd.setText("لـ " + Fmt.time(schedule.endMin));
        int dur = schedule.durationMinutes();
        String extra = schedule.endMin == schedule.startMin ? "طول اليوم" : Fmt.durMinutes(dur);
        whenHint.setText(dur >= 24 * 60 ? extra
                : (schedule.endMin < schedule.startMin ? extra + " — بيمتد لبكرة" : extra));
    }

    private int readDayMask() {
        int mask = 0;
        for (int ui = 0; ui < 7; ui++) {
            if (dayGroup.getCheckedButtonIds().contains(DAY_IDS[ui])) mask |= (1 << Fmt.uiIndexToBit(ui));
        }
        return mask;
    }

    private void save() {
        int mask = readDayMask();
        if (mask == 0) {
            Toast.makeText(this, "اختار يوم واحد على الأقل", Toast.LENGTH_SHORT).show();
            return;
        }
        schedule.dayMask = mask;
        String name = nameInput.getText() == null ? "" : nameInput.getText().toString().trim();
        schedule.name = name.isEmpty() ? "جدول" : name;

        List<Schedule> all = Schedule.parse(Prefs.schedulesJson(this));
        List<Schedule> next = new ArrayList<>();
        boolean replaced = false;
        for (Schedule s : all) {
            if (s.id.equals(schedule.id)) {
                next.add(schedule);
                replaced = true;
            } else {
                next.add(s);
            }
        }
        if (!replaced) next.add(schedule);
        Prefs.setSchedulesJson(this, Schedule.toJson(next));
        SessionCtl.reconcile(this);
        finish();
    }

    private void delete() {
        List<Schedule> all = Schedule.parse(Prefs.schedulesJson(this));
        List<Schedule> next = new ArrayList<>();
        for (Schedule s : all) if (!s.id.equals(schedule.id)) next.add(s);
        Prefs.setSchedulesJson(this, Schedule.toJson(next));
        SessionCtl.reconcile(this);
        finish();
    }
}
