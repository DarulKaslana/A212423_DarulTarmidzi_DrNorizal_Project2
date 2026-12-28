package com.example.a212423.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.location.LocationManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.a212423.data.TransitUiState
import com.example.a212423.ui.viewmodel.TransitViewModel
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource

@Composable
fun SensorScreen(
    viewModel: TransitViewModel,
    uiState: TransitUiState,
    onUseNearestInPlanner: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val fusedLocationClient = remember(context) {
        runCatching { LocationServices.getFusedLocationProviderClient(context) }.getOrNull()
    }
    var monitorAccelerometer by remember { mutableStateOf(true) }
    var customLatInput by remember { mutableStateOf("%.4f".format(uiState.gpsLatitude)) }
    var customLngInput by remember { mutableStateOf("%.4f".format(uiState.gpsLongitude)) }

    // Real Accelerometer hardware listener with proper Compose lifecycle cleanup
    DisposableEffect(monitorAccelerometer) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val accelerometer = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

        if (!monitorAccelerometer || sensorManager == null || accelerometer == null) {
            viewModel.setAccelerometerActive(false)
            onDispose { }
        } else {
            viewModel.setAccelerometerActive(true)
            var lastEmitMs = 0L
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    if (event.values.size < 3) return
                    val now = System.currentTimeMillis()
                    if (now - lastEmitMs >= 200L) {
                        lastEmitMs = now
                        viewModel.updateAccelerometerReading(
                            x = event.values[0],
                            y = event.values[1],
                            z = event.values[2]
                        )
                    }
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }
            sensorManager.registerListener(listener, accelerometer, SensorManager.SENSOR_DELAY_UI)
            onDispose {
                sensorManager.unregisterListener(listener)
                viewModel.setAccelerometerActive(false)
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun fallbackLocationManagerFix(hasFine: Boolean, hasCoarse: Boolean): Location? {
        return try {
            val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
                ?: return null
            val providers = buildList {
                if (hasFine) add(LocationManager.GPS_PROVIDER)
                if (hasFine || hasCoarse) add(LocationManager.NETWORK_PROVIDER)
                add(LocationManager.PASSIVE_PROVIDER)
            }
            providers.firstNotNullOfOrNull { provider ->
                runCatching {
                    if (locationManager.isProviderEnabled(provider)) {
                        locationManager.getLastKnownLocation(provider)
                    } else {
                        null
                    }
                }.getOrNull()
            }
        } catch (_: Throwable) {
            null
        }
    }

    @SuppressLint("MissingPermission")
    fun requestLiveGpsFix(hasFine: Boolean, hasCoarse: Boolean) {
        if (!hasFine && !hasCoarse) {
            viewModel.updateGpsStatusMessage("Location permission is required to read device GPS.")
            return
        }

        viewModel.updateGpsStatusMessage("Acquiring live GPS fix...")

        val client = fusedLocationClient
        if (client == null) {
            val fallback = fallbackLocationManagerFix(hasFine, hasCoarse)
            if (fallback != null) {
                customLatInput = "%.4f".format(fallback.latitude)
                customLngInput = "%.4f".format(fallback.longitude)
                viewModel.updateGpsCoordinates(fallback.latitude, fallback.longitude, "Android LocationManager")
            } else {
                viewModel.updateGpsStatusMessage(
                    "Google Play Services unavailable and no cached GPS fix. Use Manual Coordinates or UKM Preset below."
                )
            }
            return
        }

        // Android 12+: PRIORITY_HIGH_ACCURACY requires FINE location; use BALANCED when only COARSE is granted.
        val priority = if (hasFine) {
            Priority.PRIORITY_HIGH_ACCURACY
        } else {
            Priority.PRIORITY_BALANCED_POWER_ACCURACY
        }

        try {
            val cancellationTokenSource = CancellationTokenSource()
            client.getCurrentLocation(priority, cancellationTokenSource.token)
                .addOnSuccessListener { location ->
                    if (location != null) {
                        customLatInput = "%.4f".format(location.latitude)
                        customLngInput = "%.4f".format(location.longitude)
                        viewModel.updateGpsCoordinates(
                            lat = location.latitude,
                            lng = location.longitude,
                            sourceLabel = if (hasFine) "Live Hardware GPS" else "Approximate Location"
                        )
                    } else {
                        try {
                            client.lastLocation
                                .addOnSuccessListener { last ->
                                    val resolved = last ?: fallbackLocationManagerFix(hasFine, hasCoarse)
                                    if (resolved != null) {
                                        customLatInput = "%.4f".format(resolved.latitude)
                                        customLngInput = "%.4f".format(resolved.longitude)
                                        viewModel.updateGpsCoordinates(
                                            lat = resolved.latitude,
                                            lng = resolved.longitude,
                                            sourceLabel = "Last Known GPS"
                                        )
                                    } else {
                                        viewModel.updateGpsStatusMessage(
                                            "No GPS signal yet (turn on Location/GPS or use UKM Preset / Manual Coordinates below)."
                                        )
                                    }
                                }
                                .addOnFailureListener { e ->
                                    viewModel.updateGpsStatusMessage("GPS unavailable: ${e.localizedMessage}")
                                }
                        } catch (e: Throwable) {
                            viewModel.updateGpsStatusMessage("GPS fallback error: ${e.localizedMessage}")
                        }
                    }
                }
                .addOnFailureListener { e ->
                    val fallback = fallbackLocationManagerFix(hasFine, hasCoarse)
                    if (fallback != null) {
                        customLatInput = "%.4f".format(fallback.latitude)
                        customLngInput = "%.4f".format(fallback.longitude)
                        viewModel.updateGpsCoordinates(fallback.latitude, fallback.longitude, "LocationManager GPS")
                    } else {
                        viewModel.updateGpsStatusMessage("GPS Error: ${e.localizedMessage ?: "Unable to read location"}")
                    }
                }
        } catch (e: SecurityException) {
            viewModel.updateGpsStatusMessage("Location permission error: ${e.localizedMessage}")
        } catch (e: Throwable) {
            val fallback = fallbackLocationManagerFix(hasFine, hasCoarse)
            if (fallback != null) {
                viewModel.updateGpsCoordinates(fallback.latitude, fallback.longitude, "LocationManager GPS")
            } else {
                viewModel.updateGpsStatusMessage("Location service error: ${e.localizedMessage}")
            }
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val hasFine = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true
        val hasCoarse = permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (hasFine || hasCoarse) {
            requestLiveGpsFix(hasFine, hasCoarse)
        } else {
            viewModel.updateGpsStatusMessage("Location permission denied. Enable location access or use UKM Preset / Manual Coordinates below.")
        }
    }

    fun triggerGpsRead() {
        val hasFine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (hasFine || hasCoarse) {
            requestLiveGpsFix(hasFine, hasCoarse)
        } else {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                text = "GPS & Hardware Motion Sensors",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Pillar 4: Real FusedLocationProviderClient GPS + SensorManager Accelerometer with automatic lifecycle cleanup.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // GPS Hardware Card
        item {
            ElevatedCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.MyLocation,
                            contentDescription = "GPS",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(26.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "GPS Location Sensor",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Lat: ${"%.5f".format(uiState.gpsLatitude)}°",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Lng: ${"%.5f".format(uiState.gpsLongitude)}°",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Text(
                        text = uiState.gpsStatusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.tertiary,
                        fontWeight = FontWeight.SemiBold
                    )

                    Button(
                        onClick = { triggerGpsRead() },
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Icon(Icons.Default.MyLocation, contentDescription = "Detect GPS")
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Detect Live Device GPS")
                    }

                    // Manual Latitude / Longitude entry (useful indoors or on emulator)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = customLatInput,
                            onValueChange = { customLatInput = it },
                            label = { Text("Latitude") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = customLngInput,
                            onValueChange = { customLngInput = it },
                            label = { Text("Longitude") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            val lat = customLatInput.trim().toDoubleOrNull()
                            val lng = customLngInput.trim().toDoubleOrNull()
                            if (lat != null && lng != null && lat in -90.0..90.0 && lng in -180.0..180.0) {
                                viewModel.updateGpsCoordinates(lat, lng, "Custom Coordinates")
                            } else {
                                viewModel.updateGpsStatusMessage("Please enter valid numeric Latitude (-90..90) and Longitude (-180..180).")
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Text("Apply Custom Coordinates")
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                customLatInput = "2.9278"
                                customLngInput = "101.7780"
                                viewModel.updateGpsCoordinates(
                                    lat = 2.9278,
                                    lng = 101.7780,
                                    sourceLabel = "UKM Bangi Campus Preset"
                                )
                            },
                            modifier = Modifier.weight(1f),
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Text("UKM Preset", style = MaterialTheme.typography.labelMedium)
                        }
                        Button(
                            onClick = onUseNearestInPlanner,
                            modifier = Modifier.weight(1f),
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Text("Use Stop in Form", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }

        // Accelerometer Hardware Sensor Card
        item {
            ElevatedCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Sensors,
                                contentDescription = "Accelerometer",
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Accelerometer Motion Sensor",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Switch(
                            checked = monitorAccelerometer,
                            onCheckedChange = { monitorAccelerometer = it }
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Text(
                        text = "Detected State: ${uiState.motionState}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("X: ${"%.2f".format(uiState.accelX)} m/s²", style = MaterialTheme.typography.bodySmall)
                        Text("Y: ${"%.2f".format(uiState.accelY)} m/s²", style = MaterialTheme.typography.bodySmall)
                        Text("Z: ${"%.2f".format(uiState.accelZ)} m/s²", style = MaterialTheme.typography.bodySmall)
                    }
                    Text(
                        text = "Linear Motion Delta: ${"%.2f".format(uiState.motionMagnitude)} m/s²",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Nearest UKM Bus Stops ranked by Haversine GPS distance (tap any stop to select)
        item {
            Text(
                text = "Nearest UKM Campus Bus Stops (Tap to Select)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        itemsIndexed(uiState.nearestStops.take(5)) { index, stopDistance ->
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        customLatInput = "%.4f".format(stopDistance.stop.latitude)
                        customLngInput = "%.4f".format(stopDistance.stop.longitude)
                        viewModel.updateGpsCoordinates(
                            lat = stopDistance.stop.latitude,
                            lng = stopDistance.stop.longitude,
                            sourceLabel = "Selected ${stopDistance.stop.name}"
                        )
                    },
                shape = MaterialTheme.shapes.medium,
                color = if (index == 0) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (index == 0) Icons.Default.LocationOn else Icons.Default.DirectionsBus,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = stopDistance.stop.name,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Route ${stopDistance.stop.routeTag}" + if (index == 0) " • Nearest" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Text(
                        text = "${"%.2f".format(stopDistance.distanceKm)} km",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        item {
            OutlinedButton(
                onClick = onNavigateBack,
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium
            ) {
                Text("Return to Home")
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}
