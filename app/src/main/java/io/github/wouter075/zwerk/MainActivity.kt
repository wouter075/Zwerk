package io.github.wouter075.zwerk

import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import io.github.wouter075.zwerk.ui.navigation.ZwerkNavHost
import io.github.wouter075.zwerk.ui.theme.ZwerkTheme

class MainActivity : ComponentActivity() {

    private val container by lazy { (application as ZwerkApp).container }

    private val locationPermission = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { refreshLocation() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val prefs = getSharedPreferences("zwerk", MODE_PRIVATE)
        if (savedInstanceState == null && !container.locationRepository.hasPermission() &&
            !prefs.getBoolean("asked_location", false)
        ) {
            // Eén keer vragen bij de eerste start; weigeren mag, dan gebruiken we De Bilt.
            prefs.edit().putBoolean("asked_location", true).apply()
            requestLocation()
        }

        setContent {
            val dark = isSystemInDarkTheme()
            ZwerkTheme(darkTheme = dark) {
                ZwerkNavHost(container, darkTheme = dark, onRequestLocation = ::requestLocation)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        refreshLocation()
    }

    private fun requestLocation() {
        locationPermission.launch(
            arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION),
        )
    }

    private fun refreshLocation() {
        lifecycleScope.launch { container.locationRepository.refresh() }
    }
}
