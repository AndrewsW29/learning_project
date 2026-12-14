package com.bank.mobile.domain

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ValidatorsTest {
    @Test fun nombreBounds() {
        assertNotNull(Validators.clientNombre("J")); assertNull(Validators.clientNombre("Jo"))
        assertNull(Validators.clientNombre("a".repeat(16))); assertNotNull(Validators.clientNombre("a".repeat(17)))
    }
    @Test fun generoEnum() { assertNull(Validators.clientGenero("Masculino")); assertNotNull(Validators.clientGenero("Otro")) }
    @Test fun edadInteger() { assertNull(Validators.clientEdad("32")); assertNotNull(Validators.clientEdad("3x")) }
    @Test fun identificacionBounds() { assertNotNull(Validators.clientIdentificacion("1")); assertNull(Validators.clientIdentificacion("1".repeat(15))); assertNotNull(Validators.clientIdentificacion("1".repeat(16))) }
    @Test fun direccionBounds() { assertNull(Validators.clientDireccion("ab")); assertNotNull(Validators.clientDireccion("a".repeat(101))) }
    @Test fun passwordBounds() { assertNotNull(Validators.clientPassword("a")); assertNull(Validators.clientPassword("ab")) }
    @Test fun cuentaBounds() { assertNull(Validators.accountNumero("478758")); assertNotNull(Validators.accountNumero("a".repeat(21))) }
    @Test fun tipoCuentaEnum() { assertNull(Validators.accountTipo("Ahorro")); assertNotNull(Validators.accountTipo("Otra")) }
    @Test fun amountNumeric() { assertNull(Validators.amount("575,00")); assertNotNull(Validators.amount("abc")) }
    @Test fun movementEnum() { assertNull(Validators.movementTipo("Deposito")); assertNotNull(Validators.movementTipo("Retiro")) }
}
