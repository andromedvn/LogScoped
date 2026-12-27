package andromedvn.logscoped.incidents

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

object IncidentMigrations {
    val MIGRATION_1_2_SQL = listOf(
        "ALTER TABLE incident_groups ADD COLUMN appLabel TEXT NOT NULL DEFAULT ''",
        "ALTER TABLE incident_groups ADD COLUMN appVersion TEXT NOT NULL DEFAULT ''",
        "ALTER TABLE incident_groups ADD COLUMN firstSeenVersion TEXT NOT NULL DEFAULT ''",
    )
}

@Database(
    entities = [IncidentGroupEntity::class, IncidentOccurrenceEntity::class],
    version = 2,
    exportSchema = false,
)
abstract class IncidentDatabase : RoomDatabase() {
    abstract fun incidentDao(): IncidentDao

    companion object {
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                IncidentMigrations.MIGRATION_1_2_SQL.forEach { db.execSQL(it) }
            }
        }
    }
}
