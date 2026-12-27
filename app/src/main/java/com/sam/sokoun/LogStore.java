package com.sam.sokoun;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.List;

/**
 * The block log. Bounded on purpose: at most MAX_ROWS records and nothing older
 * than KEEP_MS, so it can never grow without limit.
 */
public final class LogStore extends SQLiteOpenHelper {

    public static final int MAX_ROWS = 4000;
    public static final long KEEP_MS = 14L * 24 * 60 * 60 * 1000L;

    private static LogStore instance;

    public static synchronized LogStore get(Context c) {
        if (instance == null) instance = new LogStore(c.getApplicationContext());
        return instance;
    }

    /** Test hook: forget the cached instance. */
    public static synchronized void reset() { instance = null; }

    public LogStore(Context c) {
        super(c, "blocklog.db", null, 1);
    }

    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE attempts("
                + "_id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "ts INTEGER NOT NULL,"
                + "last_ts INTEGER NOT NULL,"
                + "pkg TEXT,"
                + "host TEXT,"
                + "ip TEXT,"
                + "port INTEGER NOT NULL,"
                + "proto INTEGER NOT NULL,"
                + "rule TEXT,"
                + "cnt INTEGER NOT NULL)");
        db.execSQL("CREATE INDEX idx_attempts_ts ON attempts(ts)");
        db.execSQL("CREATE INDEX idx_attempts_pkg ON attempts(pkg)");
    }

    @Override public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        db.execSQL("DROP TABLE IF EXISTS attempts");
        onCreate(db);
    }

    public void record(List<Attempt> list) {
        if (list == null || list.isEmpty()) return;
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            for (Attempt a : list) {
                ContentValues v = new ContentValues();
                v.put("ts", a.ts);
                v.put("last_ts", a.lastTs);
                v.put("pkg", a.pkg);
                v.put("host", a.host);
                v.put("ip", a.ip);
                v.put("port", a.port);
                v.put("proto", a.proto);
                v.put("rule", a.rule);
                v.put("cnt", a.count);
                db.insert("attempts", null, v);
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
        prune();
    }

    /** Drops old records and trims to MAX_ROWS. Returns rows removed by age. */
    public int prune() {
        SQLiteDatabase db = getWritableDatabase();
        long cutoff = System.currentTimeMillis() - KEEP_MS;
        int byAge = db.delete("attempts", "ts < ?", new String[]{String.valueOf(cutoff)});
        int total = countAll(db);
        if (total > MAX_ROWS) {
            db.execSQL("DELETE FROM attempts WHERE _id IN (SELECT _id FROM attempts ORDER BY ts ASC LIMIT "
                    + (total - MAX_ROWS) + ")");
        }
        return byAge;
    }

    private int countAll(SQLiteDatabase db) {
        Cursor c = db.rawQuery("SELECT COUNT(*) FROM attempts", null);
        try {
            return c.moveToFirst() ? c.getInt(0) : 0;
        } finally {
            c.close();
        }
    }

    public int rowCount() {
        return countAll(getReadableDatabase());
    }

    /** Sum of blocked attempts since a timestamp. */
    public int countSince(long since) {
        Cursor c = getReadableDatabase().rawQuery("SELECT SUM(cnt) FROM attempts WHERE ts >= ?",
                new String[]{String.valueOf(since)});
        try {
            return c.moveToFirst() && !c.isNull(0) ? c.getInt(0) : 0;
        } finally {
            c.close();
        }
    }

    public int appsSince(long since) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT COUNT(DISTINCT pkg) FROM attempts WHERE ts >= ? AND pkg IS NOT NULL",
                new String[]{String.valueOf(since)});
        try {
            return c.moveToFirst() && !c.isNull(0) ? c.getInt(0) : 0;
        } finally {
            c.close();
        }
    }

    /** Most blocked apps since a timestamp, biggest first. */
    public List<Attempt> topApps(long since, int limit) {
        List<Attempt> out = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT pkg, SUM(cnt) AS total FROM attempts WHERE ts >= ? GROUP BY pkg ORDER BY total DESC LIMIT " + limit,
                new String[]{String.valueOf(since)});
        try {
            while (c.moveToNext()) {
                Attempt a = new Attempt();
                a.pkg = c.isNull(0) ? null : c.getString(0);
                a.count = c.getInt(1);
                out.add(a);
            }
        } finally {
            c.close();
        }
        return out;
    }

    /** Records newest first. */
    public List<Attempt> recent(long since, String pkgFilter, int limit) {
        List<Attempt> out = new ArrayList<>();
        String where = "ts >= ?";
        List<String> args = new ArrayList<>();
        args.add(String.valueOf(since));
        if (pkgFilter != null) {
            where += " AND pkg = ?";
            args.add(pkgFilter);
        }
        Cursor c = getReadableDatabase().query("attempts",
                new String[]{"ts", "last_ts", "pkg", "host", "ip", "port", "proto", "rule", "cnt"},
                where, args.toArray(new String[0]), null, null, "ts DESC", String.valueOf(limit));
        try {
            while (c.moveToNext()) {
                Attempt a = new Attempt();
                a.ts = c.getLong(0);
                a.lastTs = c.getLong(1);
                a.pkg = c.isNull(2) ? null : c.getString(2);
                a.host = c.isNull(3) ? null : c.getString(3);
                a.ip = c.isNull(4) ? null : c.getString(4);
                a.port = c.getInt(5);
                a.proto = c.getInt(6);
                a.rule = c.isNull(7) ? "" : c.getString(7);
                a.count = c.getInt(8);
                out.add(a);
            }
        } finally {
            c.close();
        }
        return out;
    }

    public void clear() {
        getWritableDatabase().delete("attempts", null, null);
    }
}
