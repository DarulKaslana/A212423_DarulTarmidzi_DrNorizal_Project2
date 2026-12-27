package com.example.a212423.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.a212423.data.CommunityTransitPost
import com.example.a212423.data.FirebaseService
import com.example.a212423.data.LiveCommuteWeather
import com.example.a212423.data.TicketEntity
import com.example.a212423.data.TicketRepository
import com.example.a212423.data.TransitApiClient
import com.example.a212423.data.TransitUiState
import com.example.a212423.data.UkmCampusStops
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.sqrt

/**
 * Project 2 ViewModel
 * Unifies all 4 pillars:
 * 1. Room Database (TicketRepository)
 * 2. Firebase Firestore (FirebaseService)
 * 3. REST Web API (Open-Meteo Weather & Air Quality via Retrofit)
 * 4. Hardware Sensors (GPS FusedLocationProviderClient + Accelerometer SensorManager)
 */
class TransitViewModel(
    private val ticketRepository: TicketRepository,
    private val firebaseService: FirebaseService
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        TransitUiState(isFirebaseConfigured = firebaseService.isConfigured)
    )
    val uiState: StateFlow<TransitUiState> = _uiState.asStateFlow()

    private var firestoreListener: ListenerRegistration? = null

    // Pillar 1: Room Database Streams
    val roomTicketsStream: StateFlow<List<TicketEntity>> =
        ticketRepository.getAllTicketsStream()
            .catch { emit(emptyList()) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = emptyList()
            )

    val totalCo2SavedStream: StateFlow<Double> =
        ticketRepository.getTotalCo2SavedStream()
            .map { it ?: 0.0 }
            .catch { emit(0.0) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = 0.0
            )

    init {
        fetchLiveApiTransitData()
        startCloudFeedListener()
    }

    fun updatePassengerName(name: String) {
        _uiState.update { it.copy(passengerName = name) }
    }

    fun updateOrigin(origin: String) {
        _uiState.update { it.copy(origin = origin) }
    }

    fun updateDestination(destination: String) {
        _uiState.update { it.copy(destination = destination) }
    }

    fun updateDistance(distanceStr: String) {
        _uiState.update { currentState ->
            recalculateFareAndCo2(currentState.copy(distanceInput = distanceStr))
        }
    }

    fun updateDiscount(discountStr: String) {
        _uiState.update { currentState ->
            recalculateFareAndCo2(currentState.copy(discountInput = discountStr))
        }
    }

    fun updateRoundUp(roundUp: Boolean) {
        _uiState.update { currentState ->
            recalculateFareAndCo2(currentState.copy(roundUpFare = roundUp))
        }
    }

    fun updateTransportType(type: String) {
        _uiState.update { it.copy(selectedTransportType = type) }
    }

    fun updateCrowdStatus(status: String) {
        _uiState.update { it.copy(selectedCrowdStatus = status) }
    }

    private fun recalculateFareAndCo2(state: TransitUiState): TransitUiState {
        val distance = state.distanceInput.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
        val discountPercent = (state.discountInput.toDoubleOrNull() ?: 0.0).coerceIn(0.0, 100.0)
        val baseFare = distance * 0.80
        val discountAmount = baseFare * (discountPercent / 100.0)
        val rawFare = (baseFare - discountAmount).coerceAtLeast(0.0)
        val totalFare = if (state.roundUpFare) ceil(rawFare) else rawFare
        // Average private car emits ~0.21 kg CO2/km; campus transit saves ~0.16 kg/km + eco bonus
        val co2Saved = distance * 0.48
        val points = (distance * 10).toInt()

        return state.copy(
            baseFare = baseFare,
            discountAmount = discountAmount,
            totalFare = totalFare,
            co2SavedKg = co2Saved,
            greenPoints = points
        )
    }

    // -------------------------------------------------------------------------
    // Pillar 1: Room Database Persistence
    // -------------------------------------------------------------------------

    fun saveTicketToRoom() {
        val randomId = (1000..9999).random()
        val newTicketId = "UKM-ROOM-$randomId"
        val timestamp = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date())

        _uiState.update { currentState ->
            currentState.copy(
                ticketId = newTicketId,
                bookingTimestamp = timestamp
            )
        }

        val currentState = _uiState.value
        val distance = currentState.distanceInput.toDoubleOrNull() ?: 0.0
        val discount = currentState.discountInput.toDoubleOrNull() ?: 0.0
        val entity = TicketEntity(
            ticketId = currentState.ticketId,
            passengerName = currentState.passengerName.ifBlank { "UKM Student" },
            origin = currentState.origin.ifBlank { "Kolej Pendeta Za'ba" },
            destination = currentState.destination.ifBlank { "FST Block A" },
            distanceKm = distance,
            discountPercent = discount,
            transportType = currentState.selectedTransportType,
            totalFare = currentState.totalFare,
            co2SavedKg = currentState.co2SavedKg,
            bookingTimestamp = currentState.bookingTimestamp,
            syncedToCloud = false
        )

        viewModelScope.launch(Dispatchers.IO) {
            ticketRepository.insertTicket(entity)
        }
    }

    fun deleteTicketFromRoom(ticket: TicketEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            ticketRepository.deleteTicket(ticket)
        }
    }

    // -------------------------------------------------------------------------
    // Pillar 3: Data from the Internet (Open-Meteo Weather & Air Quality API)
    // -------------------------------------------------------------------------

    fun fetchLiveApiTransitData(
        lat: Double = _uiState.value.gpsLatitude,
        lon: Double = _uiState.value.gpsLongitude
    ) {
        _uiState.update {
            it.copy(
                isApiLoading = true,
                apiStatusMessage = "Fetching live Open-Meteo Weather & Air Quality for (${"%.4f".format(lat)}, ${"%.4f".format(lon)})..."
            )
        }

        viewModelScope.launch(Dispatchers.IO) {
            try {
                val weatherDeferred = async {
                    TransitApiClient.weatherService.getCampusWeather(lat, lon)
                }
                val airQualityDeferred = async {
                    runCatching {
                        TransitApiClient.airQualityService.getCampusAirQuality(lat, lon)
                    }.getOrNull()
                }

                val weatherResp = weatherDeferred.await()
                val airResp = airQualityDeferred.await()

                val currentW = weatherResp.current
                val currentAir = airResp?.current
                val rainProb = weatherResp.hourly?.precipitationProbability?.firstOrNull() ?: 0
                val weatherCode = currentW?.weatherCode ?: 0
                val usAqi = currentAir?.usAqi ?: 0

                val liveWeather = LiveCommuteWeather(
                    temperatureC = currentW?.temperatureC ?: 0.0,
                    humidityPercent = currentW?.humidityPercent ?: 0,
                    windSpeedKmh = currentW?.windSpeedKmh ?: 0.0,
                    precipitationMm = currentW?.precipitation ?: 0.0,
                    rainProbabilityPercent = rainProb,
                    weatherCondition = TransitApiClient.weatherCodeToDescription(weatherCode),
                    usAqi = usAqi,
                    aqiCategory = TransitApiClient.aqiToCategory(usAqi),
                    pm25 = currentAir?.pm25 ?: 0.0,
                    pm10 = currentAir?.pm10 ?: 0.0,
                    commuteAdvice = TransitApiClient.buildCommuteAdvice(weatherCode, rainProb, usAqi),
                    updatedTime = currentW?.time?.replace("T", " ") ?: "Live",
                    isLive = true
                )

                withContext(Dispatchers.Main) {
                    _uiState.update {
                        it.copy(
                            isApiLoading = false,
                            liveWeather = liveWeather,
                            apiStatusMessage = "Live Open-Meteo API Connected (200 OK)"
                        )
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    _uiState.update {
                        it.copy(
                            isApiLoading = false,
                            apiStatusMessage = "Offline / Network Error: ${e.localizedMessage ?: "Unable to reach Open-Meteo API"}"
                        )
                    }
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // Pillar 4: Hardware Sensors (GPS Location & Accelerometer)
    // -------------------------------------------------------------------------

    fun updateGpsCoordinates(lat: Double, lng: Double, sourceLabel: String = "Hardware GPS") {
        val rankedStops = UkmCampusStops.rankStopsByDistance(lat, lng)
        val nearest = rankedStops.firstOrNull()
        val nearestSummary = if (nearest != null) {
            "Nearest stop: ${nearest.stop.name} (${"%.2f".format(nearest.distanceKm)} km away)"
        } else {
            "Coordinates locked"
        }

        _uiState.update {
            it.copy(
                gpsLatitude = lat,
                gpsLongitude = lng,
                isGpsActive = true,
                nearestStops = rankedStops,
                gpsStatusMessage = "$sourceLabel active • $nearestSummary"
            )
        }
        // Automatically refresh live weather & air quality API for the detected GPS coordinates
        fetchLiveApiTransitData(lat, lng)
    }

    fun updateGpsStatusMessage(message: String) {
        _uiState.update { it.copy(gpsStatusMessage = message) }
    }

    fun applyNearestStopToPlanner() {
        val nearest = _uiState.value.nearestStops.firstOrNull() ?: return
        val estimatedTripKm = nearest.distanceKm.coerceIn(0.8, 12.0)
        _uiState.update { state ->
            recalculateFareAndCo2(
                state.copy(
                    origin = nearest.stop.name,
                    distanceInput = "%.1f".format(Locale.US, estimatedTripKm)
                )
            )
        }
    }

    fun updateAccelerometerReading(x: Float, y: Float, z: Float) {
        val totalAccel = sqrt(x * x + y * y + z * z)
        // Subtract Earth gravity (~9.81 m/s^2) to measure net linear motion
        val linearDelta = abs(totalAccel - 9.81f)
        val stateLabel = when {
            linearDelta < 0.6f -> "Stationary (Waiting at Bus Stop)"
            linearDelta < 2.2f -> "Walking on Campus"
            else -> "Active Motion / On Moving Bus"
        }
        _uiState.update {
            it.copy(
                accelX = x,
                accelY = y,
                accelZ = z,
                motionMagnitude = linearDelta,
                motionState = stateLabel,
                isAccelerometerActive = true
            )
        }
    }

    fun setAccelerometerActive(active: Boolean) {
        _uiState.update {
            it.copy(
                isAccelerometerActive = active,
                motionState = if (active) "Listening to Accelerometer..." else "Idle (Sensor Paused)"
            )
        }
    }

    // -------------------------------------------------------------------------
    // Pillar 2: Cloud Integration (Firebase Firestore Community Feed)
    // -------------------------------------------------------------------------

    fun startCloudFeedListener() {
        firestoreListener?.remove()
        _uiState.update { it.copy(isFirebaseConfigured = firebaseService.isConfigured) }
        firestoreListener = firebaseService.observeCommunityPosts(
            onPostsUpdated = { posts ->
                _uiState.update { it.copy(communityPosts = posts) }
            },
            onStatusMessage = { status ->
                _uiState.update { it.copy(cloudSyncStatus = status) }
            }
        )
    }

    fun shareTicketToCloud(ticket: TicketEntity) {
        val crowdStatus = _uiState.value.selectedCrowdStatus
        _uiState.update {
            it.copy(
                isCloudSyncing = true,
                cloudSyncStatus = "Uploading ${ticket.ticketId} to Firebase Firestore..."
            )
        }

        firebaseService.uploadPassToFirestore(ticket, crowdStatus) { success, message, uploadedPost ->
            if (success) {
                viewModelScope.launch(Dispatchers.IO) {
                    ticketRepository.markTicketAsSynced(ticket.ticketId)
                }
            }
            _uiState.update { state ->
                val updatedList = if (uploadedPost != null && state.communityPosts.none { it.documentId == uploadedPost.documentId }) {
                    listOf(uploadedPost) + state.communityPosts
                } else {
                    state.communityPosts
                }
                state.copy(
                    isCloudSyncing = false,
                    cloudSyncStatus = message,
                    communityPosts = updatedList
                )
            }
        }
    }

    fun syncLatestRoomPassToCloud() {
        val latest = roomTicketsStream.value.firstOrNull()
        if (latest == null) {
            _uiState.update {
                it.copy(cloudSyncStatus = "Save at least one transit pass in Room DB (Form screen) before syncing to Firestore.")
            }
            return
        }
        shareTicketToCloud(latest)
    }

    fun deleteCloudPost(post: CommunityTransitPost) {
        firebaseService.deleteCommunityPost(post.documentId) { _, message ->
            _uiState.update { it.copy(cloudSyncStatus = message) }
        }
    }

    fun isOwnCloudPost(post: CommunityTransitPost): Boolean {
        val uid = firebaseService.currentUserId ?: return false
        return post.uid == uid
    }

    override fun onCleared() {
        super.onCleared()
        firestoreListener?.remove()
    }
}
