package dev.community.dionative.data.remote

import dev.community.dionative.core.util.UserAgentSanitizer
import dev.community.dionative.data.local.SessionStorage
import okhttp3.Interceptor
import okhttp3.Response

/**
 * Injects securely stored DIO session cookies and optional Bearer JWT token into
 * outgoing OkHttp/Retrofit requests.
 */
class AuthInterceptor(
    private val sessionStorage: SessionStorage
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val session = sessionStorage.currentSession()
        val requestBuilder = chain.request().newBuilder()
            .header("Accept", "application/json, text/plain, */*")
            .header("User-Agent", UserAgentSanitizer.sanitize(null))

        if (session.cookies.isNotBlank()) {
            requestBuilder.header("Cookie", session.cookies)
        }
        if (session.bearerToken.isNotBlank()) {
            requestBuilder.header("Authorization", "Bearer ${session.bearerToken}")
        }

        return chain.proceed(requestBuilder.build())
    }
}
