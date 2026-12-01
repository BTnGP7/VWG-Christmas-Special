package com.example.vwg_christmas_special.moves

import android.content.Context
import androidx.core.content.edit
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MoveRotationInstrumentedTest {
    // Use the test APK's preferences, not the player's rotation position.
    private val context = InstrumentationRegistry.getInstrumentation().context
    private val prefs = context.getSharedPreferences("christmas_moves", Context.MODE_PRIVATE)

    @Before
    fun resetRotation() {
        prefs.edit { clear() }
    }

    @Test
    fun rotationFollowsFixedOrderAndRepeats() {
        val rotation = MoveRotation(context)
        val taken = List(7) { rotation.takeNext() }
        val order = listOf(Move.DECORATING, Move.ROCKING, Move.CALCULATING)
        assertEquals(order + order + order.first(), taken)
    }

    @Test
    fun reopenedRotationContinuesWhereItStopped() {
        val first = MoveRotation(context)
        assertEquals(Move.DECORATING, first.takeNext())
        assertEquals(Move.ROCKING, first.takeNext())
        assertEquals(Move.CALCULATING, MoveRotation(context).takeNext())
        assertEquals(Move.DECORATING, MoveRotation(context).takeNext())
    }

    @Test
    fun corruptStoredIndexFallsBackToFirstMove() {
        prefs.edit { putInt("next_move_index", 42) }
        assertEquals(Move.DECORATING, MoveRotation(context).takeNext())
        prefs.edit { putString("next_move_index", "two") }
        assertEquals(Move.DECORATING, MoveRotation(context).takeNext())
    }

    @Test
    fun everyMoveVideoResourceExistsInTheApp() {
        val resources = InstrumentationRegistry.getInstrumentation().targetContext.resources
        for (move in Move.entries) {
            resources.openRawResourceFd(move.videoRes).use {
                assertTrue("$move video is empty", it.length > 0)
            }
        }
    }
}
