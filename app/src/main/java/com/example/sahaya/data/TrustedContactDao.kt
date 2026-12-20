package com.example.sahaya.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TrustedContactDao {

    @Query(
        "SELECT * FROM trusted_contacts " +
            "ORDER BY isEmergency DESC, isPrimaryWidgetTile DESC, displayName ASC"
    )
    fun getAll(): Flow<List<TrustedContact>>

    @Query(
        "SELECT * FROM trusted_contacts " +
            "WHERE isPrimaryWidgetTile = 1 " +
            "ORDER BY isEmergency DESC, displayName ASC " +
            "LIMIT 4"
    )
    fun getPrimaryWidgetContacts(): Flow<List<TrustedContact>>

    @Query(
        "SELECT * FROM trusted_contacts " +
            "WHERE isPrimaryWidgetTile = 1 " +
            "ORDER BY isEmergency DESC, displayName ASC " +
            "LIMIT 4"
    )
    suspend fun getPrimaryWidgetContactsOnce(): List<TrustedContact>

    @Query(
        "SELECT * FROM trusted_contacts " +
            "WHERE isEmergency = 1 " +
            "ORDER BY id ASC " +
            "LIMIT 1"
    )
    suspend fun getEmergencyContactOnce(): TrustedContact?

    @Query("SELECT * FROM trusted_contacts WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): TrustedContact?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(contact: TrustedContact): Long

    @Update
    suspend fun update(contact: TrustedContact)

    @Delete
    suspend fun delete(contact: TrustedContact)

    @Query("DELETE FROM trusted_contacts WHERE id = :id")
    suspend fun deleteById(id: Long)
}
