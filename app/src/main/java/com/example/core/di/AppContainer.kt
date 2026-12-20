package com.example.core.di

import android.content.Context
import com.example.core.database.JavigationDatabase
import com.example.core.explore.ExploreRepository
import com.example.core.location.LocationTracker
import com.example.core.network.NetworkClient
import com.example.core.network.NominatimApi
import com.example.core.network.OsrmApi
import com.example.core.network.OverpassApi
import com.example.core.network.PhotonApi
import com.example.core.network.ValhallaApi
import com.example.core.offline.OfflineMapManager
import com.example.core.repository.SavedPlacesRepository
import com.example.core.routing.RoutingRepository
import com.example.core.search.SearchRepository
import com.example.core.settings.SettingsRepository
import com.example.core.voice.VoiceNavigator
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    val database: JavigationDatabase = JavigationDatabase.getInstance(appContext)
    val settingsRepository: SettingsRepository = SettingsRepository(appContext)
    val locationTracker: LocationTracker = LocationTracker(appContext)
    val voiceNavigator: VoiceNavigator = VoiceNavigator(appContext)
    val offlineMapManager: OfflineMapManager = OfflineMapManager(appContext, database.offlineRegionDao())

    private val okHttpClient = NetworkClient.createOkHttpClient()
    private fun buildRetrofit(baseUrl: String): Retrofit =
        Retrofit.Builder().baseUrl(baseUrl).client(okHttpClient).addConverterFactory(MoshiConverterFactory.create()).build()

    private val photonApi: PhotonApi = buildRetrofit("https://photon.komoot.io/").create(PhotonApi::class.java)
    private val nominatimApi: NominatimApi = buildRetrofit("https://nominatim.openstreetmap.org/").create(NominatimApi::class.java)
    private val valhallaApi: ValhallaApi = buildRetrofit("https://valhalla1.openstreetmap.de/").create(ValhallaApi::class.java)
    private val osrmApi: OsrmApi = buildRetrofit("https://routing.openstreetmap.de/").create(OsrmApi::class.java)
    private val overpassApi: OverpassApi = buildRetrofit("https://overpass-api.de/").create(OverpassApi::class.java)

    val searchRepository = SearchRepository(photonApi, nominatimApi, database.recentSearchDao(), database.savedPlaceDao())
    val exploreRepository = ExploreRepository(overpassApi, photonApi)
    val routingRepository = RoutingRepository(valhallaApi, osrmApi, database.cachedRouteDao())
    val savedPlacesRepository = SavedPlacesRepository(database.savedPlaceDao(), database.placeCollectionDao())
}
