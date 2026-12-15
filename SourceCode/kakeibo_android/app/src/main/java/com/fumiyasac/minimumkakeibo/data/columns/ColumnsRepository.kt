package com.fumiyasac.minimumkakeibo.data.columns

import com.fumiyasac.minimumkakeibo.domain.columns.SavingColumn
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

interface ColumnsRepository {
    suspend fun fetchColumns(): List<SavingColumn>
    suspend fun fetchColumn(id: String): SavingColumn
}

/**
 * Retrofit 実装。
 * - Android Emulator から kakeibo_backend に当てる既定ベースURLは `http://10.0.2.2:3000/`
 *   （Emulator 側から見た開発機の loopback。実機は LAN IP に差し替える）
 */
class RetrofitColumnsRepository(
    baseUrl: String = "http://10.0.2.2:3000/"
) : ColumnsRepository {

    private val api: ColumnsApi

    init {
        val client = OkHttpClient.Builder()
            .addInterceptor(HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BASIC
            })
            .build()
        val json = Json { ignoreUnknownKeys = true }
        val retrofit = Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
        api = retrofit.create(ColumnsApi::class.java)
    }

    override suspend fun fetchColumns(): List<SavingColumn> = api.fetchColumns()

    override suspend fun fetchColumn(id: String): SavingColumn = api.fetchColumn(id)
}

/** Retrofit が投げる HttpException を薄くラップするためのヘルパ。 */
fun Throwable.toColumnsErrorMessage(): String = when {
    this is HttpException && code() == 404 -> "記事が見つかりませんでした。"
    this is HttpException -> "APIがエラーを返しました（HTTP ${code()}）。"
    else -> "通信に失敗しました。接続先を確認してください。"
}
