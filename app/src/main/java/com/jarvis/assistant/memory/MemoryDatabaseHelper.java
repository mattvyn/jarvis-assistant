package com.jarvis.assistant.memory;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import androidx.annotation.NonNull;

public final class MemoryDatabaseHelper extends SQLiteOpenHelper {
    public static final String DATABASE_NAME = "jarvis_memory.db";
    private static final int DATABASE_VERSION = 1;

    public MemoryDatabaseHelper(@NonNull Context context) {
        super(context.getApplicationContext(), DATABASE_NAME, null, DATABASE_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase database) {
        createSchemaV1(database);
    }

    @Override
    public void onUpgrade(SQLiteDatabase database, int oldVersion, int newVersion) {
        for (int version = oldVersion + 1; version <= newVersion; version++) {
            switch (version) {
                case 1:
                    createSchemaV1(database);
                    break;
                default:
                    throw new IllegalStateException(
                            "Missing database migration to version " + version
                    );
            }
        }
    }

    private static void createSchemaV1(SQLiteDatabase database) {
        database.execSQL(
                "CREATE TABLE memories ("
                        + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                        + "category TEXT NOT NULL,"
                        + "memory_key TEXT NOT NULL,"
                        + "memory_value TEXT NOT NULL,"
                        + "importance INTEGER NOT NULL DEFAULT 3 "
                        + "CHECK (importance BETWEEN 1 AND 5),"
                        + "created_at INTEGER NOT NULL,"
                        + "updated_at INTEGER NOT NULL,"
                        + "source TEXT NOT NULL,"
                        + "consent_status TEXT NOT NULL "
                        + "CHECK (consent_status IN ('approved')),"
                        + "consent_at INTEGER NOT NULL)"
        );
        database.execSQL(
                "CREATE INDEX idx_memories_approved_category "
                        + "ON memories(consent_status, category, importance, updated_at)"
        );
        database.execSQL(
                "CREATE INDEX idx_memories_key ON memories(memory_key)"
        );

        database.execSQL(
                "CREATE TABLE conversations ("
                        + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                        + "session_id TEXT NOT NULL,"
                        + "role TEXT NOT NULL,"
                        + "message TEXT NOT NULL,"
                        + "timestamp INTEGER NOT NULL)"
        );
        database.execSQL(
                "CREATE INDEX idx_conversations_session_time "
                        + "ON conversations(session_id, timestamp)"
        );

        database.execSQL(
                "CREATE TABLE tasks ("
                        + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                        + "title TEXT NOT NULL,"
                        + "description TEXT,"
                        + "due_date TEXT,"
                        + "status TEXT NOT NULL DEFAULT 'open',"
                        + "created_at INTEGER NOT NULL)"
        );
        database.execSQL("CREATE INDEX idx_tasks_status ON tasks(status)");
    }
}
