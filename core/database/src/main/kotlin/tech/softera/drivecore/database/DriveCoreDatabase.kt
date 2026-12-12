package tech.softera.drivecore.database

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "sessions")
data class SessionEntity(
    @PrimaryKey val id: String,
    val startedAt: Long,
    val endedAt: Long?,
    val scenarioId: String,
    val sourceMode: String,
    val distanceM: Double,
    val energyWh: Double,
    val maxSpeedKmh: Float,
    val maxDecelMps2: Float,
    val frameCount: Long,
    val droppedFrames: Long,
    val logPath: String?,
)

@Entity(tableName = "alerts")
data class AlertEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val alertKey: String,
    val type: String,
    val severity: String,
    val raisedAt: Long,
    val clearedAt: Long?,
    val value: Float,
    val sessionId: String?,
    @ColumnInfo(name = "note", defaultValue = "") val note: String = "",
)

@Dao
interface SessionDao {
    @Query("SELECT * FROM sessions ORDER BY startedAt DESC")
    fun observe(): Flow<List<SessionEntity>>

    @Query("SELECT * FROM sessions WHERE id = :id")
    suspend fun get(id: String): SessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: SessionEntity)

    @Query("DELETE FROM sessions WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM sessions WHERE endedAt IS NOT NULL AND endedAt < :before")
    suspend fun deleteEndedBefore(before: Long): Int
}

@Dao
interface AlertDao {
    @Query("SELECT * FROM alerts ORDER BY raisedAt DESC")
    fun observe(): Flow<List<AlertEntity>>

    @Insert
    suspend fun insert(entity: AlertEntity): Long

    @Query("UPDATE alerts SET clearedAt = :at WHERE alertKey = :key AND clearedAt IS NULL")
    suspend fun clear(key: String, at: Long)
}

@Database(entities = [SessionEntity::class, AlertEntity::class], version = 2, exportSchema = true)
abstract class DriveCoreDatabase : RoomDatabase() {
    abstract fun sessions(): SessionDao
    abstract fun alerts(): AlertDao
}

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE alerts ADD COLUMN note TEXT NOT NULL DEFAULT ''")
    }
}
