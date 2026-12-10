package com.vasworks.slakpi.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

/**
 * IMPORTANT: never use fallbackToDestructiveMigration() on this database. It holds the outbox – field data that
 * has not reached the server yet. Every schema change needs a real Migration (schemas are exported to app/schemas).
 */
@Database(
    entities = [
        ClientEntity::class, SiteEntity::class, LocationEntity::class, CategoryEntity::class, CsfEntity::class,
        SlaEntity::class, SlaHistoryEntity::class, SpecEntity::class, KpiEntity::class,
        MeasurementEntity::class, IncidentEntity::class, CommentEntity::class, OutboxEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun catalog(): CatalogDao
    abstract fun field(): FieldDao
    abstract fun outbox(): OutboxDao
}
