package app.nabd.data

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(indices = [Index("dayKey"), Index("pkg")])
data class AppSessionE(@PrimaryKey(autoGenerate = true) val id: Long = 0, val pkg: String,
    val startMs: Long, val endMs: Long, val dayKey: Int, val isStart: Boolean = true)

@Entity(indices = [Index("dayKey")])
data class ScreenSessionE(@PrimaryKey val startMs: Long, val endMs: Long, val dayKey: Int)

@Entity data class ExcludedApp(@PrimaryKey val pkg: String)

/** نقطة الاستئناف وحالة الجلسات المفتوحة (apps بصيغة pkg=ts;pkg=ts). */
@Entity data class Checkpoint(@PrimaryKey val id: Int = 0, val lastTs: Long, val openApps: String, val screenOnAt: Long?)

@Entity data class ScheduleE(@PrimaryKey(autoGenerate = true) val id: Long = 0, val name: String, val kind: String,
    val daysMask: Int, val startMin: Int, val endMin: Int, val limitMin: Int?, val enabled: Boolean)

@Entity data class NudgeSent(@PrimaryKey val key: String, val dayKey: Int)

data class AppRow(val pkg: String, val fgMs: Long, val sessions: Int, val lastMs: Long)

@Dao interface NabdDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertApps(l: List<AppSessionE>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertScreens(l: List<ScreenSessionE>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun saveCheckpoint(c: Checkpoint)
    @Query("SELECT * FROM Checkpoint WHERE id=0") suspend fun checkpoint(): Checkpoint?

    @Query("""SELECT pkg, SUM(endMs-startMs) AS fgMs, SUM(isStart) AS sessions, MAX(endMs) AS lastMs FROM AppSessionE
              WHERE dayKey=:day AND pkg NOT IN (SELECT pkg FROM ExcludedApp) GROUP BY pkg ORDER BY fgMs DESC""")
    fun appsForDay(day: Int): Flow<List<AppRow>>

    @Query("SELECT COALESCE(SUM(endMs-startMs),0) FROM ScreenSessionE WHERE dayKey=:day")
    fun screenMsForDay(day: Int): Flow<Long>

    @Query("SELECT * FROM ScreenSessionE WHERE dayKey=:day ORDER BY startMs")
    fun screensForDay(day: Int): Flow<List<ScreenSessionE>>

    @Query("SELECT dayKey, SUM(endMs-startMs) AS ms FROM ScreenSessionE WHERE dayKey BETWEEN :a AND :b GROUP BY dayKey")
    fun screenTotals(a: Int, b: Int): Flow<List<DayTotal>>

    @Query("SELECT dayKey, SUM(endMs-startMs) AS ms FROM AppSessionE WHERE pkg=:pkg AND dayKey BETWEEN :a AND :b GROUP BY dayKey")
    fun appTotals(pkg: String, a: Int, b: Int): Flow<List<DayTotal>>

    @Query("SELECT `key` FROM NudgeSent WHERE dayKey=:day") suspend fun sentKeys(day: Int): List<String>
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun markSent(n: NudgeSent)
    @Query("DELETE FROM NudgeSent WHERE dayKey < :day") suspend fun pruneSent(day: Int)

    @Query("SELECT dayKey, pkg, SUM(endMs-startMs) AS fgMs, SUM(isStart) AS sessions FROM AppSessionE GROUP BY dayKey, pkg ORDER BY dayKey, pkg")
    suspend fun exportApps(): List<ExportAppRow>
    @Query("SELECT dayKey, SUM(endMs-startMs) AS ms FROM ScreenSessionE GROUP BY dayKey ORDER BY dayKey")
    suspend fun exportScreens(): List<DayTotal>
    @Query("DELETE FROM NudgeSent") suspend fun wipeSent()
    @Query("UPDATE ScheduleE SET name=:new WHERE name=:old") suspend fun renameSchedule(old: String, new: String)

    @Query("SELECT * FROM ScheduleE ORDER BY id") fun schedules(): Flow<List<ScheduleE>>
    @Query("SELECT COUNT(*) FROM ScheduleE") suspend fun scheduleCount(): Int
    @Insert suspend fun addSchedules(l: List<ScheduleE>)
    @Upsert suspend fun upsertSchedule(e: ScheduleE)
    @Query("DELETE FROM ScheduleE WHERE id=:id") suspend fun deleteSchedule(id: Long)
    @Query("UPDATE ScheduleE SET enabled=:on WHERE id=:id") suspend fun setScheduleEnabled(id: Long, on: Boolean)
    @Query("DELETE FROM ScheduleE") suspend fun wipeSchedules()

    @Query("SELECT DISTINCT pkg FROM AppSessionE") fun knownPkgs(): Flow<List<String>>
    @Query("SELECT pkg FROM ExcludedApp") fun excludedPkgs(): Flow<List<String>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun exclude(e: ExcludedApp)
    @Query("DELETE FROM ExcludedApp WHERE pkg=:pkg") suspend fun include(pkg: String)
    @Query("DELETE FROM AppSessionE WHERE dayKey < :day") suspend fun pruneApps(day: Int)
    @Query("DELETE FROM ScreenSessionE WHERE dayKey < :day") suspend fun pruneScreens(day: Int)
    @Query("DELETE FROM AppSessionE") suspend fun wipeApps()
    @Query("SELECT MAX(endMs) FROM AppSessionE WHERE pkg=:pkg") suspend fun lastEnd(pkg: String): Long?
    @Query("DELETE FROM ScreenSessionE") suspend fun wipeScreens()
    @Query("DELETE FROM Checkpoint") suspend fun wipeCheckpoint()
}

@Database(entities = [AppSessionE::class, ScreenSessionE::class, ExcludedApp::class, Checkpoint::class, ScheduleE::class, NudgeSent::class], version = 2, exportSchema = false)
abstract class NabdDb : RoomDatabase() {
    abstract fun dao(): NabdDao
    companion object {
        /** 1→2: عمود isStart لعدّ "مرات الفتح" بدل تنقلات الشاشات. القيمة 1 للصفوف القديمة (تُعاد بناؤها عند أول تشغيل). */
        val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE AppSessionE ADD COLUMN isStart INTEGER NOT NULL DEFAULT 1")
            }
        }
        fun create(c: Context) = Room.databaseBuilder(c, NabdDb::class.java, "nabd.db").addMigrations(MIGRATION_1_2).build()
    }
}

data class DayTotal(val dayKey: Int, val ms: Long)

data class ExportAppRow(val dayKey: Int, val pkg: String, val fgMs: Long, val sessions: Int)
