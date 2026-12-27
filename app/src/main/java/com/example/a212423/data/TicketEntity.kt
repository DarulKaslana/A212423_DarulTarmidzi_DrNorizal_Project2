package com.example.a212423.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Project 2 Pillar 1: Local Persistence (Room Database Entity)
 * Stores personal user transit passes permanently on device (offline accessible).
 */
@Entity(tableName = "project2_tickets")
data class TicketEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val ticketId: String,
    val passengerName: String,
    val origin: String,
    val destination: String,
    val distanceKm: Double,
    val discountPercent: Double,
    val transportType: String,
    val totalFare: Double,
    val co2SavedKg: Double,
    val bookingTimestamp: String,
    val syncedToCloud: Boolean = false
)
