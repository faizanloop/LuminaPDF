package com.luminapdf.app.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.luminapdf.app.model.EditorTool
import com.luminapdf.app.model.PdfAnnotation
import com.luminapdf.app.model.PdfDocumentEntry
import com.luminapdf.app.model.PdfPageModel
import com.luminapdf.app.model.PdfTemplateType
import com.luminapdf.app.model.ShapeType
import com.luminapdf.app.model.StampType
import com.luminapdf.app.pdf.PdfEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

data class EditorUiState(
    val isOpen: Boolean = false,
    val title: String = "Untitled",
    val sourceFilePath: String? = null,
    val pages: List<PdfPageModel> = emptyList(),
    val currentPageIndex: Int = 0,
    val activeTool: EditorTool = EditorTool.PEN,
    val selectedColorArgb: Long = 0xFF1E293B,
    val penWidthNorm: Float = 0.0055f,
    val highlighterWidthNorm: Float = 0.026f,
    val selectedShapeType: ShapeType = ShapeType.RECTANGLE,
    val shapeFilled: Boolean = false,
    val selectedStampType: StampType = StampType.APPROVED,
    val textSizeNorm: Float = 0.026f,
    val textBold: Boolean = false,
    val savedSignaturePath: String? = null,
    val hasUnsavedChanges: Boolean = false,
    val isBusy: Boolean = false,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false
)

data class HomeUiState(
    val documents: List<PdfDocumentEntry> = emptyList(),
    val isLoading: Boolean = true,
    val searchQuery: String = "",
    val statusMessage: String? = null
)

class LuminaPdfViewModel(application: Application) : AndroidViewModel(application) {

    private val _homeState = MutableStateFlow(HomeUiState())
    val homeState: StateFlow<HomeUiState> = _homeState.asStateFlow()

    private val _editorState = MutableStateFlow(EditorUiState())
    val editorState: StateFlow<EditorUiState> = _editorState.asStateFlow()

    private val undoStack = ArrayDeque<List<PdfPageModel>>()
    private val redoStack = ArrayDeque<List<PdfPageModel>>()

    init {
        refreshLibrary(createSamplesIfEmpty = true)
    }

    fun refreshLibrary(createSamplesIfEmpty: Boolean = false) {
        viewModelScope.launch {
            _homeState.update { it.copy(isLoading = true) }
            val ctx = getApplication<Application>()
            if (createSamplesIfEmpty) {
                PdfEngine.ensureSampleDocuments(ctx)
            }
            val docs = PdfEngine.loadLibrary(ctx)
            _homeState.update { it.copy(documents = docs, isLoading = false) }
        }
    }

    fun updateSearchQuery(query: String) {
        _homeState.update { it.copy(searchQuery = query) }
    }

    fun clearStatusMessage() {
        _homeState.update { it.copy(statusMessage = null) }
    }

    fun postMessage(msg: String) {
        _homeState.update { it.copy(statusMessage = msg) }
    }

    fun openDocument(entry: PdfDocumentEntry) {
        viewModelScope.launch {
            _editorState.update { it.copy(isOpen = true, isBusy = true, title = entry.title) }
            val ctx = getApplication<Application>()
            val pages = PdfEngine.openPdfPages(ctx, File(entry.filePath))
            undoStack.clear()
            redoStack.clear()
            _editorState.update {
                EditorUiState(
                    isOpen = true,
                    title = entry.title,
                    sourceFilePath = entry.filePath,
                    pages = pages,
                    currentPageIndex = 0,
                    savedSignaturePath = findLatestSignature(ctx),
                    isBusy = false
                )
            }
        }
    }

    fun openExternalPdfUri(uri: Uri, displayName: String?) {
        viewModelScope.launch {
            _editorState.update { it.copy(isOpen = true, isBusy = true) }
            val ctx = getApplication<Application>()
            val copied = PdfEngine.importUriToLocalPdf(ctx, uri, displayName)
            if (copied == null) {
                _editorState.update { it.copy(isOpen = false, isBusy = false) }
                postMessage("Could not open selected PDF")
                return@launch
            }
            val pages = PdfEngine.openPdfPages(ctx, copied)
            undoStack.clear()
            redoStack.clear()
            _editorState.update {
                EditorUiState(
                    isOpen = true,
                    title = copied.nameWithoutExtension.replace('_', ' '),
                    sourceFilePath = copied.absolutePath,
                    pages = pages,
                    currentPageIndex = 0,
                    savedSignaturePath = findLatestSignature(ctx),
                    isBusy = false
                )
            }
            refreshLibrary()
        }
    }

    fun createFromTemplate(title: String, template: PdfTemplateType, pageCount: Int) {
        viewModelScope.launch {
            _editorState.update { it.copy(isOpen = true, isBusy = true, title = title) }
            val ctx = getApplication<Application>()
            val file = PdfEngine.createTemplatePdf(ctx, title, template, pageCount)
            val pages = (1..pageCount.coerceIn(1, 20)).map { idx ->
                PdfPageModel(
                    pageNumber = idx,
                    templateType = template
                )
            }
            undoStack.clear()
            redoStack.clear()
            _editorState.update {
                EditorUiState(
                    isOpen = true,
                    title = title.ifBlank { template.title },
                    sourceFilePath = file.absolutePath,
                    pages = pages,
                    currentPageIndex = 0,
                    savedSignaturePath = findLatestSignature(ctx),
                    isBusy = false
                )
            }
            refreshLibrary()
        }
    }

    fun createFromImages(title: String, uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _editorState.update { it.copy(isOpen = true, isBusy = true, title = title) }
            val ctx = getApplication<Application>()
            val file = PdfEngine.createPdfFromImages(ctx, title, uris)
            val pages = PdfEngine.openPdfPages(ctx, file)
            undoStack.clear()
            redoStack.clear()
            _editorState.update {
                EditorUiState(
                    isOpen = true,
                    title = file.nameWithoutExtension.replace('_', ' '),
                    sourceFilePath = file.absolutePath,
                    pages = pages,
                    currentPageIndex = 0,
                    savedSignaturePath = findLatestSignature(ctx),
                    isBusy = false
                )
            }
            refreshLibrary()
        }
    }

    fun deleteDocument(entry: PdfDocumentEntry) {
        viewModelScope.launch(Dispatchers.IO) {
            File(entry.filePath).delete()
            entry.thumbnailPath?.let { File(it).delete() }
            refreshLibrary()
            postMessage("Deleted \"${entry.title}\"")
        }
    }

    fun closeEditor() {
        undoStack.clear()
        redoStack.clear()
        _editorState.update { EditorUiState(isOpen = false) }
        refreshLibrary()
    }

    fun selectPage(index: Int) {
        _editorState.update { state ->
            val clamped = index.coerceIn(0, (state.pages.size - 1).coerceAtLeast(0))
            state.copy(currentPageIndex = clamped)
        }
    }

    fun selectTool(tool: EditorTool) {
        _editorState.update { it.copy(activeTool = tool) }
    }

    fun selectColor(colorArgb: Long) {
        _editorState.update { it.copy(selectedColorArgb = colorArgb) }
    }

    fun setPenWidth(norm: Float) {
        _editorState.update { it.copy(penWidthNorm = norm) }
    }

    fun setHighlighterWidth(norm: Float) {
        _editorState.update { it.copy(highlighterWidthNorm = norm) }
    }

    fun selectShapeType(type: ShapeType) {
        _editorState.update { it.copy(selectedShapeType = type) }
    }

    fun toggleShapeFilled() {
        _editorState.update { it.copy(shapeFilled = !it.shapeFilled) }
    }

    fun selectStampType(type: StampType) {
        _editorState.update { it.copy(selectedStampType = type) }
    }

    fun setTextSize(norm: Float) {
        _editorState.update { it.copy(textSizeNorm = norm) }
    }

    fun toggleTextBold() {
        _editorState.update { it.copy(textBold = !it.textBold) }
    }

    private fun pushUndoSnapshot() {
        val current = _editorState.value.pages
        undoStack.addLast(current)
        if (undoStack.size > 40) undoStack.removeFirst()
        redoStack.clear()
    }

    fun addAnnotation(pageIndex: Int, annotation: PdfAnnotation) {
        pushUndoSnapshot()
        _editorState.update { state ->
            val updated = state.pages.mapIndexed { idx, page ->
                if (idx == pageIndex) page.copy(annotations = page.annotations + annotation) else page
            }
            state.copy(
                pages = updated,
                hasUnsavedChanges = true,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
    }

    fun removeAnnotation(pageIndex: Int, annotationId: String) {
        pushUndoSnapshot()
        _editorState.update { state ->
            val updated = state.pages.mapIndexed { idx, page ->
                if (idx == pageIndex) {
                    page.copy(annotations = page.annotations.filterNot { it.id == annotationId })
                } else page
            }
            state.copy(
                pages = updated,
                hasUnsavedChanges = true,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
    }

    fun updateTextAnnotation(pageIndex: Int, annotationId: String, newText: String, newX: Float, newY: Float) {
        pushUndoSnapshot()
        _editorState.update { state ->
            val updated = state.pages.mapIndexed { idx, page ->
                if (idx == pageIndex) {
                    page.copy(
                        annotations = page.annotations.map { ann ->
                            if (ann is PdfAnnotation.Text && ann.id == annotationId) {
                                ann.copy(text = newText, x = newX, y = newY)
                            } else ann
                        }
                    )
                } else page
            }
            state.copy(
                pages = updated,
                hasUnsavedChanges = true,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
    }

    fun undo() {
        if (undoStack.isEmpty()) return
        val prev = undoStack.removeLast()
        redoStack.addLast(_editorState.value.pages)
        _editorState.update { state ->
            state.copy(
                pages = prev,
                currentPageIndex = state.currentPageIndex.coerceIn(0, (prev.size - 1).coerceAtLeast(0)),
                hasUnsavedChanges = true,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
    }

    fun redo() {
        if (redoStack.isEmpty()) return
        val next = redoStack.removeLast()
        undoStack.addLast(_editorState.value.pages)
        _editorState.update { state ->
            state.copy(
                pages = next,
                currentPageIndex = state.currentPageIndex.coerceIn(0, (next.size - 1).coerceAtLeast(0)),
                hasUnsavedChanges = true,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
    }

    fun addPage(template: PdfTemplateType = PdfTemplateType.BLANK) {
        pushUndoSnapshot()
        _editorState.update { state ->
            val insertAt = (state.currentPageIndex + 1).coerceIn(0, state.pages.size)
            val newPage = PdfPageModel(
                pageNumber = insertAt + 1,
                templateType = template
            )
            val mutable = state.pages.toMutableList().apply { add(insertAt, newPage) }
            val renumbered = mutable.mapIndexed { i, p -> p.copy(pageNumber = i + 1) }
            state.copy(
                pages = renumbered,
                currentPageIndex = insertAt,
                hasUnsavedChanges = true,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
    }

    fun duplicatePage(index: Int) {
        pushUndoSnapshot()
        _editorState.update { state ->
            val target = state.pages.getOrNull(index) ?: return@update state
            val copy = target.copy(id = UUID.randomUUID().toString())
            val mutable = state.pages.toMutableList().apply { add(index + 1, copy) }
            val renumbered = mutable.mapIndexed { i, p -> p.copy(pageNumber = i + 1) }
            state.copy(
                pages = renumbered,
                currentPageIndex = index + 1,
                hasUnsavedChanges = true,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
    }

    fun rotatePage(index: Int) {
        pushUndoSnapshot()
        _editorState.update { state ->
            val updated = state.pages.mapIndexed { i, p ->
                if (i == index) p.copy(rotationDegrees = (p.rotationDegrees + 90) % 360) else p
            }
            state.copy(
                pages = updated,
                hasUnsavedChanges = true,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
    }

    fun deletePage(index: Int) {
        if (_editorState.value.pages.size <= 1) {
            postMessage("A PDF must have at least 1 page")
            return
        }
        pushUndoSnapshot()
        _editorState.update { state ->
            val mutable = state.pages.toMutableList().apply { removeAt(index) }
            val renumbered = mutable.mapIndexed { i, p -> p.copy(pageNumber = i + 1) }
            state.copy(
                pages = renumbered,
                currentPageIndex = index.coerceIn(0, renumbered.lastIndex),
                hasUnsavedChanges = true,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
    }

    fun movePage(fromIndex: Int, toIndex: Int) {
        if (fromIndex == toIndex) return
        val pages = _editorState.value.pages
        if (fromIndex !in pages.indices || toIndex !in pages.indices) return
        pushUndoSnapshot()
        _editorState.update { state ->
            val mutable = state.pages.toMutableList()
            val item = mutable.removeAt(fromIndex)
            mutable.add(toIndex, item)
            val renumbered = mutable.mapIndexed { i, p -> p.copy(pageNumber = i + 1) }
            state.copy(
                pages = renumbered,
                currentPageIndex = toIndex,
                hasUnsavedChanges = true,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
    }

    fun saveSignatureAndPlace(bitmap: Bitmap) {
        viewModelScope.launch {
            val ctx = getApplication<Application>()
            val path = PdfEngine.saveSignatureBitmap(ctx, bitmap)
            _editorState.update { it.copy(savedSignaturePath = path) }
            val aspect = bitmap.height.toFloat() / bitmap.width.coerceAtLeast(1)
            val wNorm = 0.34f
            val hNorm = (wNorm * aspect * (595f / 842f)).coerceIn(0.06f, 0.25f)
            addAnnotation(
                _editorState.value.currentPageIndex,
                PdfAnnotation.Image(
                    imagePath = path,
                    x = 0.33f,
                    y = 0.68f,
                    widthNorm = wNorm,
                    heightNorm = hNorm,
                    isSignature = true
                )
            )
        }
    }

    fun placeImageFromUri(uri: Uri) {
        viewModelScope.launch {
            val ctx = getApplication<Application>()
            val path = PdfEngine.saveImageUriLocally(ctx, uri) ?: return@launch
            addAnnotation(
                _editorState.value.currentPageIndex,
                PdfAnnotation.Image(
                    imagePath = path,
                    x = 0.25f,
                    y = 0.25f,
                    widthNorm = 0.45f,
                    heightNorm = 0.30f,
                    isSignature = false
                )
            )
        }
    }

    fun saveDocument(onSaved: (File) -> Unit = {}) {
        viewModelScope.launch {
            val state = _editorState.value
            if (state.pages.isEmpty()) return@launch
            _editorState.update { it.copy(isBusy = true) }
            val ctx = getApplication<Application>()
            val target = state.sourceFilePath?.let { File(it) }
                ?: File(PdfEngine.getPdfDir(ctx), "${state.title.replace(' ', '_')}_${System.currentTimeMillis() % 10000}.pdf")

            PdfEngine.exportEditedPdf(ctx, state.pages, target)
            _editorState.update {
                it.copy(
                    sourceFilePath = target.absolutePath,
                    hasUnsavedChanges = false,
                    isBusy = false
                )
            }
            refreshLibrary()
            postMessage("Saved \"${state.title}\"")
            onSaved(target)
        }
    }

    fun exportToUri(uri: Uri) {
        viewModelScope.launch {
            val state = _editorState.value
            if (state.pages.isEmpty()) return@launch
            _editorState.update { it.copy(isBusy = true) }
            val ctx = getApplication<Application>()
            val tempFile = File(ctx.cacheDir, "export_${System.currentTimeMillis()}.pdf")
            PdfEngine.exportEditedPdf(ctx, state.pages, tempFile)
            withContext(Dispatchers.IO) {
                ctx.contentResolver.openOutputStream(uri)?.use { out ->
                    tempFile.inputStream().use { inp -> inp.copyTo(out) }
                }
                tempFile.delete()
            }
            _editorState.update { it.copy(isBusy = false) }
            postMessage("Exported PDF successfully")
        }
    }

    fun prepareShareFile(onReady: (File) -> Unit) {
        viewModelScope.launch {
            val state = _editorState.value
            if (state.pages.isEmpty()) return@launch
            _editorState.update { it.copy(isBusy = true) }
            val ctx = getApplication<Application>()
            val exportsDir = File(ctx.cacheDir, "exports").apply { mkdirs() }
            val safeTitle = state.title.replace(Regex("[^A-Za-z0-9._-]"), "_")
            val outFile = File(exportsDir, "$safeTitle.pdf")
            PdfEngine.exportEditedPdf(ctx, state.pages, outFile)
            _editorState.update { it.copy(isBusy = false) }
            onReady(outFile)
        }
    }

    private fun findLatestSignature(ctx: Application): String? {
        return PdfEngine.getSignaturesDir(ctx)
            .listFiles { f -> f.extension == "png" }
            ?.maxByOrNull { it.lastModified() }
            ?.absolutePath
    }
}
