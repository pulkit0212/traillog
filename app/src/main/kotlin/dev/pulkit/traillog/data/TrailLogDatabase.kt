package dev.pulkit.traillog.data

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(entities = [ReportEntity::class], version = 1, exportSchema = true)
abstract class TrailLogDatabase : RoomDatabase() {
    abstract fun reportDao(): ReportDao
}
