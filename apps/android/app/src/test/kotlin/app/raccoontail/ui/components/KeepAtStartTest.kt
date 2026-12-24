package app.raccoontail.ui.components

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class KeepAtStartTest {
    @get:Rule
    val compose = createComposeRule()

    private val list = LazyListState()
    private var names by mutableStateOf(listOf("A", "B", "C", "D", "E", "F"))

    @Test
    fun `una lista que esta al principio muestra lo que entra delante`() {
        showList()

        names = listOf("Nueva") + names
        compose.waitForIdle()

        assertEquals("Nueva", firstVisible())
    }

    @Test
    fun `una lista que esta al principio muestra lo que pasa a ser primero`() {
        showList()

        names = listOf("B", "A", "C", "D", "E", "F")
        compose.waitForIdle()

        assertEquals("B", firstVisible())
    }

    @Test
    fun `una lista a medio recorrer no se mueve`() {
        showList()
        compose.runOnIdle { list.requestScrollToItem(2) }
        compose.waitForIdle()

        names = listOf("Nueva") + names
        compose.waitForIdle()

        assertEquals("C", firstVisible())
    }

    /** Se ven dos elementos a la vez. */
    private fun showList() {
        compose.setContent {
            // Como en la app: la lista recibe los datos ya leídos y no los lee por su cuenta.
            val current = names
            KeepAtStart(list, current.first())
            LazyColumn(Modifier.size(100.dp), state = list) {
                items(current, key = { it }) { Text(it, Modifier.height(50.dp)) }
            }
        }
        compose.waitForIdle()
    }

    private fun firstVisible() = list.layoutInfo.visibleItemsInfo.first().key
}
