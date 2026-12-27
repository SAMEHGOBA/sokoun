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

import java.util.ArrayList;
import java.util.List;

/** One blocked destination per row: what, when, and by which rule. */
public class LogAdapter extends RecyclerView.Adapter<LogAdapter.VH> {

    private final Context ctx;
    private final List<Attempt> items = new ArrayList<>();

    public LogAdapter(Context ctx) { this.ctx = ctx; }

    public void setData(List<Attempt> list) {
        items.clear();
        if (list != null) items.addAll(list);
        notifyDataSetChanged();
    }

    @NonNull @Override public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(ctx).inflate(R.layout.item_log, parent, false);
        return new VH(v);
    }

    @Override public void onBindViewHolder(@NonNull VH h, int position) {
        Attempt a = items.get(position);
        String name = a.pkg == null ? "تطبيق غير معروف" : AppCatalog.label(ctx, a.pkg);
        h.title.setText(name);
        Drawable icon = a.pkg == null ? null : AppCatalog.icon(ctx, a.pkg);
        if (icon != null) h.icon.setImageDrawable(icon);
        else h.icon.setImageResource(R.drawable.ic_shield_outline);

        String target = a.host != null && !a.host.isEmpty()
                ? a.host
                : a.ip + (a.port > 0 ? ":" + a.port : "");
        String detail = target;
        if (a.rule != null && !a.rule.isEmpty()) detail += " · " + a.rule;
        h.detail.setText(detail);
        h.time.setText(Fmt.clock(a.ts));
        h.count.setText(a.count > 1 ? "×" + Fmt.num(a.count) : "");
    }

    @Override public int getItemCount() { return items.size(); }

    static class VH extends RecyclerView.ViewHolder {
        final ImageView icon;
        final TextView title, detail, time, count;

        VH(View v) {
            super(v);
            icon = v.findViewById(R.id.icon);
            title = v.findViewById(R.id.title);
            detail = v.findViewById(R.id.detail);
            time = v.findViewById(R.id.time);
            count = v.findViewById(R.id.count);
        }
    }
}
