package com.sam.sokoun;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.EditText;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButtonToggleGroup;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Choosing which apps lose the internet. */
public class AppsActivity extends AppCompatActivity implements AppListAdapter.Listener {

    private AppListAdapter adapter;
    private TextView footer, modeHint;
    private MaterialButtonToggleGroup modeGroup;
    private List<AppCatalog.App> apps;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_apps);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationIcon(R.drawable.ic_back);
        toolbar.setNavigationOnClickListener(v -> finish());

        footer = findViewById(R.id.footer);
        modeHint = findViewById(R.id.modeHint);
        modeGroup = findViewById(R.id.modeGroup);
        RecyclerView list = findViewById(R.id.list);
        list.setLayoutManager(new LinearLayoutManager(this));
        adapter = new AppListAdapter(this, this);
        list.setAdapter(adapter);

        modeGroup.check(Prefs.mode(this) == Prefs.MODE_ALLOW ? R.id.modeAllow : R.id.modeBlock);
        modeGroup.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (!isChecked) return;
            int newMode = checkedId == R.id.modeAllow ? Prefs.MODE_ALLOW : Prefs.MODE_BLOCK;
            if (newMode == Prefs.mode(this)) return;
            if (newMode == Prefs.MODE_ALLOW) {
                confirmAllowMode();
            } else {
                Prefs.setMode(this, Prefs.MODE_BLOCK);
                updateHint();
                SessionCtl.reconcile(this);
            }
        });

        EditText search = findViewById(R.id.search);
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { adapter.filter(s.toString()); }
            @Override public void afterTextChanged(Editable s) {}
        });

        apps = AppCatalog.load(this);
        adapter.setData(apps, Prefs.blocked(this));
        updateFooter();
        updateHint();
    }

    private void confirmAllowMode() {
        new AlertDialog.Builder(this)
                .setTitle("اسمح بالمحدد فقط")
                .setMessage("في الوضع ده كل التطبيقات هتتقفل عن الإنترنت إلا اللي تختاره. ده ممكن يقفل حتى تطبيقات النظام اللي بتحدّث الوقت أو بتزامن حسابك. متأكد؟")
                .setPositiveButton("تمام", (d, w) -> {
                    Prefs.setMode(this, Prefs.MODE_ALLOW);
                    updateHint();
                    SessionCtl.reconcile(this);
                })
                .setNegativeButton("لا، احجب المحدد بس", (d, w) -> {
                    modeGroup.check(R.id.modeBlock);
                    Prefs.setMode(this, Prefs.MODE_BLOCK);
                    updateHint();
                })
                .show();
    }

    private void updateHint() {
        if (Prefs.mode(this) == Prefs.MODE_ALLOW) {
            modeHint.setText("كل التطبيقات محجوبة عن الإنترنت، إلا اللي تختارها هنا.");
        } else {
            modeHint.setText("التطبيقات اللي تختارها هتتقفل عن الإنترنت وقت الحجب، والباقي هيفضل شغّال عادي.");
        }
    }

    private void updateFooter() {
        Set<String> blocked = Prefs.blocked(this);
        int total = apps == null ? 0 : apps.size();
        footer.setText("المختار: " + Fmt.apps(blocked.size()) + " من " + Fmt.apps(total));
    }

    @Override public void onToggle(String pkg, boolean blocked) {
        Set<String> now = Prefs.blocked(this);
        Set<String> next = new HashSet<>(now);
        if (blocked) next.add(pkg); else next.remove(pkg);
        Prefs.setBlocked(this, next);
        updateFooter();
        SessionCtl.reconcile(this);
    }

    @Override protected void onResume() {
        super.onResume();
        adapter.setSelected(Prefs.blocked(this));
        updateFooter();
        updateHint();
    }
}
