package entity

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class FacultyTest {
    fun resetActionPointsSetActionPoints() {
        val faculty = Faculty("Informatik")

        faculty.actionPoints = 0
        faculty.resetActionPoints()

        assertEquals(2, faculty.actionPoints)

    }
}