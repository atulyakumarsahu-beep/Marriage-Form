package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface MarriageRegistrationDao {

    @Query("SELECT * FROM marriage_registrations ORDER BY updatedAtMillis DESC, id DESC")
    fun getAllRegistrations(): Flow<List<MarriageRegistration>>

    @Query("SELECT * FROM marriage_registrations ORDER BY updatedAtMillis DESC, id DESC")
    suspend fun getAllRegistrationsSync(): List<MarriageRegistration>

    @Query("SELECT COUNT(*) FROM marriage_registrations")
    fun getTotalCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM marriage_registrations")
    suspend fun getTotalCountSync(): Int

    @Query(
        """
        SELECT * FROM marriage_registrations
        WHERE registrationNumber LIKE '%' || :query || '%'
           OR groomName LIKE '%' || :query || '%'
           OR brideDeclarationName LIKE '%' || :query || '%'
           OR groomFatherName LIKE '%' || :query || '%'
           OR brideFatherName LIKE '%' || :query || '%'
        ORDER BY updatedAtMillis DESC, id DESC
        """
    )
    fun searchRegistrations(query: String): Flow<List<MarriageRegistration>>

    @Query("SELECT * FROM marriage_registrations WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): MarriageRegistration?

    @Query("SELECT * FROM marriage_registrations WHERE id = :id LIMIT 1")
    fun observeById(id: Long): Flow<MarriageRegistration?>

    @Query("SELECT * FROM marriage_registrations WHERE registrationNumber = :regNo LIMIT 1")
    suspend fun getByRegistrationNumber(regNo: String): MarriageRegistration?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(registration: MarriageRegistration): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(registrations: List<MarriageRegistration>)

    @Update
    suspend fun update(registration: MarriageRegistration)

    @Query("DELETE FROM marriage_registrations WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM marriage_registrations")
    suspend fun deleteAll()
}
