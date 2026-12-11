package com.ussdninja

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "numbers", indices = [Index(value = ["value"], unique = true)])
data class NumberEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val value: String
)

@Dao
interface NumberDao {
    @Query("SELECT COUNT(*) FROM numbers") fun count(): Flow<Int>
    @Query("SELECT COUNT(*) FROM numbers") suspend fun countOnce(): Int
    @Query("SELECT COUNT(*) FROM numbers WHERE value LIKE '%' || :q || '%'") fun countMatching(q: String): Flow<Int>
    @Query("SELECT * FROM numbers WHERE value LIKE '%' || :q || '%' ORDER BY id DESC LIMIT 300") fun search(q: String): Flow<List<NumberEntity>>
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertAll(items: List<NumberEntity>): List<Long>
    @Query("DELETE FROM numbers WHERE id = :id") suspend fun delete(id: Long)
    @Query("DELETE FROM numbers WHERE value LIKE '%' || :q || '%'") suspend fun deleteMatching(q: String)
    @Query("DELETE FROM numbers") suspend fun clear()
    @Query("SELECT value FROM numbers ORDER BY id ASC") suspend fun allValues(): List<String>
}

@Database(entities = [NumberEntity::class], version = 1, exportSchema = false)
abstract class NinjaDb : RoomDatabase() {
    abstract fun numbers(): NumberDao

    companion object {
        @Volatile private var inst: NinjaDb? = null
        fun get(ctx: Context): NinjaDb = inst ?: synchronized(this) {
            inst ?: Room.databaseBuilder(ctx.applicationContext, NinjaDb::class.java, "ninja.db").build().also { inst = it }
        }
    }
}
