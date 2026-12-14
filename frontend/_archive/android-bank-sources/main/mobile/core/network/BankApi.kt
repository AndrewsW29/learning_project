package com.bank.mobile.core.network

import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

/** Calls go through the API gateway (specs/002-banking-ui-design/contracts/endpoint-screen-map.md). */
interface BankApi {
    @GET("api/clientes") suspend fun clients(): List<ClientDto>
    @GET("api/clientes/") suspend fun clientByIdentificacion(@Query("identificacion") id: String): List<ClientDto>
    @GET("api/clientes/{id}") suspend fun client(@Path("id") id: Long): ClientDto
    @POST("api/clientes") suspend fun createClient(@Body c: ClientDto): ResponseDto
    @PUT("api/clientes/{id}") suspend fun updateClient(@Path("id") id: Long, @Body c: ClientDto): ResponseDto
    @DELETE("api/clientes/{id}") suspend fun deleteClient(@Path("id") id: Long): ResponseDto

    @GET("api/cuentas") suspend fun accounts(): List<AccountDto>
    @GET("api/cuentas/{id}") suspend fun account(@Path("id") id: Long): AccountDto
    @POST("api/cuentas") suspend fun createAccount(@Body a: AccountDto): ResponseDto
    @PUT("api/cuentas") suspend fun updateAccount(@Body a: AccountDto): ResponseDto
    @DELETE("api/cuentas") suspend fun deleteAccount(@Query("id") id: Long): ResponseDto

    @GET("api/movimientos") suspend fun movements(): List<MovementDto>
    @GET("api/movimientos/{id}") suspend fun movement(@Path("id") id: Long): MovementDto
    @POST("api/movimientos") suspend fun createMovement(@Body m: MovementDto): ResponseDto
    @GET("api/movimientos/reporte") suspend fun report(@Query("fechaInicio") from: String, @Query("fechaFin") to: String): List<MovementDto>
}
