package com.thelaststudioonearth.sweephearts.data.model

import com.google.firebase.firestore.PropertyName
import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.format.DateTimeFormatter

enum class FrequencyType(val displayName: String) {
    ONE_TIME("One-time task"),
    EVERY_X_DAYS("Every X days"),
    DAYS_OF_WEEK("Day(s) of the week"),
    DAY_OF_MONTH("Day of the month"),
    SPECIFIC_DATE("Specific date");

    companion object {
        fun fromDisplayName(name: String): FrequencyType {
            return entries.find { 
                it.displayName.equals(name, ignoreCase = true) || it.name.equals(name, ignoreCase = true) 
            } ?: ONE_TIME
        }
    }
}

@Serializable
data class Chore(
    val id: String = "",
    val title: String = "",
    val roomId: String = "",
    val roomName: String = "",
    val frequencyType: String = FrequencyType.ONE_TIME.displayName,
    val frequencyDetails: String = "",
    val dueDate: String = try {
        LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)
    } catch (e: Exception) {
        ""
    },
    @get:PropertyName("isCompleted")
    @field:PropertyName("isCompleted")
    val isCompleted: Boolean = false,
    @get:PropertyName("isArchived")
    @field:PropertyName("isArchived")
    val isArchived: Boolean = false,
    val completedAt: Long = 0L,
    val assignedTo: String = "",
    @get:PropertyName("isTemplate")
    @field:PropertyName("isTemplate")
    val isTemplate: Boolean = false
)
