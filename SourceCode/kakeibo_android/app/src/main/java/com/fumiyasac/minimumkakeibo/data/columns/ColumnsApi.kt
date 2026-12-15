package com.fumiyasac.minimumkakeibo.data

import com.fumiyasac.minimumkakeibo.domain.SavingColumn
import retrofit2.http.GET
import retrofit2.http.Path

/**
 * ミニコラム配信API（kakeibo_backend）の Retrofit インターフェース。
 */
interface ColumnsApi {
    @GET("columns")
    suspend fun fetchColumns(): List<SavingColumn>

    @GET("columns/{id}")
    suspend fun fetchColumn(@Path("id") id: String): SavingColumn
}
