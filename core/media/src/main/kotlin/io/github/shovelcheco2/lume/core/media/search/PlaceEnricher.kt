package io.github.shovelcheco2.lume.core.media.search

import android.content.Context
import android.location.Address
import android.location.Geocoder
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.shovelcheco2.lume.core.database.dao.SearchDao
import io.github.shovelcheco2.lume.core.database.model.GeoCacheEntity
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import javax.inject.Inject
import kotlin.coroutines.resume

/**
 * Adds neighborhood and town names from the platform geocoder on top of the bundled city table. Offline-first: the
 * city table already named every place, this only adds detail, one request per ~1 km cell, cached for good. Devices
 * without a geocoder backend, or offline, simply keep the city names.
 */
class PlaceEnricher @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val dao: SearchDao,
) {
    /** Returns cells resolved. Stops at the first failure (usually no network); the rest waits for the next run. */
    suspend fun run(limit: Int = 80): Int {
        if (!Geocoder.isPresent()) return 0
        val known = dao.geoCache().mapTo(HashSet()) { it.cell }
        val cells = dao.geoCells().filter { it.key !in known }.take(limit)
        if (cells.isEmpty()) return 0
        val geocoder = Geocoder(context, Locale.getDefault())
        val done = ArrayList<GeoCacheEntity>()
        for (cell in cells) {
            val result = withTimeoutOrNull(TIMEOUT_MS) { lookup(geocoder, cell.lat / 100.0, cell.lon / 100.0) } ?: break
            val address = result.getOrNull() ?: break
            done += GeoCacheEntity(
                cell = cell.key,
                subLocality = address.firstOrNull()?.subLocality,
                locality = address.firstOrNull()?.locality ?: address.firstOrNull()?.subAdminArea,
                adminArea = address.firstOrNull()?.adminArea,
                fetchedAt = System.currentTimeMillis(),
            )
        }
        if (done.isNotEmpty()) dao.upsertGeo(done)
        return done.size
    }

    private suspend fun lookup(geocoder: Geocoder, lat: Double, lon: Double): Result<List<Address>> =
        suspendCancellableCoroutine { cont ->
            geocoder.getFromLocation(
                lat,
                lon,
                1,
                object : Geocoder.GeocodeListener {
                    override fun onGeocode(addresses: MutableList<Address>) {
                        if (cont.isActive) cont.resume(Result.success(addresses))
                    }

                    override fun onError(errorMessage: String?) {
                        if (cont.isActive) cont.resume(Result.failure(IllegalStateException(errorMessage)))
                    }
                },
            )
        }

    private companion object {
        const val TIMEOUT_MS = 10_000L
    }
}
