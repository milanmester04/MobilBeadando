package com.example.zenmaster;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class DatabaseHelper extends SQLiteOpenHelper {

    private static final String DATABASE_NAME = "ZenLogs.db";
    private static final String TABLE_NAME = "focus_sessions";

    // VERZIÓ FRISSÍTVE 2-RE!
    public DatabaseHelper(Context context) {
        super(context, DATABASE_NAME, null, 2);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        // Hozzáadtunk egy STATUS oszlopot (1 = sikeres, 0 = bukott)
        db.execSQL("CREATE TABLE " + TABLE_NAME + " (ID INTEGER PRIMARY KEY AUTOINCREMENT, DATE TEXT, SECONDS INTEGER, STATUS INTEGER)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_NAME);
        onCreate(db);
    }

    // Mentés: most már kap egy isSuccess paramétert is
    public void insertSession(long seconds, boolean isSuccess) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues contentValues = new ContentValues();
        String date = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(new Date());

        contentValues.put("DATE", date);
        contentValues.put("SECONDS", seconds);
        contentValues.put("STATUS", isSuccess ? 1 : 0); // 1 ha true, 0 ha false
        db.insert(TABLE_NAME, null, contentValues);
    }

    // Lekérdezés feltétellel (csak sikeres VAGY csak bukott)
    public String getSessions(boolean isSuccess) {
        SQLiteDatabase db = this.getReadableDatabase();
        int statusFilter = isSuccess ? 1 : 0; // Keresési feltétel

        Cursor cursor = db.rawQuery("SELECT * FROM " + TABLE_NAME + " WHERE STATUS = " + statusFilter + " ORDER BY ID DESC", null);
        StringBuilder builder = new StringBuilder();

        while (cursor.moveToNext()) {
            builder.append(cursor.getString(1)).append(" - ").append(cursor.getInt(2)).append(" másodperc\n");
        }
        cursor.close();
        return builder.length() == 0 ? "Nincs ilyen mentett fókusz." : builder.toString();
    }

    public void clearAllData() {
        SQLiteDatabase db = this.getWritableDatabase();
        db.execSQL("DELETE FROM " + TABLE_NAME);
    }
}