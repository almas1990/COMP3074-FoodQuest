package com.comp3074.foodquest.data

import android.content.Context
import android.location.Geocoder
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed class AddressResult {
    data class Found(val latitude: Double, val longitude: Double) : AddressResult()
    object NoMatch : AddressResult()
    object Unavailable : AddressResult()
}

fun interface AddressLookup {
    suspend fun find(address: String): AddressResult
}

class AndroidAddressLookup(context: Context) : AddressLookup {
    private val context = context.applicationContext

    override suspend fun find(address: String): AddressResult = withContext(Dispatchers.IO) {
        if (address.isBlank()) return@withContext AddressResult.NoMatch
        if (!Geocoder.isPresent()) return@withContext AddressResult.Unavailable
        try {
            // The blocking overload supports the application's API 26 minimum.
            @Suppress("DEPRECATION")
            val match = Geocoder(context).getFromLocationName(address.trim(), 1)?.firstOrNull()
            if (match == null) AddressResult.NoMatch
            else AddressResult.Found(match.latitude, match.longitude)
        } catch (_: IOException) {
            AddressResult.Unavailable
        } catch (_: IllegalArgumentException) {
            AddressResult.NoMatch
        }
    }
}
