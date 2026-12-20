package com.example.core.network

import okhttp3.ResponseBody
import retrofit2.http.Field
import retrofit2.http.FormUrlEncoded
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface PhotonApi {
    @GET("api")
    suspend fun search(
        @Query("q") query: String,
        @Query("lat") lat: Double? = null,
        @Query("lon") lon: Double? = null,
        @Query("limit") limit: Int = 10,
        @Query("lang") lang: String? = null,
        @Query("osm_tag") osmTag: String? = null
    ): ResponseBody

    @GET("reverse")
    suspend fun reverse(
        @Query("lat") lat: Double,
        @Query("lon") lon: Double,
        @Query("lang") lang: String? = null
    ): ResponseBody
}

interface NominatimApi {
    @GET("search")
    suspend fun search(
        @Query("q") query: String,
        @Query("format") format: String = "jsonv2",
        @Query("addressdetails") addressDetails: Int = 1,
        @Query("limit") limit: Int = 8,
        @Query("accept-language") acceptLanguage: String = "en"
    ): ResponseBody

    @GET("reverse")
    suspend fun reverse(
        @Query("lat") lat: Double,
        @Query("lon") lon: Double,
        @Query("format") format: String = "jsonv2",
        @Query("accept-language") acceptLanguage: String = "en"
    ): ResponseBody
}

interface ValhallaApi {
    @GET("route")
    suspend fun route(@Query("json") requestJson: String): ResponseBody
}

interface OsrmApi {
    @GET("{basePath}/route/v1/{profile}/{coordinates}")
    suspend fun route(
        @Path("basePath") basePath: String,
        @Path("profile") profile: String,
        @Path(value = "coordinates", encoded = true) coordinates: String,
        @Query("alternatives") alternatives: Boolean = true,
        @Query("steps") steps: Boolean = true,
        @Query("geometries") geometries: String = "geojson",
        @Query("overview") overview: String = "full"
    ): ResponseBody
}

interface OverpassApi {
    @FormUrlEncoded
    @POST("api/interpreter")
    suspend fun query(@Field("data") overpassQl: String): ResponseBody
}
