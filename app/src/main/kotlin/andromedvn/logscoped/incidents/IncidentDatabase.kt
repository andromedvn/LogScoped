package andromedvn.logscoped.incidents

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [IncidentGroupEntity::class, IncidentOccurrenceEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class IncidentDatabase : RoomDatabase() {
    abstract fun incidentDao(): IncidentDao
}
