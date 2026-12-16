package com.fumiyasac.minimumkakeibo.data.columns

import com.fumiyasac.minimumkakeibo.domain.columns.SavingColumn
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

/**
 * コラム API への**生の HTTP アクセスだけ**を担う DataSource。
 * Retrofit のビルド、HTTP の実行、JSON のデコードまでをここに閉じる。
 * 並び替えなどの表示ルールは上位の [ColumnsRepository] に委ねる。
 * 4 層 MVVM の最下層。
 *
 * - Android Emulator から kakeibo_backend に当てる既定ベースURLは `http://10.0.2.2:3000/`
 *   （Emulator 側から見た開発機の loopback。実機は LAN IP に差し替える）
 */
class ColumnsHttpDataSource(baseUrl: String = "http://10.0.2.2:3000/") {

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

    suspend fun fetchAll(): List<SavingColumn> = api.fetchColumns()

    suspend fun fetchOne(id: String): SavingColumn = api.fetchColumn(id)
}
