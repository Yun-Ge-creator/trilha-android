package dev.community.dionative.data.remote

import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Url

/**
 * Dynamic Retrofit service for consuming real DIO endpoints once mapped via the built-in
 * API Inspector. No undocumented endpoint paths are hardcoded or guessed here.
 */
interface DioApiService {
    @GET
    suspend fun fetchRawJson(@Url fullUrl: String): Response<ResponseBody>
}
