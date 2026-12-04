package com.lira.tracker.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.lira.tracker.data.model.ListenerRecord
import kotlinx.coroutines.flow.Flow

@Dao
interface ListenerDao {

    @Query("SELECT * FROM listener_records WHERE artistId = :artistId ORDER BY timestamp ASC")
    fun getAllAscendingForArtist(artistId: String): Flow<List<ListenerRecord>>

    @Query("SELECT * FROM listener_records WHERE artistId = :artistId ORDER BY timestamp DESC")
    fun getAllDescendingForArtist(artistId: String): Flow<List<ListenerRecord>>

    @Query("SELECT * FROM listener_records ORDER BY timestamp ASC")
    suspend fun getAllRecordsSync(): List<ListenerRecord>

    @Query("SELECT * FROM listener_records WHERE artistId = :artistId ORDER BY timestamp DESC LIMIT 1")
    suspend fun getLatestForArtist(artistId: String): ListenerRecord?

    @Query("SELECT * FROM listener_records WHERE artistId = :artistId AND dateString != :dateString ORDER BY timestamp DESC LIMIT 1")
    suspend fun getLatestBeforeDateForArtist(artistId: String, dateString: String): ListenerRecord?

    @Query("SELECT * FROM listener_records WHERE artistId = :artistId AND dateString = :dateString ORDER BY timestamp DESC LIMIT 1")
    suspend fun getByDateForArtist(artistId: String, dateString: String): ListenerRecord?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(record: ListenerRecord): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(records: List<ListenerRecord>)

    @Update
    suspend fun update(record: ListenerRecord)

    @Delete
    suspend fun delete(record: ListenerRecord)

    @Query("DELETE FROM listener_records WHERE artistId = :artistId")
    suspend fun clearForArtist(artistId: String)

    @Query("DELETE FROM listener_records")
    suspend fun clearAll()
}
