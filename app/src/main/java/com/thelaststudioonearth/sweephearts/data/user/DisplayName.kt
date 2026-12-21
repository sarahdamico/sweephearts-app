package com.thelaststudioonearth.sweephearts.data.user

/** The rules for the name a person goes by in their households. */
object DisplayName {
    const val MAX_LENGTH = 40

    sealed interface Validation {
        data class Valid(val name: String) : Validation
        data object Empty : Validation
        data object TooLong : Validation
    }

    /** Checks [input] after trimming surrounding spaces, which are never part of a name. */
    fun validate(input: String): Validation {
        val trimmed = input.trim()
        return when {
            trimmed.isEmpty() -> Validation.Empty
            trimmed.length > MAX_LENGTH -> Validation.TooLong
            else -> Validation.Valid(trimmed)
        }
    }
}
