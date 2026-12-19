package com.gym.app.features.profile

import kotlin.math.roundToInt

/** Stored values stay metric; this only changes what a person sees and types. */
enum class UnitSystem(val code: String, val title: String) {
    METRIC("metric", "Metric (kg, cm)"),
    IMPERIAL("imperial", "Imperial (lb, in)"),
    ;

    fun formatWeight(kg: Double): String = if (this == IMPERIAL) "${number(kgToLb(kg))} lb" else "${number(kg)} kg"

    fun formatHeight(cm: Double): String {
        if (this == METRIC) return "${number(cm)} cm"
        val total = (cm / CM_PER_INCH).roundToInt()
        return "${total / INCHES_PER_FOOT} ft ${total % INCHES_PER_FOOT} in"
    }

    companion object {
        private const val KG_PER_LB = 0.45359237
        private const val CM_PER_INCH = 2.54
        private const val INCHES_PER_FOOT = 12
        private const val TENTH = 10.0

        /** 178.0 shows as 178 and 84.7 stays 84.7, like the web app. */
        private fun number(value: Double) =
            if (value == value.roundToInt().toDouble()) "${value.roundToInt()}" else "$value"

        private fun round1(value: Double) = (value * TENTH).roundToInt() / TENTH

        fun kgToLb(kg: Double) = round1(kg / KG_PER_LB)

        fun lbToKg(lb: Double) = round1(lb * KG_PER_LB)

        fun cmToInches(cm: Double) = round1(cm / CM_PER_INCH)

        fun inchesToCm(inches: Double) = round1(inches * CM_PER_INCH)

        fun fromCode(code: String?) = entries.firstOrNull { it.code == code } ?: METRIC
    }
}
