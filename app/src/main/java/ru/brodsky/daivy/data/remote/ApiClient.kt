package ru.brodsky.daivy.data.remote

import com.google.gson.Gson
import okhttp3.OkHttpClient
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import ru.brodsky.daivy.domain.model.Role
import ru.brodsky.daivy.domain.model.User
import java.io.IOException
import java.util.concurrent.TimeUnit

/** Ошибка, понятная пользователю (текст уже на русском). */
open class AppException(message: String, val code: Int = 0) : Exception(message)

/** Сервер недоступен (нет сети или сервер не запущен). */
class OfflineException(detail: String = "") : AppException("Нет связи с сервером. Проверьте, что сервер запущен$detail")

object ApiClient {
    private val gson = Gson()

    /** Создаёт Retrofit-клиент. Токен добавляется к каждому запросу в заголовок Authorization. */
    fun create(baseUrl: String, tokenProvider: () -> String?): DaivyApi {
        val client = OkHttpClient.Builder()
            .connectTimeout(4, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val token = tokenProvider()
                val request = if (token != null) {
                    chain.request().newBuilder().header("Authorization", "Bearer $token").build()
                } else chain.request()
                chain.proceed(request)
            }
            .build()
        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(DaivyApi::class.java)
    }

    /** Выполняет запрос и превращает сетевые/HTTP-ошибки в [AppException]. */
    suspend fun <T> call(block: suspend () -> T): T = try {
        block()
    } catch (e: HttpException) {
        val text = runCatching {
            gson.fromJson(e.response()?.errorBody()?.string(), ErrorResponse::class.java)?.error
        }.getOrNull()
        throw AppException(text ?: "Ошибка сервера (${e.code()})", e.code())
    } catch (e: IOException) {
        android.util.Log.w("Daivy", "Сервер недоступен", e)
        throw OfflineException(" (${e.javaClass.simpleName}: ${e.message})")
    }
}

fun UserDto.toDomain() = User(
    id = id,
    login = login,
    displayName = displayName,
    role = if (role == "ADMIN") Role.ADMIN else Role.USER,
    isBlocked = isBlocked
)
