package com.example.vwg_christmas_special.moves

import android.content.Context
import androidx.core.content.edit

internal fun validMoveIndex(stored: Int, count: Int): Int = if (stored in 0 until count) stored else 0

internal fun followingMoveIndex(index: Int, count: Int): Int = (index + 1) % count

/** Deterministic move order whose position survives app restarts. */
internal class MoveRotation(context: Context) {
    private val prefs = context.getSharedPreferences("christmas_moves", Context.MODE_PRIVATE)

    /** Returns the move that is due and stores the one after it. */
    fun takeNext(): Move {
        val moves = Move.entries
        val stored = try {
            prefs.getInt(NEXT_INDEX, 0)
        } catch (e: ClassCastException) {
            0
        }
        val index = validMoveIndex(stored, moves.size)
        prefs.edit { putInt(NEXT_INDEX, followingMoveIndex(index, moves.size)) }
        return moves[index]
    }

    private companion object {
        const val NEXT_INDEX = "next_move_index"
    }
}
