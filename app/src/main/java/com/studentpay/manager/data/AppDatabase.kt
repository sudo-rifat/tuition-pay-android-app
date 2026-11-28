package com.studentpay.manager.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Version 1 = first native schema (mirrors the legacy IndexedDB `StudentPayDB` v1 stores).
 * Version 2 = payments record the amount charged at the time (`amount`), so editing a student's fee
 *             no longer rewrites past totals.
 * Version 3 = students can be deleted without losing income: `students.deleted_at` (null = active).
 * Version 4 = `students.billing_start` (first billed month), so outstanding dues start at the right month.
 *
 * Migration rule for every future change: bump [version], add a Migration to [MIGRATIONS], commit the
 * generated schema JSON from app/schemas, and add a MigrationTestHelper test. Never use a destructive fallback:
 * this database holds the user's financial records.
 */
@Database(
    entities = [StudentEntity::class, PaymentEntity::class],
    version = 4,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun studentDao(): StudentDao
    abstract fun paymentDao(): PaymentDao

    companion object {
        const val NAME = "student_pay.db"

        /**
         * v1 -> v2: add `payments.amount` and backfill every existing payment with its student's CURRENT fee
         * (the best information that exists: v1 never stored the historical amount). From now on the amount is
         * written when the payment is recorded and never changes.
         * The SQL is kept in [MIGRATION_1_2_SQL] so it can be tested against a real SQLite.
         */
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                MIGRATION_1_2_SQL.forEach { db.execSQL(it) }
            }
        }

        val MIGRATION_1_2_SQL: List<String> = listOf(
            "ALTER TABLE payments ADD COLUMN amount INTEGER NOT NULL DEFAULT 0",
            "UPDATE payments SET amount = COALESCE((SELECT monthly_fee FROM students WHERE students.id = payments.student_id), 0)",
        )

        /** v2 -> v3: add the nullable `students.deleted_at`. Every existing student stays active (NULL). */
        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                MIGRATION_2_3_SQL.forEach { db.execSQL(it) }
            }
        }

        val MIGRATION_2_3_SQL: List<String> = listOf(
            "ALTER TABLE students ADD COLUMN deleted_at INTEGER",
        )

        /**
         * v3 -> v4: add the nullable `students.billing_start` (Period.index = year*12+month) and backfill it: the month of the
         * student's earliest payment, else the current month. Nobody suddenly owes years of "due" months; fix a start
         * month in the student's edit form if someone was billed earlier than their first payment.
         */
        val MIGRATION_3_4: Migration = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                MIGRATION_3_4_SQL.forEach { db.execSQL(it) }
            }
        }

        val MIGRATION_3_4_SQL: List<String> = listOf(
            "ALTER TABLE students ADD COLUMN billing_start INTEGER",
            "UPDATE students SET billing_start = COALESCE(" +
                "(SELECT MIN(year * 12 + month_paid_for) FROM payments WHERE payments.student_id = students.id), " +
                "CAST(strftime('%Y', 'now') AS INTEGER) * 12 + CAST(strftime('%m', 'now') AS INTEGER) - 1)",
        )

        val MIGRATIONS: Array<Migration> = arrayOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)

        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, NAME)
                .addMigrations(*MIGRATIONS)
                .build()
    }
}
