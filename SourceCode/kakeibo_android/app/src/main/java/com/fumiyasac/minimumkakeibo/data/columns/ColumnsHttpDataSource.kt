package com.fumiyasac.minimumkakeibo.data.columns

import com.fumiyasac.minimumkakeibo.domain.columns.SavingColumn
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

/**
 * コラム API への**生の HTTP アクセスだけ**を担う DataSource。
 * Retrofit のビルド、HTTP の実行、JSON のデコードまでをここに閉じる。
 * 並び替えなどの表示ルールは上位の [ColumnsRepository] に委ねる。
 * 4 層 MVVM の最下層。
 *
 * - Android Emulator から kakeibo_backend に当てる既定ベースURLは `http://10.0.2.2:3000/`
 *   （Emulator から見た開発機。実機では開発機の LAN IP に変え、network_security_config にも同じ IP を加える）
 * - サーバーに接続できない場合は、`FallbackColumnsRepository` が予備の記事へ切り替える。
 *   待ち時間を抑えるため、接続と読み取りは各 3 秒、呼び出し全体は 5 秒で打ち切る。
 */
class ColumnsHttpDataSource(baseUrl: String = "http://10.0.2.2:3000/") {

    private val api: ColumnsApi

    init {
        val client = OkHttpClient.Builder()
            .connectTimeout(3, TimeUnit.SECONDS)
            .readTimeout(3, TimeUnit.SECONDS)
            .callTimeout(5, TimeUnit.SECONDS)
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
