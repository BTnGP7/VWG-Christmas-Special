package com.example.vwg_christmas_special.cmusic

import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.Toast
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import com.example.vwg_christmas_special.R

/**
 * Hidden Christmas music behind a password: three attempts, then back to the main menu. The correct
 * password starts the complete hidden song, which plays without a time limit and is never looped.
 *
 * A new fragment instance, which is what reopening the feature creates, starts with all attempts
 * available. The password is never logged, kept in saved state or shown after it was accepted.
 */
class HiddenMusicFragment : MusicPlaybackFragment(
    R.layout.fragment_hidden_music, R.string.main_menu_music,
) {
    private var gate = PasswordGate()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Recreating the screen must not hand out fresh attempts.
        gate = PasswordGate(failedAttempts = savedInstanceState?.getInt(KEY_FAILED_ATTEMPTS) ?: 0)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(KEY_FAILED_ATTEMPTS, gate.failedAttempts)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        view.findViewById<View>(R.id.cmusic_password_submit).setOnClickListener { submitPassword() }
        view.findViewById<EditText>(R.id.cmusic_password_input).setOnEditorActionListener { _, actionId, event ->
            val enterPressed = event != null &&
                event.keyCode == KeyEvent.KEYCODE_ENTER && event.action == KeyEvent.ACTION_DOWN
            if (actionId == EditorInfo.IME_ACTION_DONE || enterPressed) {
                submitPassword()
                true
            } else {
                false
            }
        }
        // A session that survived recreation is about to be closed by the base class; never show the prompt again.
        if (playbackStarted) showPlayingState(view)
    }

    override fun onDestroyView() {
        view?.findViewById<EditText>(R.id.cmusic_password_input)?.text?.clear()
        super.onDestroyView()
    }

    private fun submitPassword() {
        val root = view ?: return
        if (playbackStarted) return
        val input = root.findViewById<EditText>(R.id.cmusic_password_input)
        when (gate.check(input.text)) {
            PasswordResult.ACCEPTED -> {
                input.text.clear()
                WindowCompat.getInsetsController(requireActivity().window, input)
                    .hide(WindowInsetsCompat.Type.ime())
                showPlayingState(root)
                beginPlayback(MusicCatalog.hiddenTrack)
            }

            PasswordResult.REJECTED -> {
                input.text.clear()
                root.findViewById<View>(R.id.cmusic_password_error).isVisible = true
                input.requestFocus()
            }

            PasswordResult.LOCKED_OUT -> {
                input.text.clear()
                Toast.makeText(
                    requireContext().applicationContext,
                    R.string.cmusic_password_locked,
                    Toast.LENGTH_SHORT,
                ).show()
                featureHost.returnToMainMenu()
            }
        }
    }

    private fun showPlayingState(root: View) {
        root.findViewById<View>(R.id.cmusic_password_group).isVisible = false
        root.findViewById<View>(R.id.cmusic_hidden_playing_group).isVisible = true
        // The complete song must not be cut off by the screen timeout; the password prompt may time out.
        root.keepScreenOn = true
    }

    private companion object {
        const val KEY_FAILED_ATTEMPTS = "failedAttempts"
    }
}
