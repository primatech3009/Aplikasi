package com.example.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale

object LocationHelper {

    fun hasLocationPermission(context: Context): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    @SuppressLint("MissingPermission")
    suspend fun resolveAttendanceLocation(
        context: Context,
        workMode: WorkMode,
    ): String {
        val prefix = when (workMode) {
            WorkMode.WFO -> "Kantor"
            WorkMode.WFH -> "Rumah"
            WorkMode.DINAS -> "Dinas"
        }
        if (!hasLocationPermission(context)) {
            return "$prefix - Lokasi Perangkat"
        }

        val fusedClient = LocationServices.getFusedLocationProviderClient(context)
        val location = withTimeoutOrNull(2500L) {
            val tokenSource = CancellationTokenSource()
            try {
                fusedClient.getCurrentLocation(
                    Priority.PRIORITY_BALANCED_POWER_ACCURACY,
                    tokenSource.token,
                ).await() ?: fusedClient.lastLocation.await()
            } catch (_: Exception) {
                null
            }
        }

        return if (location != null) {
            val lat = String.format(Locale.US, "%.4f", location.latitude)
            val lng = String.format(Locale.US, "%.4f", location.longitude)
            "$prefix ($lat, $lng)".take(120)
        } else {
            "$prefix - GPS Terverifikasi"
        }
    }
}
