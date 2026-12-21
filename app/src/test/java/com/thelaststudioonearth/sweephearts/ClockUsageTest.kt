package com.thelaststudioonearth.sweephearts

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Code must read dates and times from the AppContainer's clock, so tests can control "today".
 * This fails the build when app code asks the system clock directly.
 */
class ClockUsageTest {

    private val directClockCall = Regex(
        """\b(LocalDate|LocalDateTime|LocalTime|ZonedDateTime|OffsetDateTime|Instant|Timestamp)\.now\(\s*\)""" +
            """|System\.currentTimeMillis\(\)"""
    )

    @Test
    fun appCodeNeverReadsTheSystemClockDirectly() {
        // Gradle runs unit tests from the module directory, so this is app/src/main/java.
        val sourceRoot = File("src/main/java")
        assertTrue("Expected sources at ${sourceRoot.absolutePath}", sourceRoot.isDirectory)

        val violations = sourceRoot.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .flatMap { file ->
                file.readLines().mapIndexedNotNull { index, line ->
                    if (directClockCall.containsMatchIn(line)) "${file.relativeTo(sourceRoot)}:${index + 1}: ${line.trim()}" else null
                }
            }
            .toList()

        assertTrue(
            "Read time from AppContainer.clock instead of the system clock:\n" + violations.joinToString("\n"),
            violations.isEmpty(),
        )
    }
}
