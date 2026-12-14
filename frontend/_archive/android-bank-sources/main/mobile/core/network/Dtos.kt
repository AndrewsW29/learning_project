package com.bank.mobile.core.network

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// JSON shapes follow specs/002-banking-ui-design/data-model.md.
@Serializable data class PersonaDto(val nombre: String, val genero: String, val edad: Int, val identificacion: String, val direccion: String, val telefono: String)

@Serializable data class ClientDto(
    val id: Long? = null, val persona: PersonaDto,
    @SerialName("contraseña") val contrasena: String? = null, val estado: String = "true",
)

@Serializable data class AccountDto(
    val id: Long? = null,
    @SerialName("numero_cuenta") val numeroCuenta: String,
    @SerialName("tipo_cuenta") val tipoCuenta: String,
    @SerialName("saldo_inicial") val saldoInicial: Double,
    val estado: String = "true",
    @SerialName("identificacion_cliente") val identificacionCliente: String? = null,
)

@Serializable data class MovementDto(
    val id: Long? = null,
    @SerialName("tipo_movimiento") val tipoMovimiento: String,
    @SerialName("cuenta_receptora") val cuentaReceptora: String,
    @SerialName("tipo_cuenta_receptora") val tipoCuentaReceptora: String,
    val valor: Double,
    @SerialName("fecha_transferencia") val fechaTransferencia: String? = null,
)

@Serializable data class ResponseDto(val id: Long? = null, val mensaje: String? = null)
