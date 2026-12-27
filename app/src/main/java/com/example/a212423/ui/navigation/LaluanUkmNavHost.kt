package com.example.a212423.ui.navigation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.a212423.data.AppDatabase
import com.example.a212423.data.FirebaseService
import com.example.a212423.data.OfflineTicketRepository
import com.example.a212423.ui.screens.CloudFeedScreen
import com.example.a212423.ui.screens.FareCalculatorScreen
import com.example.a212423.ui.screens.HomeScreen
import com.example.a212423.ui.screens.LiveApiScreen
import com.example.a212423.ui.screens.PlannerScreen
import com.example.a212423.ui.screens.RouteDetailScreen
import com.example.a212423.ui.screens.SensorScreen
import com.example.a212423.ui.screens.TicketSummaryScreen
import com.example.a212423.ui.viewmodel.TransitViewModel

/**
 * Project 2 Navigation Routes — 8 Distinct Screens (Exceeding the 7-screen minimum requirement)
 */
enum class LaluanUkmScreen(val title: String) {
    HOME(title = "LaluanUKM • SDG 11"),
    PLANNER(title = "Trip Planner Form"),
    CALCULATOR(title = "Fare & CO₂ Calculator"),
    ROUTE_DETAIL(title = "Campus Route Details"),
    SUMMARY(title = "Saved Passes (Room DB)"),
    LIVE_API(title = "Live Weather & AQI API"),
    GPS_SENSOR(title = "GPS & Motion Sensors"),
    CLOUD_FEED(title = "Community Cloud Feed")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LaluanUkmAppBar(
    currentScreen: LaluanUkmScreen,
    canNavigateBack: Boolean,
    navigateUp: () -> Unit,
    modifier: Modifier = Modifier
) {
    TopAppBar(
        title = { Text(currentScreen.title) },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
        ),
        modifier = modifier,
        navigationIcon = {
            if (canNavigateBack) {
                IconButton(onClick = navigateUp) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back"
                    )
                }
            }
        }
    )
}

@Composable
fun LaluanUkmApp(
    navController: NavHostController = rememberNavController()
) {
    val context = LocalContext.current
    val viewModel: TransitViewModel = viewModel(
        factory = object : ViewModelProvider.Factory {
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                val database = AppDatabase.getDatabase(context)
                val repository = OfflineTicketRepository(database.ticketDao())
                val firebaseService = FirebaseService(context)
                @Suppress("UNCHECKED_CAST")
                return TransitViewModel(repository, firebaseService) as T
            }
        }
    )

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: LaluanUkmScreen.HOME.name
    val currentScreen = LaluanUkmScreen.entries.find { it.name == currentRoute } ?: LaluanUkmScreen.HOME
    val uiState by viewModel.uiState.collectAsState()
    val savedRoomTickets by viewModel.roomTicketsStream.collectAsState()
    val totalCo2Saved by viewModel.totalCo2SavedStream.collectAsState()

    Scaffold(
        topBar = {
            LaluanUkmAppBar(
                currentScreen = currentScreen,
                canNavigateBack = navController.previousBackStackEntry != null,
                navigateUp = { navController.navigateUp() }
            )
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = LaluanUkmScreen.HOME.name,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Screen 1: Home Dashboard
            composable(route = LaluanUkmScreen.HOME.name) {
                HomeScreen(
                    uiState = uiState,
                    savedRoomTickets = savedRoomTickets,
                    totalCo2Saved = totalCo2Saved,
                    onDeleteRoomTicket = { ticket -> viewModel.deleteTicketFromRoom(ticket) },
                    onNavigateToPlanner = { navController.navigate(LaluanUkmScreen.PLANNER.name) },
                    onNavigateToCalculator = { navController.navigate(LaluanUkmScreen.CALCULATOR.name) },
                    onNavigateToDetail = { navController.navigate(LaluanUkmScreen.ROUTE_DETAIL.name) },
                    onNavigateToSummary = { navController.navigate(LaluanUkmScreen.SUMMARY.name) },
                    onNavigateToApi = { navController.navigate(LaluanUkmScreen.LIVE_API.name) },
                    onNavigateToSensor = { navController.navigate(LaluanUkmScreen.GPS_SENSOR.name) },
                    onNavigateToCloud = { navController.navigate(LaluanUkmScreen.CLOUD_FEED.name) }
                )
            }

            // Screen 2: Trip Form Input
            composable(route = LaluanUkmScreen.PLANNER.name) {
                PlannerScreen(
                    viewModel = viewModel,
                    uiState = uiState,
                    onNavigateToSummary = { navController.navigate(LaluanUkmScreen.SUMMARY.name) }
                )
            }

            // Screen 3: Fare & CO2 Calculation
            composable(route = LaluanUkmScreen.CALCULATOR.name) {
                FareCalculatorScreen(
                    uiState = uiState,
                    onNavigateToDetail = { navController.navigate(LaluanUkmScreen.ROUTE_DETAIL.name) },
                    onNavigateToSummary = { navController.navigate(LaluanUkmScreen.SUMMARY.name) }
                )
            }

            // Screen 4: Campus Route Details
            composable(route = LaluanUkmScreen.ROUTE_DETAIL.name) {
                RouteDetailScreen(
                    onNavigateToPlanner = { navController.navigate(LaluanUkmScreen.PLANNER.name) },
                    onNavigateToSummary = { navController.navigate(LaluanUkmScreen.SUMMARY.name) }
                )
            }

            // Screen 5: Room DB Persistent Passes List
            composable(route = LaluanUkmScreen.SUMMARY.name) {
                TicketSummaryScreen(
                    viewModel = viewModel,
                    savedRoomTickets = savedRoomTickets,
                    onNavigateToHome = {
                        navController.popBackStack(LaluanUkmScreen.HOME.name, inclusive = false)
                    },
                    onNavigateToPlanner = { navController.navigate(LaluanUkmScreen.PLANNER.name) },
                    onNavigateToCloud = { navController.navigate(LaluanUkmScreen.CLOUD_FEED.name) }
                )
            }

            // Screen 6: Live REST API (Open-Meteo Weather & Air Quality)
            composable(route = LaluanUkmScreen.LIVE_API.name) {
                LiveApiScreen(
                    viewModel = viewModel,
                    uiState = uiState,
                    onNavigateToPlanner = { navController.navigate(LaluanUkmScreen.PLANNER.name) },
                    onNavigateBack = { navController.popBackStack() }
                )
            }

            // Screen 7: Hardware Sensors (GPS Location & Accelerometer)
            composable(route = LaluanUkmScreen.GPS_SENSOR.name) {
                SensorScreen(
                    viewModel = viewModel,
                    uiState = uiState,
                    onUseNearestInPlanner = {
                        viewModel.applyNearestStopToPlanner()
                        navController.navigate(LaluanUkmScreen.PLANNER.name)
                    },
                    onNavigateBack = { navController.popBackStack() }
                )
            }

            // Screen 8: Firebase Firestore Community Eco-Commute Feed
            composable(route = LaluanUkmScreen.CLOUD_FEED.name) {
                CloudFeedScreen(
                    viewModel = viewModel,
                    uiState = uiState,
                    savedRoomTickets = savedRoomTickets,
                    onNavigateToPlanner = { navController.navigate(LaluanUkmScreen.PLANNER.name) },
                    onNavigateBack = { navController.popBackStack() }
                )
            }
        }
    }
}
