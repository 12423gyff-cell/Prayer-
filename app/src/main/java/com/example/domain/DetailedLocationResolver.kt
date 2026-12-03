package com.example.domain

import android.annotation.SuppressLint
import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.Looper
import androidx.core.content.ContextCompat
import androidx.core.location.LocationListenerCompat
import androidx.core.location.LocationManagerCompat
import androidx.core.location.LocationRequestCompat
import androidx.core.os.CancellationSignal
import com.google.android.gms.common.api.ResolvableApiException
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.LocationSettingsRequest
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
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
 * - الطبقة 1 (الإحداثيات الحية الهجينة): يدمج Google Play Services FusedLocationProviderClient
 *   (PRIORITY_HIGH_ACCURACY + PRIORITY_BALANCED_POWER_ACCURACY + lastLocation) بالتوازي مع
 *   LocationManager (FUSED + NETWORK + GPS + PASSIVE) وبث تحديثات نشط لضمان التقاط الموقع الدقيق
 *   سواء كان المستخدم داخل المباني (Wi-Fi/Cell) أو في الهواء الطلق (GPS).
 * - الطبقة 2 (العنوان التفصيلي الذكي): استدعاء Geocoder غير المتزامن (GeocodeListener لـ API 33+
 *   و Dispatchers.IO للإصدارات الأقدم) لاستخراج (الحي/المديرية، المدينة، الدولة) دون تكرار.
 * - الطبقة 3 (البديل المحلي الفوري دون إنترنت): حساب المسافة الكروية (Haversine) في قاعدة المدن
 *   والأحياء العربية والعالمية المدمجة لعرض أقرب منطقة دقيقة فوراً دون أي خطأ.
 */
object DetailedLocationResolver {

    private const val EARTH_RADIUS_KM = 6371.0

    fun isLocationServicesEnabled(context: Context): Boolean {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return false
        return runCatching { LocationManagerCompat.isLocationEnabled(lm) }.getOrElse {
            runCatching {
                lm.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                    lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
            }.getOrDefault(false)
        }
    }

    /**
     * Checks whether device Location / High-Accuracy GPS settings are enabled and, if turned off,
     * supplies a [ResolvableApiException] so the caller can pop up Android's native
     * "Turn on device location?" dialog directly inside the app.
     */
    fun checkDeviceLocationSettingsForGps(
        context: Context,
        onReady: () -> Unit,
        onResolvableFailure: (ResolvableApiException) -> Unit,
        onUnavailable: () -> Unit
    ) {
        runCatching {
            val req = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 5_000L)
                .setMinUpdateIntervalMillis(2_000L)
                .build()
            val settingsReq = LocationSettingsRequest.Builder()
                .addLocationRequest(req)
                .setAlwaysShow(true)
                .build()
            LocationServices.getSettingsClient(context)
                .checkLocationSettings(settingsReq)
                .addOnSuccessListener { onReady() }
                .addOnFailureListener { exc ->
                    if (exc is ResolvableApiException) {
                        onResolvableFailure(exc)
                    } else {
                        onUnavailable()
                    }
                }
        }.onFailure {
            onUnavailable()
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun resolveLiveLocation(context: Context): DetailedResolvedLocation? = withContext(Dispatchers.IO) {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return@withContext null

        // Layer 1: Hybrid live coordinates (FusedLocationProviderClient + LocationManager + Cached fallback)
        val liveLocation = requestHybridFreshOrRecentLocation(context, lm) ?: return@withContext null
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
    private suspend fun requestHybridFreshOrRecentLocation(
        context: Context,
        lm: LocationManager
    ): Location? = coroutineScope {
        val now = System.currentTimeMillis()

        // 1. Gather best cached location from both FusedLocationProviderClient and LocationManager
        val fusedLastDeferred = async { awaitFusedLastLocation(context) }
        val managerCached = getBestLocationManagerCached(lm)
        val fusedLast = withTimeoutOrNull(1_800L) { fusedLastDeferred.await() }

        val bestCached = pickBetterLocation(fusedLast, managerCached)
        // If we have a very fresh fix (< 3 minutes old and accuracy <= 250m), return immediately
        if (bestCached != null &&
            (now - bestCached.time) in 0..180_000L &&
            (bestCached.accuracy <= 0f || bestCached.accuracy <= 250f)
        ) {
            return@coroutineScope bestCached
        }

        // 2. Request live fix concurrently from Fused (High Accuracy + Balanced) and LocationManager
        val fusedHighJob = async {
            withTimeoutOrNull(5_500L) {
                awaitFusedCurrentLocation(context, Priority.PRIORITY_HIGH_ACCURACY)
            }
        }
        val fusedBalancedJob = async {
            withTimeoutOrNull(4_500L) {
                awaitFusedCurrentLocation(context, Priority.PRIORITY_BALANCED_POWER_ACCURACY)
            }
        }
        val managerLiveJob = async {
            withTimeoutOrNull(5_500L) {
                awaitLocationManagerLiveFix(context, lm)
            }
        }

        val fusedBalanced = fusedBalancedJob.await()
        if (isValidLocation(fusedBalanced) && (fusedBalanced!!.accuracy <= 120f)) {
            fusedHighJob.cancel()
            managerLiveJob.cancel()
            return@coroutineScope fusedBalanced
        }

        val fusedHigh = fusedHighJob.await()
        if (isValidLocation(fusedHigh)) {
            managerLiveJob.cancel()
            return@coroutineScope pickBetterLocation(fusedHigh, fusedBalanced)
        }

        val managerLive = managerLiveJob.await()
        val bestLive = pickBetterLocation(pickBetterLocation(fusedHigh, fusedBalanced), managerLive)
        if (isValidLocation(bestLive)) {
            return@coroutineScope bestLive
        }

        // 3. Fallback to any valid cached location from Fused or LocationManager
        bestCached ?: getBestLocationManagerCached(lm)
    }

    private fun isValidLocation(loc: Location?): Boolean {
        if (loc == null) return false
        if (loc.latitude == 0.0 && loc.longitude == 0.0) return false
        return LocationProfile.isValidCoordinates(loc.latitude, loc.longitude)
    }

    private fun pickBetterLocation(a: Location?, b: Location?): Location? {
        val validA = a?.takeIf { isValidLocation(it) }
        val validB = b?.takeIf { isValidLocation(it) }
        if (validA == null) return validB
        if (validB == null) return validA

        val timeDelta = validA.time - validB.time
        if (timeDelta > 120_000L) return validA
        if (timeDelta < -120_000L) return validB

        val accA = if (validA.hasAccuracy() && validA.accuracy > 0f) validA.accuracy else 500f
        val accB = if (validB.hasAccuracy() && validB.accuracy > 0f) validB.accuracy else 500f
        return if (accA <= accB) validA else validB
    }

    @SuppressLint("MissingPermission")
    private fun getBestLocationManagerCached(lm: LocationManager): Location? {
        val enabledProviders = runCatching { lm.getProviders(true) }.getOrDefault(emptyList())
        val allProviders = (enabledProviders + listOf(
            "fused",
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        )).distinct()

        var bestCached: Location? = null
        for (provider in allProviders) {
            val loc = runCatching { lm.getLastKnownLocation(provider) }.getOrNull() ?: continue
            if (!isValidLocation(loc)) continue
            bestCached = pickBetterLocation(bestCached, loc)
        }
        return bestCached
    }

    @SuppressLint("MissingPermission")
    private suspend fun awaitFusedLastLocation(context: Context): Location? =
        suspendCancellableCoroutine { cont ->
            runCatching {
                val client = LocationServices.getFusedLocationProviderClient(context)
                client.lastLocation
                    .addOnSuccessListener { loc ->
                        if (cont.isActive) cont.resume(loc?.takeIf { isValidLocation(it) })
                    }
                    .addOnFailureListener {
                        if (cont.isActive) cont.resume(null)
                    }
                    .addOnCanceledListener {
                        if (cont.isActive) cont.resume(null)
                    }
            }.onFailure {
                if (cont.isActive) cont.resume(null)
            }
        }

    @SuppressLint("MissingPermission")
    private suspend fun awaitFusedCurrentLocation(
        context: Context,
        priority: Int
    ): Location? = suspendCancellableCoroutine { cont ->
        val cts = CancellationTokenSource()
        cont.invokeOnCancellation { runCatching { cts.cancel() } }
        runCatching {
            val client = LocationServices.getFusedLocationProviderClient(context)
            client.getCurrentLocation(priority, cts.token)
                .addOnSuccessListener { loc ->
                    if (cont.isActive) cont.resume(loc?.takeIf { isValidLocation(it) })
                }
                .addOnFailureListener {
                    if (cont.isActive) cont.resume(null)
                }
                .addOnCanceledListener {
                    if (cont.isActive) cont.resume(null)
                }
        }.onFailure {
            if (cont.isActive) cont.resume(null)
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun awaitLocationManagerLiveFix(
        context: Context,
        lm: LocationManager
    ): Location? {
        val candidateProviders = listOf(
            "fused",
            LocationManager.NETWORK_PROVIDER,
            LocationManager.GPS_PROVIDER
        ).filter { p -> runCatching { lm.isProviderEnabled(p) }.getOrDefault(false) }

        for (provider in candidateProviders) {
            val fix = withTimeoutOrNull(2_800L) {
                awaitSingleLocationFix(context, lm, provider)
            }
            if (isValidLocation(fix)) return fix
        }

        // Active listener fallback across first enabled provider
        val activeProvider = candidateProviders.firstOrNull() ?: return null
        return withTimeoutOrNull(3_000L) {
            awaitActiveLocationUpdate(lm, activeProvider)
        }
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

    @SuppressLint("MissingPermission")
    private suspend fun awaitActiveLocationUpdate(
        lm: LocationManager,
        provider: String
    ): Location? = suspendCancellableCoroutine { cont ->
        val listener = object : LocationListenerCompat {
            override fun onLocationChanged(location: Location) {
                runCatching { lm.removeUpdates(this) }
                if (cont.isActive) {
                    cont.resume(location)
                }
            }
        }
        cont.invokeOnCancellation {
            runCatching { lm.removeUpdates(listener) }
        }
        runCatching {
            val req = LocationRequestCompat.Builder(500L)
                .setMaxUpdates(1)
                .setQuality(LocationRequestCompat.QUALITY_HIGH_ACCURACY)
                .build()
            LocationManagerCompat.requestLocationUpdates(
                lm,
                provider,
                req,
                listener,
                Looper.getMainLooper()
            )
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
