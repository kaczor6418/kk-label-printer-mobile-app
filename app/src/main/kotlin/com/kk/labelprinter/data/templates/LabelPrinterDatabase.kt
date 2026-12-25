package com.kk.labelprinter.data.templates

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/** Room database persisting saved label templates for KK Label Printer. */
@Database(
    entities = [SavedTemplateEntity::class],
    version = 1,
    exportSchema = false
)
abstract class LabelPrinterDatabase : RoomDatabase() {

    /** Provides access to [SavedTemplateDao]. */
    abstract fun savedTemplateDao(): SavedTemplateDao

    companion object {
        private const val DATABASE_NAME = "kk_label_printer.db"

        @Volatile
        private var instance: LabelPrinterDatabase? = null

        /** Returns the singleton application [LabelPrinterDatabase]. */
        fun getInstance(context: Context): LabelPrinterDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    LabelPrinterDatabase::class.java,
                    DATABASE_NAME
                ).build().also { created ->
                    instance = created
                }
            }
        }
    }
}
