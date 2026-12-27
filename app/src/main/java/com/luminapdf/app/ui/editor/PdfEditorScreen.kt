package com.luminapdf.app.ui.editor

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Approval
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.BorderColor
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.FormatBold
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PanTool
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.luminapdf.app.model.EditorTool
import com.luminapdf.app.model.PdfAnnotation
import com.luminapdf.app.model.PdfTemplateType
import com.luminapdf.app.model.ShapeType
import com.luminapdf.app.model.StampType
import com.luminapdf.app.ui.components.bounceClick
import com.luminapdf.app.viewmodel.EditorUiState
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue

private val StudioColors = listOf(
    0xFF0F172A,
    0xFF6366F1,
    0xFFF43F5E,
    0xFF14B8A6,
    0xFFF59E0B,
    0xFF2563EB,
    0xFF16A34A,
    0xFFEC4899
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfEditorScreen(
    state: EditorUiState,
    onBack: () -> Unit,
    onSelectPage: (Int) -> Unit,
    onSelectTool: (EditorTool) -> Unit,
    onSelectColor: (Long) -> Unit,
    onPenWidthChange: (Float) -> Unit,
    onHighlighterWidthChange: (Float) -> Unit,
    onSelectShape: (ShapeType) -> Unit,
    onToggleShapeFilled: () -> Unit,
    onSelectStamp: (StampType) -> Unit,
    onTextSizeChange: (Float) -> Unit,
    onToggleTextBold: () -> Unit,
    onAddAnnotation: (Int, PdfAnnotation) -> Unit,
    onUpdateTextAnnotation: (Int, String, String, Float, Float) -> Unit,
    onRemoveAnnotation: (Int, String) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onAddPage: (PdfTemplateType) -> Unit,
    onDuplicatePage: (Int) -> Unit,
    onRotatePage: (Int) -> Unit,
    onDeletePage: (Int) -> Unit,
    onMovePage: (Int, Int) -> Unit,
    onOpenSignaturePad: () -> Unit,
    onPickImage: () -> Unit,
    onSave: () -> Unit,
    onExportPdf: () -> Unit,
    onSharePdf: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState(
        initialPage = state.currentPageIndex.coerceIn(0, (state.pages.size - 1).coerceAtLeast(0)),
        pageCount = { state.pages.size.coerceAtLeast(1) }
    )

    LaunchedEffect(pagerState.currentPage) {
        if (state.pages.isNotEmpty() && pagerState.currentPage != state.currentPageIndex) {
            onSelectPage(pagerState.currentPage)
        }
    }
    LaunchedEffect(state.currentPageIndex, state.pages.size) {
        if (state.pages.isNotEmpty() && state.currentPageIndex != pagerState.currentPage) {
            pagerState.animateScrollToPage(state.currentPageIndex.coerceIn(0, state.pages.lastIndex))
        }
    }

    var showPageOrganizer by remember { mutableStateOf(false) }
    var showExportMenu by remember { mutableStateOf(false) }
    var showToolOptions by remember { mutableStateOf(true) }
    var pendingTextDialog by remember { mutableStateOf<Triple<Float, Float, PdfAnnotation.Text?>?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Studio Bar
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                tonalElevation = 3.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 8.dp)
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { showPageOrganizer = true }
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = state.title,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = if (state.pages.isEmpty()) "Loading..." else "Page ${state.currentPageIndex + 1} of ${state.pages.size}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            if (state.hasUnsavedChanges) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFFF59E0B))
                                )
                            }
                        }
                    }

                    IconButton(onClick = onUndo, enabled = state.canUndo) {
                        Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo")
                    }
                    IconButton(onClick = onRedo, enabled = state.canRedo) {
                        Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = "Redo")
                    }
                    IconButton(onClick = { showPageOrganizer = true }) {
                        Icon(Icons.Rounded.GridView, contentDescription = "Pages")
                    }

                    Box {
                        IconButton(onClick = { showExportMenu = true }) {
                            Icon(Icons.Rounded.Save, contentDescription = "Save & Export")
                        }
                        DropdownMenu(
                            expanded = showExportMenu,
                            onDismissRequest = { showExportMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Save to Library") },
                                leadingIcon = { Icon(Icons.Rounded.Save, contentDescription = null) },
                                onClick = {
                                    showExportMenu = false
                                    onSave()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Export PDF...") },
                                leadingIcon = { Icon(Icons.Rounded.Download, contentDescription = null) },
                                onClick = {
                                    showExportMenu = false
                                    onExportPdf()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Share PDF") },
                                leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null) },
                                onClick = {
                                    showExportMenu = false
                                    onSharePdf()
                                }
                            )
                        }
                    }
                }
            }

            // Main Interactive 3D Pager Canvas
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                if (state.pages.isNotEmpty()) {
                    HorizontalPager(
                        state = pagerState,
                        userScrollEnabled = state.activeTool == EditorTool.HAND,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) { pageIdx ->
                        val pageModel = state.pages[pageIdx]
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    val pageOffset = ((pagerState.currentPage - pageIdx) + pagerState.currentPageOffsetFraction).absoluteValue
                                    val scale = lerp(0.88f, 1f, 1f - pageOffset.coerceIn(0f, 1f))
                                    scaleX = scale
                                    scaleY = scale
                                    alpha = lerp(0.55f, 1f, 1f - pageOffset.coerceIn(0f, 1f))
                                }
                        ) {
                            PdfPageCanvas(
                                page = pageModel,
                                activeTool = state.activeTool,
                                selectedColorArgb = state.selectedColorArgb,
                                penWidthNorm = state.penWidthNorm,
                                highlighterWidthNorm = state.highlighterWidthNorm,
                                selectedShapeType = state.selectedShapeType,
                                shapeFilled = state.shapeFilled,
                                selectedStampType = state.selectedStampType,
                                textSizeNorm = state.textSizeNorm,
                                textBold = state.textBold,
                                onAddAnnotation = { ann -> onAddAnnotation(pageIdx, ann) },
                                onRemoveAnnotation = { annId -> onRemoveAnnotation(pageIdx, annId) },
                                onRequestTextInput = { nx, ny, existing ->
                                    pendingTextDialog = Triple(nx, ny, existing)
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }

                    // Quick page prev/next pills when drawing so user can still flip pages
                    if (state.pages.size > 1 && state.activeTool != EditorTool.HAND) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.Center)
                                .padding(horizontal = 6.dp)
                        ) {
                            if (state.currentPageIndex > 0) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                                    shadowElevation = 4.dp,
                                    modifier = Modifier
                                        .size(36.dp)
                                        .bounceClick {
                                            scope.launch {
                                                pagerState.animateScrollToPage(state.currentPageIndex - 1)
                                            }
                                        }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous page")
                                    }
                                }
                            } else {
                                Spacer(modifier = Modifier.size(36.dp))
                            }

                            if (state.currentPageIndex < state.pages.lastIndex) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                                    shadowElevation = 4.dp,
                                    modifier = Modifier
                                        .size(36.dp)
                                        .bounceClick {
                                            scope.launch {
                                                pagerState.animateScrollToPage(state.currentPageIndex + 1)
                                            }
                                        }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Rounded.ChevronRight, contentDescription = "Next page")
                                    }
                                }
                            }
                        }
                    }
                }

                if (state.isBusy) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                        shadowElevation = 8.dp
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text("Processing PDF...", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            // Contextual Animated Tool Properties Bar
            AnimatedVisibility(
                visible = showToolOptions && state.activeTool in listOf(
                    EditorTool.PEN,
                    EditorTool.HIGHLIGHTER,
                    EditorTool.SHAPE,
                    EditorTool.TEXT,
                    EditorTool.STAMP
                ),
                enter = expandVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                ToolOptionsBar(
                    state = state,
                    onSelectColor = onSelectColor,
                    onPenWidthChange = onPenWidthChange,
                    onHighlighterWidthChange = onHighlighterWidthChange,
                    onSelectShape = onSelectShape,
                    onToggleShapeFilled = onToggleShapeFilled,
                    onSelectStamp = onSelectStamp,
                    onTextSizeChange = onTextSizeChange,
                    onToggleTextBold = onToggleTextBold
                )
            }

            // Floating Bottom Tool Dock
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp,
                shadowElevation = 10.dp,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.navigationBarsPadding()
                ) {
                    items(EditorTool.entries) { tool ->
                        val selected = tool == state.activeTool
                        val scale by animateFloatAsState(
                            targetValue = if (selected) 1.08f else 1f,
                            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                            label = "toolScale"
                        )
                        val icon = toolIcon(tool)
                        val bg = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
                        val tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .scale(scale)
                                .clip(RoundedCornerShape(14.dp))
                                .background(bg)
                                .clickable {
                                    when (tool) {
                                        EditorTool.SIGNATURE -> onOpenSignaturePad()
                                        EditorTool.IMAGE -> onPickImage()
                                        else -> {
                                            if (state.activeTool == tool) {
                                                showToolOptions = !showToolOptions
                                            } else {
                                                showToolOptions = true
                                                onSelectTool(tool)
                                            }
                                        }
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = tool.label,
                                tint = tint,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = tool.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = tint
                            )
                        }
                    }
                }
            }
        }
    }

    // Text Annotation Input Dialog
    pendingTextDialog?.let { (nx, ny, existing) ->
        var textValue by remember(existing) { mutableStateOf(existing?.text ?: "") }
        AlertDialog(
            onDismissRequest = { pendingTextDialog = null },
            title = { Text(if (existing == null) "Add Text" else "Edit Text") },
            text = {
                OutlinedTextField(
                    value = textValue,
                    onValueChange = { textValue = it },
                    placeholder = { Text("Type annotation text...") },
                    minLines = 2,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    enabled = textValue.isNotBlank(),
                    onClick = {
                        if (existing == null) {
                            onAddAnnotation(
                                state.currentPageIndex,
                                PdfAnnotation.Text(
                                    x = nx,
                                    y = ny,
                                    text = textValue.trim(),
                                    colorArgb = state.selectedColorArgb,
                                    fontSizeNorm = state.textSizeNorm,
                                    isBold = state.textBold
                                )
                            )
                        } else {
                            onUpdateTextAnnotation(
                                state.currentPageIndex,
                                existing.id,
                                textValue.trim(),
                                existing.x,
                                existing.y
                            )
                        }
                        pendingTextDialog = null
                    }
                ) {
                    Text("Apply")
                }
            },
            dismissButton = {
                Row {
                    if (existing != null) {
                        TextButton(
                            onClick = {
                                onRemoveAnnotation(state.currentPageIndex, existing.id)
                                pendingTextDialog = null
                            }
                        ) {
                            Text("Delete", color = MaterialTheme.colorScheme.error)
                        }
                    }
                    TextButton(onClick = { pendingTextDialog = null }) {
                        Text("Cancel")
                    }
                }
            }
        )
    }

    // Page Organizer Bottom Sheet
    if (showPageOrganizer) {
        ModalBottomSheet(
            onDismissRequest = { showPageOrganizer = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            PageOrganizerSheet(
                state = state,
                onSelectPage = { idx ->
                    showPageOrganizer = false
                    onSelectPage(idx)
                },
                onAddPage = onAddPage,
                onDuplicatePage = onDuplicatePage,
                onRotatePage = onRotatePage,
                onDeletePage = onDeletePage,
                onMovePage = onMovePage
            )
        }
    }
}

@Composable
private fun ToolOptionsBar(
    state: EditorUiState,
    onSelectColor: (Long) -> Unit,
    onPenWidthChange: (Float) -> Unit,
    onHighlighterWidthChange: (Float) -> Unit,
    onSelectShape: (ShapeType) -> Unit,
    onToggleShapeFilled: () -> Unit,
    onSelectStamp: (StampType) -> Unit,
    onTextSizeChange: (Float) -> Unit,
    onToggleTextBold: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
            if (state.activeTool != EditorTool.STAMP) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items(StudioColors) { argb ->
                        val selected = argb == state.selectedColorArgb
                        val scale by animateFloatAsState(
                            targetValue = if (selected) 1.22f else 1f,
                            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                            label = "colorScale"
                        )
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .scale(scale)
                                .clip(CircleShape)
                                .background(Color(argb))
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.onSurface else Color.White.copy(alpha = 0.6f),
                                    shape = CircleShape
                                )
                                .clickable { onSelectColor(argb) }
                        )
                    }
                }
            }

            when (state.activeTool) {
                EditorTool.PEN -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Size", style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(42.dp))
                        Slider(
                            value = state.penWidthNorm,
                            onValueChange = onPenWidthChange,
                            valueRange = 0.002f..0.02f,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                EditorTool.HIGHLIGHTER -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Width", style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(46.dp))
                        Slider(
                            value = state.highlighterWidthNorm,
                            onValueChange = onHighlighterWidthChange,
                            valueRange = 0.012f..0.055f,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                EditorTool.SHAPE -> {
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(ShapeType.entries) { shape ->
                            FilterChip(
                                selected = state.selectedShapeType == shape,
                                onClick = { onSelectShape(shape) },
                                label = { Text(shape.label) }
                            )
                        }
                        item {
                            FilterChip(
                                selected = state.shapeFilled,
                                onClick = onToggleShapeFilled,
                                label = { Text("Filled") }
                            )
                        }
                    }
                }
                EditorTool.STAMP -> {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(StampType.entries) { stamp ->
                            FilterChip(
                                selected = state.selectedStampType == stamp,
                                onClick = { onSelectStamp(stamp) },
                                label = { Text(stamp.label) }
                            )
                        }
                    }
                }
                EditorTool.TEXT -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Size", style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(42.dp))
                        Slider(
                            value = state.textSizeNorm,
                            onValueChange = onTextSizeChange,
                            valueRange = 0.015f..0.055f,
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = state.textBold,
                            onClick = onToggleTextBold,
                            label = { Icon(Icons.Rounded.FormatBold, contentDescription = "Bold", modifier = Modifier.size(18.dp)) }
                        )
                    }
                }
                else -> Unit
            }
        }
    }
}

@Composable
private fun PageOrganizerSheet(
    state: EditorUiState,
    onSelectPage: (Int) -> Unit,
    onAddPage: (PdfTemplateType) -> Unit,
    onDuplicatePage: (Int) -> Unit,
    onRotatePage: (Int) -> Unit,
    onDeletePage: (Int) -> Unit,
    onMovePage: (Int, Int) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Pages (${state.pages.size})", style = MaterialTheme.typography.headlineMedium)
            Button(
                onClick = { onAddPage(PdfTemplateType.BLANK) },
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Add Page")
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            itemsIndexed(state.pages, key = { _, p -> p.id }) { idx, page ->
                val isCurrent = idx == state.currentPageIndex
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier
                        .width(142.dp)
                        .border(
                            width = if (isCurrent) 2.5.dp else 1.dp,
                            color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                            shape = RoundedCornerShape(16.dp)
                        )
                        .clickable { onSelectPage(idx) }
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(10.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(100.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color.White)
                        ) {
                            Text(
                                text = "Page ${idx + 1}",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color(0xFF1E293B)
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            IconButton(
                                onClick = { onMovePage(idx, idx - 1) },
                                enabled = idx > 0,
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(Icons.Rounded.ChevronLeft, contentDescription = "Move left", modifier = Modifier.size(18.dp))
                            }
                            IconButton(
                                onClick = { onRotatePage(idx) },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(Icons.Rounded.RotateRight, contentDescription = "Rotate", modifier = Modifier.size(18.dp))
                            }
                            IconButton(
                                onClick = { onDuplicatePage(idx) },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = "Duplicate", modifier = Modifier.size(16.dp))
                            }
                            IconButton(
                                onClick = { onDeletePage(idx) },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", modifier = Modifier.size(18.dp))
                            }
                            IconButton(
                                onClick = { onMovePage(idx, idx + 1) },
                                enabled = idx < state.pages.lastIndex,
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(Icons.Rounded.ChevronRight, contentDescription = "Move right", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(20.dp))
    }
}

private fun toolIcon(tool: EditorTool): ImageVector = when (tool) {
    EditorTool.HAND -> Icons.Rounded.PanTool
    EditorTool.PEN -> Icons.Rounded.Brush
    EditorTool.HIGHLIGHTER -> Icons.Rounded.BorderColor
    EditorTool.TEXT -> Icons.Rounded.TextFields
    EditorTool.SHAPE -> Icons.Rounded.Category
    EditorTool.SIGNATURE -> Icons.Rounded.Draw
    EditorTool.STAMP -> Icons.Rounded.Approval
    EditorTool.IMAGE -> Icons.Rounded.Image
    EditorTool.ERASER -> Icons.Rounded.AutoFixHigh
}
