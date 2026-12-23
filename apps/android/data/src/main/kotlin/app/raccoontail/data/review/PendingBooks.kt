package app.raccoontail.data.review

import app.raccoontail.data.catalog.toWork
import app.raccoontail.data.database.BookFileEntity
import app.raccoontail.data.database.PendingBookRow
import app.raccoontail.data.database.ProposalSource
import app.raccoontail.data.database.ReviewItemEntity
import app.raccoontail.data.database.ReviewStatus
import app.raccoontail.data.database.SuggestionRow
import app.raccoontail.domain.PendingBook
import app.raccoontail.domain.ReviewEntry
import app.raccoontail.domain.ShelfSeries
import app.raccoontail.domain.TitleType
import app.raccoontail.domain.recognizeBook
import app.raccoontail.domain.secondTitleFor

// Paso de las filas de la revisión a los modelos del núcleo.

internal fun PendingBookRow.toPendingBook(): PendingBook {
    val work = workJson?.toWork() ?: return book
    return book.copy(secondTitle = secondTitleFor(book.title, work.titles))
}

internal fun SuggestionRow.toSuggestion() = ReviewEntry.Suggestion(
    seriesId = seriesId,
    seriesTitle = seriesTitle,
    workTitle = workJson?.toWork()?.mainTitle,
    entryId = entryId,
    optionCount = optionCount
)

/** El libro es un tomo de [series], que ya está en el estante: no hace falta consultarlo. */
internal fun ReviewItemEntity.joining(series: ShelfSeries) = copy(
    status = ReviewStatus.READY,
    proposedKind = series.kind,
    proposalSource =
        if (series.catalogEntryId == null) ProposalSource.FILE_ONLY else ProposalSource.CATALOG,
    chosenCatalogEntryId = series.catalogEntryId
)

/** Un nombre de la obra sacado de un archivo. */
internal class FileTitle(val title: String, val type: TitleType)

/** Los nombres que trae el archivo. Con ellos se encuentran los demás tomos de la serie. */
internal fun BookFileEntity.fileTitles(): List<FileTitle> {
    val recognized = recognizeBook(clues())
    return listOf(FileTitle(recognized.title, TitleType.OTHER)) +
        recognized.otherTitles.map {
            FileTitle(it.title, if (it.isFileName) TitleType.FILE_NAME else TitleType.OTHER)
        }
}
