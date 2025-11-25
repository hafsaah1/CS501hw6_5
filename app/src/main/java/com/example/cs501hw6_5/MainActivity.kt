package com.example.cs501hw6_5

import android.Manifest
import android.content.pm.PackageManager
import android.location.Geocoder
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Locale

class MainActivity : ComponentActivity() {

    // Helper to get location
    private val fusedLocationClient by lazy {
        LocationServices.getFusedLocationProviderClient(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Register the permission request
        val locationPermissionRequest = registerForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) { permissions ->
            // If granted, the MapScreen will handle the logic
        }

        // Launch permission request on startup
        locationPermissionRequest.launch(arrayOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ))

        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    MapScreen(fusedLocationClient)
                }
            }
        }
    }
}

@Composable
fun MapScreen(fusedLocationClient: com.google.android.gms.location.FusedLocationProviderClient) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // State
    var userLocation by remember { mutableStateOf<LatLng?>(null) }
    var addressText by remember { mutableStateOf("Locating...") }
    val customMarkers = remember { mutableStateListOf<LatLng>() }

    // Start Camera at generic location (0,0) until user is found
    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(LatLng(0.0, 0.0), 2f)
    }

    // Effect: Get Location when permission is ready
    LaunchedEffect(Unit) {
        if (ActivityCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            fusedLocationClient.lastLocation.addOnSuccessListener { location ->
                if (location != null) {
                    val latLng = LatLng(location.latitude, location.longitude)
                    userLocation = latLng

                    // Move camera to user
                    cameraPositionState.position = CameraPosition.fromLatLngZoom(latLng, 15f)

                    // Get Address
                    scope.launch(Dispatchers.IO) {
                        try {
                            val geocoder = Geocoder(context, Locale.getDefault())
                            @Suppress("DEPRECATION")
                            val addresses = geocoder.getFromLocation(location.latitude, location.longitude, 1)
                            if (!addresses.isNullOrEmpty()) {
                                addressText = addresses[0].getAddressLine(0)
                            } else {
                                addressText = "Address not found"
                            }
                        } catch (e: Exception) {
                            addressText = "Error finding address"
                        }
                    }
                }
            }
        } else {
            addressText = "Location Permission needed"
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Address Header
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.White)
                .padding(16.dp)
        ) {
            Text(
                text = "📍 $addressText",
                style = MaterialTheme.typography.bodyLarge
            )
        }

        // The Map
        GoogleMap(
            modifier = Modifier.fillMaxSize(),
            cameraPositionState = cameraPositionState,
            onMapClick = { latLng ->
                // Add a pin where the user taps
                customMarkers.add(latLng)
            }
        ) {
            // Marker for User
            userLocation?.let {
                Marker(
                    state = MarkerState(position = it),
                    title = "You",
                    snippet = "Current Location"
                )
            }

            // Markers for Taps
            customMarkers.forEach { pos ->
                Marker(
                    state = MarkerState(position = pos),
                    title = "Marked Location",
                    snippet = "${pos.latitude}, ${pos.longitude}",
                    icon = com.google.android.gms.maps.model.BitmapDescriptorFactory.defaultMarker(com.google.android.gms.maps.model.BitmapDescriptorFactory.HUE_AZURE)
                )
            }
        }
    }
}