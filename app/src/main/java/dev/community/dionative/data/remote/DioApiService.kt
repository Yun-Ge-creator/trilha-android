package dev.community.dionative.data.remote

import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Url

/**
 * Retrofit service for verified DIO endpoints discovered by the community via the
 * built-in API Inspector, plus dynamic URL fetching for custom mapped endpoints.
 */
interface DioApiService {
    @GET
    suspend fun fetchRawJson(@Url fullUrl: String): Response<ResponseBody>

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
