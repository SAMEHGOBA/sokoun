package com.sam.sokoun;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.materialswitch.MaterialSwitch;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** The app picker: search, switch per app, chosen apps pinned on top. */
public class AppListAdapter extends RecyclerView.Adapter<AppListAdapter.VH> {

    public interface Listener {
        void onToggle(String pkg, boolean blocked);
    }

    private final Context ctx;
    private final Listener listener;
    private final List<AppCatalog.App> all = new ArrayList<>();
    private final List<AppCatalog.App> shown = new ArrayList<>();
    private final Set<String> selected = new HashSet<>();
    private String query = "";

    public AppListAdapter(Context ctx, Listener listener) {
        this.ctx = ctx;
        this.listener = listener;
    }

    public void setData(List<AppCatalog.App> apps, Set<String> blocked) {
        all.clear();
        all.addAll(apps);
        selected.clear();
        selected.addAll(blocked);
        rebuild();
    }

    public void setSelected(Set<String> blocked) {
        selected.clear();
        selected.addAll(blocked);
        notifyDataSetChanged();
    }

    public void filter(String q) {
        query = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
        rebuild();
    }

    private void rebuild() {
        shown.clear();
        for (AppCatalog.App a : all) {
            if (query.isEmpty()
                    || a.label.toLowerCase(Locale.ROOT).contains(query)
                    || a.pkg.toLowerCase(Locale.ROOT).contains(query)) {
                shown.add(a);
            }
        }
        Collections.sort(shown, new Comparator<AppCatalog.App>() {
            @Override public int compare(AppCatalog.App a, AppCatalog.App b) {
                boolean sa = selected.contains(a.pkg);
                boolean sb = selected.contains(b.pkg);
                if (sa != sb) return sa ? -1 : 1;
                return a.label.compareToIgnoreCase(b.label);
            }
        });
        notifyDataSetChanged();
    }

    @NonNull @Override public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(ctx).inflate(R.layout.item_app, parent, false);
        return new VH(v);
    }

    @Override public void onBindViewHolder(@NonNull VH h, int position) {
        final AppCatalog.App a = shown.get(position);
        h.name.setText(a.label);
        h.pkg.setText(a.pkg);
        Drawable icon = AppCatalog.icon(ctx, a.pkg);
        if (icon != null) h.icon.setImageDrawable(icon);
        else h.icon.setImageResource(R.drawable.ic_apps);

        h.sw.setOnCheckedChangeListener(null);
        h.sw.setChecked(selected.contains(a.pkg));
        h.sw.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (isChecked) selected.add(a.pkg); else selected.remove(a.pkg);
            listener.onToggle(a.pkg, isChecked);
        });
        h.itemView.setOnClickListener(v -> h.sw.toggle());
    }

    @Override public int getItemCount() { return shown.size(); }

    static class VH extends RecyclerView.ViewHolder {
        final ImageView icon;
        final TextView name, pkg;
        final MaterialSwitch sw;

        VH(View v) {
            super(v);
            icon = v.findViewById(R.id.icon);
            name = v.findViewById(R.id.name);
            pkg = v.findViewById(R.id.pkg);
            sw = v.findViewById(R.id.sw);
        }
    }
}
