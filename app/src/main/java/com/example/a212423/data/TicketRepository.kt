package com.example.a212423.data

import kotlinx.coroutines.flow.Flow

/**
 * Project 2 Pillar 1: Repository Pattern wrapping Room TicketDao
 */
interface TicketRepository {
    fun getAllTicketsStream(): Flow<List<TicketEntity>>
    fun getTotalCo2SavedStream(): Flow<Double?>
    suspend fun insertTicket(ticket: TicketEntity)
    suspend fun markTicketAsSynced(ticketId: String)
    suspend fun deleteTicket(ticket: TicketEntity)
}

class OfflineTicketRepository(private val ticketDao: TicketDao) : TicketRepository {
    override fun getAllTicketsStream(): Flow<List<TicketEntity>> = ticketDao.getAllTickets()
    override fun getTotalCo2SavedStream(): Flow<Double?> = ticketDao.getTotalCo2Saved()
    override suspend fun insertTicket(ticket: TicketEntity) = ticketDao.insertTicket(ticket)
    override suspend fun markTicketAsSynced(ticketId: String) = ticketDao.markTicketAsSynced(ticketId)
    override suspend fun deleteTicket(ticket: TicketEntity) = ticketDao.deleteTicket(ticket)
}
