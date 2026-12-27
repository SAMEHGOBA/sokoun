package com.sam.sokoun;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.time.DayOfWeek;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** One recurring block window: which weekdays, from what time to what time. */
public final class Schedule {
    public String id = UUID.randomUUID().toString();
    public String name = "";
    /** bit 0 = Monday ... bit 6 = Sunday (matches java.time.DayOfWeek.getValue()-1) */
    public int dayMask = 0x7F;
    public int startMin = 9 * 60;
    public int endMin = 12 * 60;
    public boolean enabled = true;

    public Schedule() {}

    public Schedule(String name, int dayMask, int startMin, int endMin) {
        this.name = name;
        this.dayMask = dayMask;
        this.startMin = startMin;
        this.endMin = endMin;
    }

    public boolean runsOn(DayOfWeek d) { return (dayMask & (1 << (d.getValue() - 1))) != 0; }

    public boolean runsOnIndex(int dowIndex) { return (dayMask & (1 << dowIndex)) != 0; }

    /** Length of one occurrence in minutes. Equal start/end means the whole day. */
    public int durationMinutes() {
        if (endMin == startMin) return 24 * 60;
        if (endMin > startMin) return endMin - startMin;
        return (24 * 60 - startMin) + endMin;
    }

    public JSONObject toJson() throws JSONException {
        JSONObject o = new JSONObject();
        o.put("id", id);
        o.put("name", name);
        o.put("dayMask", dayMask);
        o.put("start", startMin);
        o.put("end", endMin);
        o.put("enabled", enabled);
        return o;
    }

    public static Schedule fromJson(JSONObject o) {
        Schedule s = new Schedule();
        s.id = o.optString("id", UUID.randomUUID().toString());
        s.name = o.optString("name", "");
        s.dayMask = o.optInt("dayMask", 0x7F);
        s.startMin = o.optInt("start", 9 * 60);
        s.endMin = o.optInt("end", 12 * 60);
        s.enabled = o.optBoolean("enabled", true);
        return s;
    }

    public static List<Schedule> parse(String json) {
        List<Schedule> out = new ArrayList<>();
        if (json == null) return out;
        try {
            JSONArray arr = new JSONArray(json);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null) out.add(fromJson(o));
            }
        } catch (JSONException ignored) {
        }
        return out;
    }

    public static String toJson(List<Schedule> list) {
        JSONArray arr = new JSONArray();
        for (Schedule s : list) {
            try {
                arr.put(s.toJson());
            } catch (JSONException ignored) {
            }
        }
        return arr.toString();
    }
}
