package com.luminapdf.app.ui.home

import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.luminapdf.app.model.PdfDocumentEntry
import com.luminapdf.app.model.PdfTemplateType
import com.luminapdf.app.ui.components.bounceClick
import com.luminapdf.app.viewmodel.HomeUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: HomeUiState,
    onSearchChange: (String) -> Unit,
    onOpenDocument: (PdfDocumentEntry) -> Unit,
    onDeleteDocument: (PdfDocumentEntry) -> Unit,
    onCreateTemplate: (String, PdfTemplateType, Int) -> Unit,
    onPickPdfToOpen: () -> Unit,
    onPickImagesToPdf: () -> Unit
) {
    var fabExpanded by remember { mutableStateOf(false) }
    var showTemplateSheet by remember { mutableStateOf(false) }
    var docPendingDelete by remember { mutableStateOf<PdfDocumentEntry?>(null) }

    val filteredDocs = remember(state.documents, state.searchQuery) {
        if (state.searchQuery.isBlank()) state.documents
        else state.documents.filter { it.title.contains(state.searchQuery, ignoreCase = true) }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "ambientGlow")
    val glowOffset by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(5500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glowFloat"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Subtle animated ambient gradient orb at the top
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(260.dp)
        ) {
            val center = Offset(
                x = size.width * (0.25f + 0.5f * glowOffset),
                y = size.height * 0.2f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0x336366F1),
                        Color(0x1414B8A6),
                        Color.Transparent
                    ),
                    center = center,
                    radius = size.width * 0.75f
                ),
                center = center,
                radius = size.width * 0.75f
            )
        }

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 160.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 110.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(modifier = Modifier.padding(top = 12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            Text(
                                text = "LuminaPDF",
                                style = MaterialTheme.typography.headlineLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "Create, annotate & master your PDFs",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.PictureAsPdf,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    OutlinedTextField(
                        value = state.searchQuery,
                        onValueChange = onSearchChange,
                        placeholder = { Text("Search documents...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        trailingIcon = {
                            if (state.searchQuery.isNotEmpty()) {
                                IconButton(onClick = { onSearchChange("") }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Clear")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(18.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(18.dp))

                    // Quick Action Strip
                    Text(
                        text = "Quick Studio",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        QuickActionCard(
                            title = "Blank PDF",
                            subtitle = "Start fresh",
                            icon = Icons.Rounded.NoteAdd,
                            accent = Color(0xFF6366F1),
                            modifier = Modifier.weight(1f),
                            onClick = { onCreateTemplate("Untitled Notes", PdfTemplateType.BLANK, 1) }
                        )
                        QuickActionCard(
                            title = "Templates",
                            subtitle = "Grid, Lined...",
                            icon = Icons.Rounded.AutoAwesome,
                            accent = Color(0xFFF59E0B),
                            modifier = Modifier.weight(1f),
                            onClick = { showTemplateSheet = true }
                        )
                        QuickActionCard(
                            title = "Open PDF",
                            subtitle = "From device",
                            icon = Icons.Rounded.FolderOpen,
                            accent = Color(0xFF14B8A6),
                            modifier = Modifier.weight(1f),
                            onClick = onPickPdfToOpen
                        )
                    }

                    Spacer(modifier = Modifier.height(22.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Your Library",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "${filteredDocs.size} ${if (filteredDocs.size == 1) "file" else "files"}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (filteredDocs.isEmpty() && !state.isLoading) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    EmptyLibraryCard(
                        onCreateBlank = { showTemplateSheet = true },
                        onOpenPdf = onPickPdfToOpen
                    )
                }
            } else {
                itemsIndexed(filteredDocs, key = { _, item -> item.id }) { index, doc ->
                    var visible by remember { mutableStateOf(false) }
                    LaunchedEffect(doc.id) { visible = true }

                    AnimatedVisibility(
                        visible = visible,
                        enter = fadeIn(tween(280, delayMillis = (index * 45).coerceAtMost(320))) +
                            slideInVertically(
                                initialOffsetY = { it / 4 },
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioLowBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            )
                    ) {
                        PdfDocumentCard(
                            entry = doc,
                            onClick = { onOpenDocument(doc) },
                            onDelete = { docPendingDelete = doc }
                        )
                    }
                }
            }
        }

        // Scrim when Speed-Dial FAB is open
        AnimatedVisibility(
            visible = fabExpanded,
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(200))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.42f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { fabExpanded = false }
            )
        }

        // Speed-Dial FAB Stack
        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(20.dp)
        ) {
            SpeedDialItem(
                visible = fabExpanded,
                label = "Images to PDF",
                icon = Icons.Rounded.Image,
                containerColor = Color(0xFFEC4899),
                delayMillis = 90
            ) {
                fabExpanded = false
                onPickImagesToPdf()
            }
            SpeedDialItem(
                visible = fabExpanded,
                label = "Open Device PDF",
                icon = Icons.Rounded.FolderOpen,
                containerColor = Color(0xFF14B8A6),
                delayMillis = 60
            ) {
                fabExpanded = false
                onPickPdfToOpen()
            }
            SpeedDialItem(
                visible = fabExpanded,
                label = "From Template",
                icon = Icons.Rounded.AutoAwesome,
                containerColor = Color(0xFFF59E0B),
                delayMillis = 30
            ) {
                fabExpanded = false
                showTemplateSheet = true
            }
            SpeedDialItem(
                visible = fabExpanded,
                label = "New Blank PDF",
                icon = Icons.Rounded.NoteAdd,
                containerColor = Color(0xFF6366F1),
                delayMillis = 0
            ) {
                fabExpanded = false
                onCreateTemplate("New Document", PdfTemplateType.BLANK, 1)
            }

            val rotation by animateFloatAsState(
                targetValue = if (fabExpanded) 45f else 0f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                ),
                label = "fabRotate"
            )
            FloatingActionButton(
                onClick = { fabExpanded = !fabExpanded },
                shape = RoundedCornerShape(20.dp),
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(60.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Create or Open PDF",
                    modifier = Modifier
                        .size(28.dp)
                        .rotate(rotation)
                )
            }
        }
    }

    if (showTemplateSheet) {
        ModalBottomSheet(
            onDismissRequest = { showTemplateSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            TemplateStudioSheet(
                onCreate = { title, template, pageCount ->
                    showTemplateSheet = false
                    onCreateTemplate(title, template, pageCount)
                }
            )
        }
    }

    docPendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { docPendingDelete = null },
            title = { Text("Delete PDF?") },
            text = { Text("\"${target.title}\" will be permanently removed from your library.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteDocument(target)
                        docPendingDelete = null
                    }
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { docPendingDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun QuickActionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = modifier
            .shadow(4.dp, RoundedCornerShape(18.dp), ambientColor = accent.copy(alpha = 0.25f))
            .bounceClick(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(12.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(accent.copy(alpha = 0.14f))
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PdfDocumentCard(
    entry: PdfDocumentEntry,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val thumbBitmap = remember(entry.thumbnailPath) {
        entry.thumbnailPath?.let { BitmapFactory.decodeFile(it)?.asImageBitmap() }
    }
    val dateStr = remember(entry.lastModified) {
        SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(entry.lastModified))
    }
    val sizeKb = (entry.fileSizeBytes / 1024L).coerceAtLeast(1L)

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .shadow(6.dp, RoundedCornerShape(20.dp))
            .bounceClick(onClick = onClick)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.76f)
                    .background(Color(0xFFF1F5F9))
            ) {
                if (thumbBitmap != null) {
                    Image(
                        bitmap = thumbBitmap,
                        contentDescription = entry.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Description,
                            contentDescription = null,
                            tint = Color(0xFF94A3B8),
                            modifier = Modifier.size(44.dp)
                        )
                    }
                }

                // Page count pill
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color.Black.copy(alpha = 0.65f),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(8.dp)
                ) {
                    Text(
                        text = "${entry.pageCount}p",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }

                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.45f))
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "$dateStr • ${sizeKb} KB",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SpeedDialItem(
    visible: Boolean,
    label: String,
    icon: ImageVector,
    containerColor: Color,
    delayMillis: Int,
    onClick: () -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(180, delayMillis)) + scaleIn(
            initialScale = 0.7f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium
            )
        ),
        exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.8f)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.bounceClick(onClick = onClick)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 4.dp
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
            Surface(
                shape = CircleShape,
                color = containerColor,
                shadowElevation = 6.dp,
                modifier = Modifier.size(46.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyLibraryCard(
    onCreateBlank: () -> Unit,
    onOpenPdf: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(28.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.PictureAsPdf,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(48.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "No matching PDFs",
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Create a new PDF from a template or open one from your device.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = onCreateBlank) { Text("Create PDF") }
                TextButton(onClick = onOpenPdf) { Text("Open File") }
            }
        }
    }
}

@Composable
private fun TemplateStudioSheet(
    onCreate: (String, PdfTemplateType, Int) -> Unit
) {
    var selectedTemplate by remember { mutableStateOf(PdfTemplateType.LINED) }
    var docTitle by remember { mutableStateOf("Studio Notes") }
    var pageCount by remember { mutableIntStateOf(2) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 8.dp)
    ) {
        Text(
            text = "Create New PDF",
            style = MaterialTheme.typography.headlineMedium
        )
        Text(
            text = "Choose a paper style and page count",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(16.dp))

        OutlinedTextField(
            value = docTitle,
            onValueChange = { docTitle = it },
            label = { Text("Document Title") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(16.dp))

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(PdfTemplateType.entries) { template ->
                val selected = template == selectedTemplate
                val borderColor = if (selected) Color(template.accentHex) else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                val elevation by animateDpAsState(if (selected) 8.dp else 1.dp, label = "tplElev")

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    shadowElevation = elevation,
                    modifier = Modifier
                        .width(126.dp)
                        .border(if (selected) 2.5.dp else 1.dp, borderColor, RoundedCornerShape(16.dp))
                        .bounceClick { selectedTemplate = template }
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(72.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color.White)
                                .border(1.dp, Color(0xFFE2E8F0), RoundedCornerShape(10.dp))
                        ) {
                            TemplateMiniPreview(template)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = template.title,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = template.subtitle,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.alpha(0.85f)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Pages", style = MaterialTheme.typography.titleMedium)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .size(36.dp)
                        .bounceClick { if (pageCount > 1) pageCount-- }
                ) {
                    Box(contentAlignment = Alignment.Center) { Text("-", fontWeight = FontWeight.Bold) }
                }
                Text(
                    text = "$pageCount",
                    style = MaterialTheme.typography.titleMedium
                )
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .size(36.dp)
                        .bounceClick { if (pageCount < 20) pageCount++ }
                ) {
                    Box(contentAlignment = Alignment.Center) { Text("+", fontWeight = FontWeight.Bold) }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        Button(
            onClick = { onCreate(docTitle.ifBlank { selectedTemplate.title }, selectedTemplate, pageCount) },
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
        ) {
            Text("Create & Open in Studio", fontWeight = FontWeight.Bold)
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun TemplateMiniPreview(template: PdfTemplateType) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        when (template) {
            PdfTemplateType.BLANK -> Unit
            PdfTemplateType.LINED -> {
                drawLine(Color(0xFFFDA4AF), Offset(size.width * 0.16f, 0f), Offset(size.width * 0.16f, size.height), 1.5f)
                var y = size.height * 0.2f
                while (y < size.height * 0.9f) {
                    drawLine(Color(0xFFCBD5E1), Offset(0f, y), Offset(size.width, y), 1f)
                    y += size.height * 0.12f
                }
            }
            PdfTemplateType.GRID -> {
                val step = size.width / 8f
                var x = step
                while (x < size.width) {
                    drawLine(Color(0xFFE2E8F0), Offset(x, 0f), Offset(x, size.height), 1f)
                    x += step
                }
                var y = step
                while (y < size.height) {
                    drawLine(Color(0xFFE2E8F0), Offset(0f, y), Offset(size.width, y), 1f)
                    y += step
                }
            }
            PdfTemplateType.CORNELL -> {
                drawLine(Color(0xFF6366F1), Offset(0f, size.height * 0.18f), Offset(size.width, size.height * 0.18f), 2f)
                drawLine(Color(0xFF6366F1), Offset(0f, size.height * 0.78f), Offset(size.width, size.height * 0.78f), 2f)
                drawLine(Color(0xFF6366F1), Offset(size.width * 0.3f, size.height * 0.18f), Offset(size.width * 0.3f, size.height * 0.78f), 2f)
            }
            PdfTemplateType.MINIMAL_COVER -> {
                drawRect(Color(0xFF6366F1), topLeft = Offset.Zero, size = androidx.compose.ui.geometry.Size(size.width * 0.08f, size.height))
                drawCircle(Color(0xFFE0E7FF), radius = size.width * 0.22f, center = Offset(size.width * 0.8f, size.height * 0.25f))
            }
        }
    }
}
