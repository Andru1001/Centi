package io.github.andru1001.centi.data

import android.database.Cursor
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

class SupportDb(private val db: SupportSQLiteDatabase) : MigrationDb {
    override fun execSQL(sql: String, args: Array<Any?>) {
        if (args.isEmpty()) db.execSQL(sql) else db.execSQL(sql, args)
    }

    override fun query(sql: String, args: Array<Any?>): List<List<Any?>> {
        db.query(sql, args).use { c ->
            val rows = mutableListOf<List<Any?>>()
            while (c.moveToNext()) {
                rows += List(c.columnCount) { i ->
                    when (c.getType(i)) {
                        Cursor.FIELD_TYPE_NULL -> null
                        Cursor.FIELD_TYPE_INTEGER -> c.getLong(i)
                        Cursor.FIELD_TYPE_FLOAT -> c.getDouble(i)
                        else -> c.getString(i)
                    }
                }
            }
            return rows
        }
    }
}

val MIGRATION_1_2: Migration = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        Migration1To2.run(SupportDb(db), System.currentTimeMillis())
    }
}

val MIGRATION_2_3: Migration = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        Migration2To3.run(SupportDb(db))
    }
}

val MIGRATION_3_4: Migration = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        Migration3To4.run(SupportDb(db))
    }
}

object SeedCallback : RoomDatabase.Callback() {
    override fun onCreate(db: SupportSQLiteDatabase) {
        db.execSQL(Migration1To2.SEED_CYCLE_SQL)
    }
}
