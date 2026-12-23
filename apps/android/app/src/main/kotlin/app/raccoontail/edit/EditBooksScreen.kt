package app.raccoontail.edit

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.raccoontail.R
import app.raccoontail.domain.PendingBook
import app.raccoontail.domain.SeriesKind
import app.raccoontail.ui.components.BackTopBar
import app.raccoontail.ui.components.FileName
import app.raccoontail.ui.currentLocale
import app.raccoontail.ui.kindName
import app.raccoontail.ui.theme.RaccoonTailTheme

/** El manga llega después: por ahora solo se abren EPUB. */
private val Kinds = listOf(SeriesKind.LIGHT_NOVEL, SeriesKind.OTHER)

/** Conserva lo escrito al girar el celular. */
private val BookFormSaver =
    listSaver<BookForm, String>(
        save = { listOf(it.title, it.kind.name, it.author, it.volume) },
        restore = { (title, kind, author, volume) ->
            BookForm(title, SeriesKind.valueOf(kind), author, volume)
        }
    )

/**
 * Completar datos (V16): corrige lo que la app propuso para un libro o para todo un grupo.
 * En un grupo, cada archivo conserva su tomo.
 */
@Composable
fun EditBooksScreen(
    fileIds: List<Long>,
    onClose: () -> Unit,
    viewModel: EditBooksViewModel =
        hiltViewModel<EditBooksViewModel, EditBooksViewModel.Factory> { it.create(fileIds) }
) {
    val books by viewModel.books.collectAsStateWithLifecycle()

    // Se aprobaron o se borraron mientras la app estaba cerrada.
    LaunchedEffect(books) { if (books?.isEmpty() == true) onClose() }

    EditBooksContent(
        books = books.orEmpty(),
        onClose = onClose,
        onSave = { form -> viewModel.save(form, onSaved = onClose) }
    )
}

@Composable
private fun EditBooksContent(
    books: List<PendingBook>,
    onClose: () -> Unit,
    onSave: (BookForm) -> Unit
) {
    Scaffold(
        topBar = { BackTopBar(stringResource(R.string.edit_title), onClose) }
    ) { innerPadding ->
        if (books.isEmpty()) return@Scaffold
        val locale = currentLocale()
        var form by rememberSaveable(stateSaver = BookFormSaver) {
            mutableStateOf(bookForm(books, locale))
        }
        Column(
            modifier =
                Modifier
                    .padding(innerPadding)
                    // El teclado no tapa el botón de guardar.
                    .consumeWindowInsets(innerPadding)
                    .imePadding()
                    .fillMaxSize()
        ) {
            Column(
                modifier =
                    Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                EditedFiles(books)
                TitleField(form, onChange = { form = it })
                KindField(form, onChange = { form = it })
                AuthorField(form, onChange = { form = it })
                if (books.size == 1) VolumeField(form, onChange = { form = it })
                Text(
                    text = stringResource(R.string.edit_help),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Button(
                onClick = { onSave(form) },
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                enabled = form.canSave
            ) {
                Text(stringResource(R.string.edit_save))
            }
        }
    }
}

/** Recuerda qué se está corrigiendo. */
@Composable
private fun EditedFiles(books: List<PendingBook>) {
    val single = books.singleOrNull()
    if (single != null) {
        FileName(single.fileName)
    } else {
        Text(pluralStringResource(R.plurals.edit_several_files, books.size, books.size))
    }
}

@Composable
private fun TitleField(form: BookForm, onChange: (BookForm) -> Unit) {
    OutlinedTextField(
        value = form.title,
        onValueChange = { onChange(form.copy(title = it)) },
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.edit_book_title)) },
        supportingText =
            if (form.hasTitle) {
                null
            } else {
                { Text(stringResource(R.string.edit_title_missing)) }
            },
        isError = !form.hasTitle,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
    )
}

@Composable
private fun KindField(form: BookForm, onChange: (BookForm) -> Unit) {
    Column {
        Text(stringResource(R.string.edit_kind), style = MaterialTheme.typography.bodyMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (kind in Kinds) {
                FilterChip(
                    selected = form.kind == kind,
                    onClick = { onChange(form.copy(kind = kind)) },
                    label = { Text(kindName(kind)) }
                )
            }
        }
    }
}

@Composable
private fun AuthorField(form: BookForm, onChange: (BookForm) -> Unit) {
    OutlinedTextField(
        value = form.author,
        onValueChange = { onChange(form.copy(author = it)) },
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.edit_author)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words)
    )
}

/** Se corrige con dos toques o escribiéndolo, por los tomos intermedios como el 4.5. */
@Composable
private fun VolumeField(form: BookForm, onChange: (BookForm) -> Unit) {
    val locale = currentLocale()
    OutlinedTextField(
        value = form.volume,
        onValueChange = { onChange(form.copy(volume = it)) },
        modifier = Modifier.fillMaxWidth(),
        textStyle = MaterialTheme.typography.bodyLarge.copy(textAlign = TextAlign.Center),
        label = { Text(stringResource(R.string.edit_volume)) },
        leadingIcon = {
            IconButton(onClick = { onChange(form.moveVolume(-1, locale)) }) {
                Icon(
                    painter = painterResource(R.drawable.ic_remove),
                    contentDescription = stringResource(R.string.edit_volume_previous)
                )
            }
        },
        trailingIcon = {
            IconButton(onClick = { onChange(form.moveVolume(1, locale)) }) {
                Icon(
                    painter = painterResource(R.drawable.ic_add),
                    contentDescription = stringResource(R.string.edit_volume_next)
                )
            }
        },
        supportingText = {
            Text(
                stringResource(
                    if (form.volumeIsValid) {
                        R.string.edit_volume_help
                    } else {
                        R.string.edit_volume_wrong
                    }
                )
            )
        },
        isError = !form.volumeIsValid,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
    )
}

@Preview(name = "Claro", locale = "es")
@Preview(name = "Oscuro", locale = "es", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun EditBooksPreview() {
    RaccoonTailTheme {
        EditBooksContent(
            books =
                listOf(
                    PendingBook(
                        fileId = 1,
                        uri = "",
                        fileName = "x91k.epub",
                        title = "Mi novela favorita",
                        volumeNumber = 1.0,
                        kind = SeriesKind.LIGHT_NOVEL
                    )
                ),
            onClose = {},
            onSave = {}
        )
    }
}
