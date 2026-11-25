package com.example.data.network

import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.ResponseBody
import retrofit2.Retrofit
import retrofit2.http.GET
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

interface WikimediaCommonsApi {
    @GET("w/api.php")
    suspend fun geosearchImages(
        @Query("action") action: String = "query",
        @Query("generator") generator: String = "geosearch",
        @Query("ggsnamespace") ggsnamespace: Int = 6,
        @Query("ggscoord") coord: String,
        @Query("ggsradius") radiusMeters: Int = 1500,
        @Query("ggslimit") limit: Int = 25,
        @Query("prop") prop: String = "coordinates|imageinfo",
        @Query("iiprop") iiprop: String = "url|extmetadata|timestamp|mime",
        @Query("iiurlwidth") thumbWidth: Int = 1080,
        @Query("format") format: String = "json"
    ): ResponseBody

    @GET("w/api.php")
    suspend fun searchHistoricalImages(
        @Query("action") action: String = "query",
        @Query("generator") generator: String = "search",
        @Query("gsrnamespace") gsrnamespace: Int = 6,
        @Query("gsrsearch") query: String,
        @Query("gsrlimit") limit: Int = 16,
        @Query("prop") prop: String = "coordinates|imageinfo",
        @Query("iiprop") iiprop: String = "url|extmetadata|timestamp|mime",
        @Query("iiurlwidth") thumbWidth: Int = 1080,
        @Query("format") format: String = "json"
    ): ResponseBody
}

interface WikipediaGeoApi {
    @GET("w/api.php")
    suspend fun geosearchArticles(
        @Query("action") action: String = "query",
        @Query("generator") generator: String = "geosearch",
        @Query("ggscoord") coord: String,
        @Query("ggsradius") radiusMeters: Int = 2000,
        @Query("ggslimit") limit: Int = 20,
        @Query("prop") prop: String = "coordinates|pageimages|extracts|info",
        @Query("inprop") inprop: String = "url",
        @Query("piprop") piprop: String = "thumbnail",
        @Query("pithumbsize") thumbSize: Int = 1080,
        @Query("exintro") exintro: Int = 1,
        @Query("explaintext") explaintext: Int = 1,
        @Query("exsentences") exsentences: Int = 3,
        @Query("format") format: String = "json"
    ): ResponseBody
}

interface LibraryOfCongressApi {
    @GET("photos/")
    suspend fun searchPhotos(
        @Query("q") query: String,
        @Query("fo") format: String = "json",
        @Query("c") count: Int = 12
    ): ResponseBody
}

interface NominatimApi {
    @GET("reverse")
    suspend fun reverseGeocode(
        @Query("lat") lat: Double,
        @Query("lon") lon: Double,
        @Query("format") format: String = "jsonv2",
        @Query("addressdetails") addressDetails: Int = 1
    ): ResponseBody

    @GET("search")
    suspend fun searchPlaces(
        @Query("q") query: String,
        @Query("format") format: String = "jsonv2",
        @Query("limit") limit: Int = 6,
        @Query("addressdetails") addressDetails: Int = 1
    ): ResponseBody
}

object ArchiveNetworkClient {
    private val userAgentInterceptor = Interceptor { chain ->
        val request = chain.request().newBuilder()
            .header(
                "User-Agent",
                "FlashbackAR/1.0 (Android Temporal Historical Tour; open-archives-client)"
            )
            .header("Accept", "application/json")
            .build()
        chain.proceed(request)
    }

    val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .addInterceptor(userAgentInterceptor)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    val wikimediaCommonsApi: WikimediaCommonsApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://commons.wikimedia.org/")
            .client(okHttpClient)
            .build()
            .create(WikimediaCommonsApi::class.java)
    }

    val wikipediaGeoApi: WikipediaGeoApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://en.wikipedia.org/")
            .client(okHttpClient)
            .build()
            .create(WikipediaGeoApi::class.java)
    }

    val libraryOfCongressApi: LibraryOfCongressApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://www.loc.gov/")
            .client(okHttpClient)
            .build()
            .create(LibraryOfCongressApi::class.java)
    }

    val nominatimApi: NominatimApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://nominatim.openstreetmap.org/")
            .client(okHttpClient)
            .build()
            .create(NominatimApi::class.java)
    }
}
