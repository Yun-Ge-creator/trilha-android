package dev.community.dionative.data.remote

import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Url

/**
 * Retrofit service for verified DIO endpoints discovered by the community via the
 * built-in API Inspector, plus dynamic URL methods for custom mapped endpoints.
 */
interface DioApiService {
    @GET
    suspend fun fetchRawJson(@Url fullUrl: String): Response<ResponseBody>

    @POST
    suspend fun postDynamic(@Url fullUrl: String): Response<ResponseBody>

    @PUT
    suspend fun putDynamic(@Url fullUrl: String): Response<ResponseBody>

    @PATCH
    suspend fun patchDynamic(@Url fullUrl: String): Response<ResponseBody>

    /**
     * Verified endpoint:
     * GET https://sms.dio.me/api/users/{userId}/unfinished-courses/
     */
    @GET("https://sms.dio.me/api/users/{userId}/unfinished-courses/")
    suspend fun fetchUnfinishedCourses(
        @Path("userId") userId: String
    ): Response<List<DioRealCourseSummaryDto>>

    /**
     * Verified endpoint:
     * GET https://sms.dio.me/api/tracks/{slug}/modules/
     */
    @GET("https://sms.dio.me/api/tracks/{slug}/modules/")
    suspend fun fetchTrackModules(@Path("slug") trackSlug: String): Response<List<DioRealModuleDto>>

    /**
     * Verified endpoint:
     * GET https://sms.dio.me/api/lessons/{lessonId}/contents/
     */
    @GET("https://sms.dio.me/api/lessons/{lessonId}/contents/")
    suspend fun fetchLessonContents(
        @Path("lessonId") lessonId: String
    ): Response<List<DioRealLessonDto>>
}
