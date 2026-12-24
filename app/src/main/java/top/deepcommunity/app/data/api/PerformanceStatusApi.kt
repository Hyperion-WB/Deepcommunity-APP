package top.deepcommunity.app.data.api

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.util.concurrent.TimeUnit
import javax.inject.Singleton
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import okhttp3.Authenticator
import okhttp3.CookieJar
import okhttp3.OkHttpClient
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.http.GET
import retrofit2.http.Headers

@Serializable
data class PerformanceStatusPayload(
    val level: String? = null,
    val revision: String? = null,
    @SerialName("changed_at") val changedAt: Long? = null,
    val fresh: Boolean = false,
)

/** Public advisory status only; never attach an account token or Cookie. */
interface PerformanceStatusApi {
    @Headers("Accept: application/json", "Cache-Control: no-store")
    @GET("api/performance/status")
    suspend fun status(): Response<PerformanceStatusPayload>
}

@Module
@InstallIn(SingletonComponent::class)
object PerformanceStatusNetworkModule {
    @Provides
    @Singleton
    fun providePerformanceStatusApi(retrofit: Retrofit, client: OkHttpClient): PerformanceStatusApi {
        val publicClient = client.newBuilder()
            .apply { interceptors().clear(); networkInterceptors().clear() }
            .authenticator(Authenticator.NONE)
            .proxyAuthenticator(Authenticator.NONE)
            .cookieJar(CookieJar.NO_COOKIES)
            .cache(null)
            .followRedirects(false)
            .followSslRedirects(false)
            .retryOnConnectionFailure(false)
            .callTimeout(5, TimeUnit.SECONDS)
            .build()
        return retrofit.newBuilder().client(publicClient).build().create(PerformanceStatusApi::class.java)
    }
}
