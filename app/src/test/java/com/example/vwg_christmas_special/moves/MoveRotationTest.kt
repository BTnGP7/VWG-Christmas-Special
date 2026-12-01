package com.example.vwg_christmas_special.moves

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MoveRotationTest {
    @Test
    fun followingIndexCyclesThroughAllMovesInOrder() {
        val count = 3
        val sequence = generateSequence(0) { followingMoveIndex(it, count) }.take(7).toList()
        assertEquals(listOf(0, 1, 2, 0, 1, 2, 0), sequence)
    }

    @Test
    fun invalidStoredIndexStartsTheRotationAtTheFirstMove() {
        assertEquals(0, validMoveIndex(-1, 3))
        assertEquals(0, validMoveIndex(3, 3))
        assertEquals(0, validMoveIndex(Int.MAX_VALUE, 3))
        assertEquals(2, validMoveIndex(2, 3))
    }

    @Test
    fun allThreeVideosExistAsResources() {
        // Gradle runs unit tests with the app module as working directory.
        listOf(
            "moves_pepper_decorating",
            "moves_pepper_rocking_into_sleep",
            "moves_pepper_calculating",
        ).forEach { name ->
            val video = File("src/main/res/raw/$name.mp4")
            assertTrue("$video is missing", video.isFile && video.length() > 0)
        }
    }
}
