package com.sam.sokoun;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.materialswitch.MaterialSwitch;

import java.util.ArrayList;
import java.util.List;

/** One card per recurring window. */
public class ScheduleAdapter extends RecyclerView.Adapter<ScheduleAdapter.VH> {

    public interface Listener {
        void onToggle(Schedule s, boolean enabled);
        void onOpen(Schedule s);
        void onLong(Schedule s);
    }

    private final List<Schedule> items = new ArrayList<>();
    private final Listener listener;

    public ScheduleAdapter(Listener listener) { this.listener = listener; }

    public void setData(List<Schedule> list) {
        items.clear();
        if (list != null) items.addAll(list);
        notifyDataSetChanged();
    }

    @NonNull @Override public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_schedule, parent, false);
        return new VH(v);
    }

    @Override public void onBindViewHolder(@NonNull VH h, int position) {
        final Schedule s = items.get(position);
        h.name.setText(s.name == null || s.name.isEmpty() ? "جدول" : s.name);
        h.when.setText(Fmt.time(s.startMin) + " — " + Fmt.time(s.endMin)
                + (s.endMin < s.startMin ? " (لبكرة)" : ""));
        h.days.setText(Fmt.daysSummary(s.dayMask));
        h.sw.setOnCheckedChangeListener(null);
        h.sw.setChecked(s.enabled);
        h.sw.setOnCheckedChangeListener((b, checked) -> listener.onToggle(s, checked));
        h.itemView.setOnClickListener(v -> listener.onOpen(s));
        h.itemView.setOnLongClickListener(v -> {
            listener.onLong(s);
            return true;
        });
    }

    @Override public int getItemCount() { return items.size(); }

    static class VH extends RecyclerView.ViewHolder {
        final TextView name, when, days;
        final MaterialSwitch sw;

        VH(View v) {
            super(v);
            name = v.findViewById(R.id.name);
            when = v.findViewById(R.id.when);
            days = v.findViewById(R.id.days);
            sw = v.findViewById(R.id.sw);
        }
    }
}
