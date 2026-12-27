package com.example.a212423.data

/**
 * Project 2 Unified UI State Model
 * Shares state cleanly across all 8 Compose screens via TransitViewModel (StateFlow).
 */
data class TransitUiState(
    val passengerName: String = "Muhammad Darul Tarmidzi (A212423)",
    val origin: String = "Kolej Pendeta Za'ba",
    val destination: String = "FST Block A (Science & Tech)",
    val distanceInput: String = "2.5",
    val discountInput: String = "10",
    val roundUpFare: Boolean = false,
    val selectedTransportType: String = "Bas UKM - T01 Blue Line",
    val baseFare: Double = 2.00,
    val discountAmount: Double = 0.20,
    val totalFare: Double = 1.80,
    val co2SavedKg: Double = 1.20,
    val greenPoints: Int = 25,

    // Ticket Booking Fields
    val ticketId: String = "UKM-ROOM-8842",
    val bookingTimestamp: String = "Today",

    // Pillar 3: Live REST API (Open-Meteo Weather & Air Quality)
    val isApiLoading: Boolean = false,
    val apiStatusMessage: String = "Connecting to Open-Meteo Weather & Air Quality API...",
    val liveWeather: LiveCommuteWeather = LiveCommuteWeather(),

    // Pillar 4: Hardware Sensors (GPS Location + Accelerometer Motion)
    val gpsLatitude: Double = 2.9264,
    val gpsLongitude: Double = 101.7765,
    val isGpsActive: Boolean = false,
    val gpsStatusMessage: String = "Tap 'Detect Live GPS' to read device location & find the nearest UKM bus stop.",
    val nearestStops: List<CampusStopDistance> = UkmCampusStops.rankStopsByDistance(2.9264, 101.7765),
    val accelX: Float = 0f,
    val accelY: Float = 0f,
    val accelZ: Float = 9.81f,
    val motionMagnitude: Float = 0f,
    val motionState: String = "Idle (Sensor Paused)",
    val isAccelerometerActive: Boolean = false,

    // Pillar 2: Cloud Integration (Firebase Firestore Community Feed)
    val isFirebaseConfigured: Boolean = false,
    val isCloudSyncing: Boolean = false,
    val selectedCrowdStatus: String = "Moderate",
    val cloudSyncStatus: String = "Checking Firebase Firestore connection...",
    val communityPosts: List<CommunityTransitPost> = emptyList()
)
