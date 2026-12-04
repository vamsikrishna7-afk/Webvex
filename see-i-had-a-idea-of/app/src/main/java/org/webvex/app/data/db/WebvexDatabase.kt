package org.webvex.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [SecurityEventEntity::class, AuditLogEntity::class],
    version = 1,
    exportSchema = false
)
abstract class WebvexDatabase : RoomDatabase() {
    abstract fun securityEventDao(): SecurityEventDao
    abstract fun auditLogDao(): AuditLogDao

    companion object {
        private const val DATABASE_NAME = "webvex_events.db"

        fun build(context: Context): WebvexDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                WebvexDatabase::class.java,
                DATABASE_NAME
            ).build()
    }
}
