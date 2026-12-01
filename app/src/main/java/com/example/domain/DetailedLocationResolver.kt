package com.example.domain

import android.annotation.SuppressLint
import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import androidx.core.os.CancellationSignal
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import java.util.TimeZone
import kotlin.coroutines.resume
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class DetailedResolvedLocation(
    val latitude: Double,
    val longitude: Double,
    val detailedAreaNameAr: String,
    val cityNameAr: String,
    val countryNameAr: String,
    val timeZoneId: String,
    val nearestBuiltInCity: CityLocation,
    val distanceToNearestKm: Double,
    val resolvedViaGeocoder: Boolean
)

/**
 * خط أنابيب الموقع الجغرافي التفصيلي ثلاثي الطبقات (100% غير متزامن على Dispatchers.IO):
 * - الطبقة 1 (الإحداثيات الحية): طلب موقع حي عبر LocationManagerCompat.getCurrentLocation
 *   مع مهلة 8 ثوانٍ وبديل من أحدث موقع مخزن صالح من GPS / Network.
 * - الطبقة 2 (العنوان التفصيلي الذكي): استدعاء Geocoder غير المتزامن (GeocodeListener لـ API 33+
 *   و Dispatchers.IO للإصدارات الأقدم) لاستخراج (الحي/المديرية، المدينة، الدولة) دون تكرار.
 * - الطبقة 3 (البديل المحلي الفوري دون إنترنت): حساب المسافة الكروية (Haversine) في قاعدة المدن
 *   والأحياء العربية والعالمية المدمجة لعرض أقرب منطقة دقيقة فوراً دون أي خطأ.
 */
object DetailedLocationResolver {

    private const val EARTH_RADIUS_KM = 6371.0

    @SuppressLint("MissingPermission")
    suspend fun resolveLiveLocation(context: Context): DetailedResolvedLocation? = withContext(Dispatchers.IO) {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return@withContext null

        // Layer 1: Live coordinates (fresh fix or recent cached location)
        val liveLocation = requestFreshOrRecentLocation(context, lm) ?: return@withContext null
        val lat = liveLocation.latitude
        val lon = liveLocation.longitude
        if (!LocationProfile.isValidCoordinates(lat, lon)) return@withContext null

        // Layer 3 (Always computed as baseline & fallback): Haversine spherical distance to built-in cities
        val (nearestCity, distKm) = findNearestCityHaversine(lat, lon)
        val deviceTz = TimeZone.getDefault().id.ifBlank { nearestCity.timeZoneId }

        // Layer 2: Asynchronous Reverse Geocoding in Arabic for neighborhood / district / city
        val geocoded = reverseGeocodeArabicAsync(context, lat, lon)
        if (geocoded != null) {
            DetailedResolvedLocation(
                latitude = lat,
                longitude = lon,
                detailedAreaNameAr = geocoded.first,
                cityNameAr = geocoded.second,
                countryNameAr = geocoded.third.ifBlank { nearestCity.countryAr },
                timeZoneId = deviceTz,
                nearestBuiltInCity = nearestCity,
                distanceToNearestKm = distKm,
                resolvedViaGeocoder = true
            )
        } else {
            val areaLabel = if (distKm <= 35.0) {
                nearestCity.nameAr
            } else {
                "قرب ${nearestCity.nameAr} (${String.format(Locale.US, "%.0f", distKm)} كم)"
            }
            DetailedResolvedLocation(
                latitude = lat,
                longitude = lon,
                detailedAreaNameAr = areaLabel,
                cityNameAr = areaLabel,
                countryNameAr = nearestCity.countryAr,
                timeZoneId = deviceTz,
                nearestBuiltInCity = nearestCity,
                distanceToNearestKm = distKm,
                resolvedViaGeocoder = false
            )
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun requestFreshOrRecentLocation(
        context: Context,
        lm: LocationManager
    ): Location? {
        val enabledProviders = runCatching { lm.getProviders(true) }.getOrDefault(emptyList())
        val allProviders = (enabledProviders + listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        )).distinct()

        // Check if we already have a very fresh last-known location (< 10 minutes old)
        val now = System.currentTimeMillis()
        var bestCached: Location? = null
        for (provider in allProviders) {
            val loc = runCatching { lm.getLastKnownLocation(provider) }.getOrNull() ?: continue
            if (!LocationProfile.isValidCoordinates(loc.latitude, loc.longitude)) continue
            if (bestCached == null || loc.accuracy < bestCached.accuracy || loc.time > bestCached.time) {
                bestCached = loc
            }
        }
        if (bestCached != null && (now - bestCached.time) in 0..600_000L) {
            return bestCached
        }

        // Request an active live location fix with an 8-second timeout across prioritized providers
        val activeProviders = listOf(
            LocationManager.NETWORK_PROVIDER,
            LocationManager.GPS_PROVIDER
        ).filter { p -> runCatching { lm.isProviderEnabled(p) }.getOrDefault(false) }

        for (provider in activeProviders) {
            val fresh = withTimeoutOrNull(4_500L) {
                awaitSingleLocationFix(context, lm, provider)
            }
            if (fresh != null && LocationProfile.isValidCoordinates(fresh.latitude, fresh.longitude)) {
                return fresh
            }
        }

        // Fallback to any valid cached location on device
        return bestCached
    }

    @SuppressLint("MissingPermission")
    private suspend fun awaitSingleLocationFix(
        context: Context,
        lm: LocationManager,
        provider: String
    ): Location? = suspendCancellableCoroutine { cont ->
        val cancelSignal = CancellationSignal()
        cont.invokeOnCancellation { cancelSignal.cancel() }
        runCatching {
            LocationManagerCompat.getCurrentLocation(
                lm,
                provider,
                cancelSignal,
                ContextCompat.getMainExecutor(context)
            ) { location ->
                if (cont.isActive) {
                    cont.resume(location)
                }
            }
        }.onFailure {
            if (cont.isActive) {
                cont.resume(null)
            }
        }
    }

    private suspend fun reverseGeocodeArabicAsync(
        context: Context,
        latitude: Double,
        longitude: Double
    ): Triple<String, String, String>? = withContext(Dispatchers.IO) {
        if (!Geocoder.isPresent()) return@withContext null
        val geocoder = Geocoder(context, Locale("ar"))

        val address: Address? = withTimeoutOrNull(4_000L) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                suspendCancellableCoroutine { cont ->
                    runCatching {
                        geocoder.getFromLocation(
                            latitude,
                            longitude,
                            1,
                            object : Geocoder.GeocodeListener {
                                override fun onGeocode(addresses: MutableList<Address>) {
                                    if (cont.isActive) cont.resume(addresses.firstOrNull())
                                }

                                override fun onError(errorMessage: String?) {
                                    if (cont.isActive) cont.resume(null)
                                }
                            }
                        )
                    }.onFailure {
                        if (cont.isActive) cont.resume(null)
                    }
                }
            } else {
                @Suppress("DEPRECATION")
                runCatching { geocoder.getFromLocation(latitude, longitude, 1)?.firstOrNull() }.getOrNull()
            }
        }

        if (address == null) return@withContext null
        formatDetailedArabicAddress(address)
    }

    /**
     * يرتب العنوان التفصيلي بتسلسل ذكي غير مكرر: (الحي/المديرية، المدينة، الدولة)
     */
    fun formatDetailedArabicAddress(address: Address): Triple<String, String, String>? {
        val neighborhood = listOfNotNull(
            address.subLocality?.trim(),
            address.thoroughfare?.trim(),
            address.featureName?.trim()?.takeIf { it.length > 2 && !it.all { c -> c.isDigit() || c == '+' } }
        ).firstOrNull { it.isNotBlank() }.orEmpty()

        val city = listOfNotNull(
            address.locality?.trim(),
            address.subAdminArea?.trim(),
            address.adminArea?.trim()
        ).firstOrNull { it.isNotBlank() }.orEmpty()

        val country = address.countryName?.trim().orEmpty()

        if (neighborhood.isBlank() && city.isBlank()) return null

        val combinedCityLabel = when {
            neighborhood.isNotBlank() && city.isNotBlank() && !city.contains(neighborhood) && !neighborhood.contains(city) ->
                "$neighborhood، $city"
            city.isNotBlank() -> city
            else -> neighborhood
        }

        return Triple(combinedCityLabel, combinedCityLabel, country)
    }

    /**
     * يحسب المسافة الكروية الدقيقة (Haversine) بالكيلومتر بين نقطتين على سطح الأرض.
     */
    fun haversineDistanceKm(
        lat1: Double,
        lon1: Double,
        lat2: Double,
        lon2: Double
    ): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val rLat1 = Math.toRadians(lat1)
        val rLat2 = Math.toRadians(lat2)

        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(rLat1) * cos(rLat2) * sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1.0 - a))
        return EARTH_RADIUS_KM * c
    }

    fun findNearestCityHaversine(latitude: Double, longitude: Double): Pair<CityLocation, Double> {
        var bestCity = BuiltInCities.defaultCity
        var bestDist = Double.MAX_VALUE
        for (city in BuiltInCities.cities) {
            val d = haversineDistanceKm(latitude, longitude, city.latitude, city.longitude)
            if (d < bestDist) {
                bestDist = d
                bestCity = city
            }
        }
        return bestCity to bestDist
    }
}
