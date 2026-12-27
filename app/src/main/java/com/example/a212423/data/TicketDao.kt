package com.example.a212423.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * Project 2 Pillar 1: Room DAO Interface
 * Defines SQL queries for inserting, observing, updating sync status, and deleting tickets.
 */
@Dao
interface TicketDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTicket(ticket: TicketEntity)

    @Query("SELECT * FROM project2_tickets ORDER BY id DESC")
    fun getAllTickets(): Flow<List<TicketEntity>>

    @Query("SELECT SUM(co2SavedKg) FROM project2_tickets")
    fun getTotalCo2Saved(): Flow<Double?>

    @Query("UPDATE project2_tickets SET syncedToCloud = 1 WHERE ticketId = :ticketId")
    suspend fun markTicketAsSynced(ticketId: String)

    @Delete
    suspend fun deleteTicket(ticket: TicketEntity)
}
