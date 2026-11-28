package com.example.elderlysupport.data

import android.content.Context
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import java.time.LocalDate
import java.time.YearMonth
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        Farmaco::class,
        Promemoria::class,
        ContattoEmergenza::class
    ],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun farmacoDao(): FarmacoDao
    abstract fun promemoriaDao(): PromemoriaDao
    abstract fun contattoDao(): ContattoDao

    companion object {
        private fun addExamples(db: SupportSQLiteDatabase) {
            val today = LocalDate.now()
            val examples = listOf(
                "Paracetamolo" to today.minusDays(12).toString(),
                "Ibuprofene" to YearMonth.from(today).plusMonths(1).toString(),
                "Cetirizina" to YearMonth.from(today).plusYears(1).toString()
            )
            for ((name, expiry) in examples) {
                db.execSQL("INSERT INTO farmaco (nome, scadenza, esempio) VALUES (?, ?, 1)", arrayOf(name, expiry))
            }
        }

        private val migration1To2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE farmaco ADD COLUMN esempio INTEGER NOT NULL DEFAULT 0")
                addExamples(db)
            }
        }

        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "elderly.db"
                ).addMigrations(migration1To2)
                    .addCallback(object : Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) = addExamples(db)
                    })
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}