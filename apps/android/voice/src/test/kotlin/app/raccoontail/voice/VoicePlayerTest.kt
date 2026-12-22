package app.raccoontail.voice

import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class VoicePlayerTest {
    private val received = mutableListOf<String>()

    private val player =
        VoicePlayer(
            object : VoiceCommands {
                override fun play() = received("play")

                override fun pause() = received("pause")

                override fun previousSentence() = received("previous")

                override fun nextSentence() = received("next")

                override fun setSpeed(speed: Float) = received("speed $speed")

                override fun stop() = received("stop")

                private fun received(command: String) {
                    received += command
                }
            }
        )

    @Test
    fun `los botones anterior y siguiente saltan de frase`() {
        player.playback = playing()

        player.seekToNext()
        player.seekToPrevious()

        assertEquals(listOf("next", "previous"), received)
    }

    @Test
    fun `pasa las demas ordenes`() {
        player.playback = playing()

        player.pause()
        player.setPlaybackSpeed(1.5f)
        player.stop()

        assertEquals(listOf("pause", "speed 1.5", "stop"), received)
    }

    @Test
    fun `muestra el capitulo nuevo sin tocar nada mas`() {
        player.playback = playing("Capítulo 1")

        player.playback = playing("Capítulo 2")

        assertEquals("Capítulo 2", player.mediaMetadata.title)
        assertTrue(player.isPlaying)
    }

    @Test
    fun `mientras se prepara aparece cargando y detenida queda vacia`() {
        player.playback = playing().copy(loading = true)
        assertEquals(Player.STATE_BUFFERING, player.playbackState)

        player.playback = VoicePlayback()
        assertEquals(Player.STATE_IDLE, player.playbackState)
        assertFalse(player.playWhenReady)
        assertEquals(0, player.mediaItemCount)
    }

    private fun playing(chapter: String = "Capítulo 1") = VoicePlayback(
        bookUri = "content://libro",
        metadata = MediaMetadata.Builder().setTitle(chapter).build(),
        playing = true
    )
}
