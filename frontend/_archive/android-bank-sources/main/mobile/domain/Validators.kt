package com.bank.mobile.domain

/** Rules from specs/002-banking-ui-design/data-model.md. Each returns an error message or null when valid. */
object Validators {
    private fun length(v: String, min: Int, max: Int, what: String) =
        if (v.trim().length !in min..max) "$what debe tener entre $min y $max caracteres." else null

    private fun oneOf(v: String, options: List<String>, what: String) =
        if (v !in options) "$what debe ser ${options.joinToString(" o ")}." else null

    fun clientNombre(v: String) = length(v, 2, 16, "El nombre")                       // Client.persona.nombre
    fun clientGenero(v: String) = length(v, 2, 16, "El género") ?: oneOf(v, listOf("Masculino", "Femenino"), "El género")
    fun clientEdad(v: String) = if (v.toIntOrNull() == null) "La edad debe ser un número entero." else null
    fun clientIdentificacion(v: String) = length(v, 2, 15, "La identificación")
    fun clientDireccion(v: String) = length(v, 2, 100, "La dirección")
    fun clientTelefono(v: String) = length(v, 2, 16, "El teléfono")
    fun clientPassword(v: String) = length(v, 2, 16, "La contraseña")
    fun accountNumero(v: String) = length(v, 2, 20, "El número de cuenta")
    fun accountTipo(v: String) = length(v, 2, 20, "El tipo de cuenta") ?: oneOf(v, listOf("Ahorro", "Corriente"), "El tipo de cuenta")
    fun amount(v: String) = if (v.replace(',', '.').toDoubleOrNull() == null) "Ingrese un valor numérico." else null
    fun movementTipo(v: String) = oneOf(v, listOf("Transferencia", "Deposito"), "El tipo de movimiento")
    fun receptora(v: String) = length(v, 2, 50, "La cuenta receptora")
}
