package com.ab25cq.plotter;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.io.IOException;
import java.io.Writer;
import java.time.Instant;

final class ReadingStore extends SQLiteOpenHelper {
    ReadingStore(Context context) {
        super(context, "readings.db", null, 1);
    }

    @Override
    public void onCreate(SQLiteDatabase database) {
        database.execSQL("CREATE TABLE readings (id INTEGER PRIMARY KEY, time INTEGER NOT NULL, value TEXT NOT NULL)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase database, int oldVersion, int newVersion) {
        throw new IllegalStateException("Unexpected database version: " + oldVersion);
    }

    Snapshot snapshot() {
        try (Cursor cursor = getReadableDatabase().rawQuery(
                "SELECT (SELECT COUNT(*) FROM readings), (SELECT value FROM readings ORDER BY id DESC LIMIT 1)",
                null)) {
            cursor.moveToFirst();
            return new Snapshot(cursor.getLong(0), cursor.getString(1));
        }
    }

    void add(long timestamp, String value) {
        ContentValues entry = new ContentValues();
        entry.put("time", timestamp);
        entry.put("value", value);
        getWritableDatabase().insertOrThrow("readings", null, entry);
    }

    void clear() {
        getWritableDatabase().delete("readings", null, null);
    }

    void writeCsv(Writer writer) throws IOException {
        writer.write("timestamp,value\r\n");
        try (Cursor cursor = getReadableDatabase().rawQuery("SELECT time, value FROM readings ORDER BY id", null)) {
            while (cursor.moveToNext()) {
                writer.write(Instant.ofEpochMilli(cursor.getLong(0)).toString());
                writer.write(',');
                writer.write(csvField(cursor.getString(1)));
                writer.write("\r\n");
            }
        }
    }

    static String csvField(String value) {
        if (value.indexOf(',') >= 0 || value.indexOf('"') >= 0
                || value.indexOf('\n') >= 0 || value.indexOf('\r') >= 0) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }

    record Snapshot(long count, String latest) {}
}
