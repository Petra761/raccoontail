package app.raccoontail.backup

import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import app.raccoontail.data.backup.LastBackup
import app.raccoontail.design.theme.RaccoonTailTheme
import app.raccoontail.domain.backup.Backup
import app.raccoontail.domain.backup.Library
import app.raccoontail.domain.backup.MergeSummary
import java.time.LocalDate
import kotlin.time.Clock
import kotlin.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@Config(qualifiers = "es-w392dp-h850dp")
@RunWith(RobolectricTestRunner::class)
class BackupScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val done = mutableListOf<String>()

    @Test
    fun `sin respaldos lo dice y ofrece hacer uno`() {
        showScreen(BackupStatus(last = null))

        compose.onNodeWithText("Aún no hay ningún respaldo").assertExists()
        compose.onNodeWithText("Respaldar ahora").performClick()
        compose.onNodeWithText("Usar un respaldo").performClick()

        assertEquals(listOf("respaldar", "usar"), done)
    }

    @Test
    fun `dice que lleva el ultimo`() {
        showScreen(BackupStatus(LastBackup(Clock.System.now(), volumeCount = 42, seriesCount = 1)))

        compose.onNodeWithText("Último respaldo: ", substring = true).assertExists()
        compose.onNodeWithText("Lleva 42 tomos de 1 serie", substring = true).assertExists()
    }

    @Test
    fun `mientras guarda no se puede pedir otra cosa`() {
        showScreen(BackupStatus(last = null), BackupWork.SAVING)

        compose.onNodeWithText("Usar un respaldo").assertIsNotEnabled()
        compose.onNodeWithText("Guardando el respaldo…").assertDoesNotExist()
        // Solo lo dice si tarda.
        compose.mainClock.advanceTimeBy(1_500)
        compose.onNodeWithText("Guardando el respaldo…").assertIsNotEnabled()
    }

    @Test
    fun `antes de sumar dice que cambia y no menciona lo que no`() = confirm()

    @Test
    @Config(fontScale = 2f)
    fun `con la letra grande tambien`() = confirm()

    private fun confirm() {
        showDialog(BackupDialog.Confirm(backup, summary(volumes = 12, series = 3, updated = 1)))

        compose.onNodeWithText("Es del 20 de diciembre de 2026", substring = true).assertExists()
        compose.onNodeWithText("Se agregan 12 tomos de 3 series.").assertExists()
        compose.onNodeWithText("En 1 tomo sigues", substring = true).assertExists()
        compose.onNodeWithText("marcador", substring = true).assertDoesNotExist()
        compose.onNodeWithText("No se borra nada de lo que ya tienes.").assertExists()

        val settings = compose.onNodeWithText("Usar también sus ajustes")
        settings.performScrollTo().assertIsOn().performClick()
        settings.assertIsOff()
        compose.onNodeWithText("Sumar").performClick()

        assertEquals(listOf("sumar sin ajustes"), done)
    }

    @Test
    fun `si ya esta todo no ofrece sumar`() {
        showDialog(BackupDialog.Confirm(backup, summary().copy(changesNothing = true)))

        compose.onNodeWithText("Ya tienes todo lo de este respaldo").assertExists()
        compose.onNodeWithText("Sumar").assertDoesNotExist()
    }

    @Test
    fun `un archivo que no es un respaldo se puede cambiar por otro`() {
        showDialog(BackupDialog.NotABackup("vacaciones.zip"))

        compose.onNodeWithText("«vacaciones.zip» no lo hizo", substring = true).assertExists()
        compose.onNodeWithText("Elegir otro").performClick()

        assertEquals(listOf("elegir otro"), done)
    }

    @Test
    fun `el archivo se llama como la fecha`() {
        assertEquals("raccoontail-2026-01-05.zip", backupFileName(LocalDate.of(2026, 1, 5)))
    }

    private val backup =
        Backup(createdAt = Instant.parse("2026-12-20T12:00:00Z"), library = Library())

    private fun summary(volumes: Int = 0, series: Int = 0, updated: Int = 0) = MergeSummary(
        newVolumeCount = volumes,
        seriesOfNewVolumesCount = series,
        updatedVolumeCount = updated,
        newBookmarkCount = 0,
        changesNothing = false
    )

    private fun showScreen(status: BackupStatus, work: BackupWork? = null) = compose.setContent {
        RaccoonTailTheme {
            BackupContent(
                status = status,
                work = work,
                snackbar = SnackbarHostState(),
                onBack = {},
                onSave = { done += "respaldar" },
                onUse = { done += "usar" }
            )
        }
    }

    private fun showDialog(dialog: BackupDialog) = compose.setContent {
        RaccoonTailTheme {
            BackupDialogContent(
                dialog = dialog,
                onAdd = { _, withSettings ->
                    done += if (withSettings) "sumar" else "sumar sin ajustes"
                },
                onChooseOther = { done += "elegir otro" },
                onDismiss = { done += "cerrar" }
            )
        }
    }
}
