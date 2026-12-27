package com.luminapdf.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.FileProvider
import com.luminapdf.app.ui.editor.PdfEditorScreen
import com.luminapdf.app.ui.editor.SignaturePadDialog
import com.luminapdf.app.ui.home.HomeScreen
import com.luminapdf.app.ui.theme.LuminaPdfTheme
import com.luminapdf.app.viewmodel.LuminaPdfViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: LuminaPdfViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (intent?.action == Intent.ACTION_VIEW && intent.data != null) {
            val uri = intent.data!!
            viewModel.openExternalPdfUri(uri, resolveDisplayName(uri))
        }

        setContent {
            LuminaPdfTheme {
                val homeState by viewModel.homeState.collectAsState()
                val editorState by viewModel.editorState.collectAsState()
                val snackbarHostState = remember { SnackbarHostState() }
                var showSignaturePad by remember { mutableStateOf(false) }

                LaunchedEffect(homeState.statusMessage) {
                    val msg = homeState.statusMessage
                    if (msg != null) {
                        snackbarHostState.showSnackbar(msg)
                        viewModel.clearStatusMessage()
                    }
                }

                val openPdfLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.OpenDocument()
                ) { uri ->
                    if (uri != null) {
                        viewModel.openExternalPdfUri(uri, resolveDisplayName(uri))
                    }
                }

                val pickImagesForPdfLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 15)
                ) { uris ->
                    if (uris.isNotEmpty()) {
                        viewModel.createFromImages("Photo Scan", uris)
                    }
                }

                val pickSingleImageLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.PickVisualMedia()
                ) { uri ->
                    if (uri != null) {
                        viewModel.placeImageFromUri(uri)
                    }
                }

                val exportPdfLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.CreateDocument("application/pdf")
                ) { uri ->
                    if (uri != null) {
                        viewModel.exportToUri(uri)
                    }
                }

                BackHandler(enabled = editorState.isOpen) {
                    viewModel.closeEditor()
                }

                Scaffold(
                    snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = innerPadding.calculateBottomPadding() * 0f)
                    ) {
                        AnimatedContent(
                            targetState = editorState.isOpen,
                            transitionSpec = {
                                (fadeIn(tween(260)) + scaleIn(initialScale = 0.96f, animationSpec = tween(260)))
                                    .togetherWith(fadeOut(tween(200)) + scaleOut(targetScale = 0.96f, animationSpec = tween(200)))
                            },
                            label = "homeEditorTransition"
                        ) { inEditor ->
                            if (!inEditor) {
                                HomeScreen(
                                    state = homeState,
                                    onSearchChange = viewModel::updateSearchQuery,
                                    onOpenDocument = viewModel::openDocument,
                                    onDeleteDocument = viewModel::deleteDocument,
                                    onCreateTemplate = viewModel::createFromTemplate,
                                    onPickPdfToOpen = {
                                        openPdfLauncher.launch(arrayOf("application/pdf"))
                                    },
                                    onPickImagesToPdf = {
                                        pickImagesForPdfLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    }
                                )
                            } else {
                                PdfEditorScreen(
                                    state = editorState,
                                    onBack = viewModel::closeEditor,
                                    onSelectPage = viewModel::selectPage,
                                    onSelectTool = viewModel::selectTool,
                                    onSelectColor = viewModel::selectColor,
                                    onPenWidthChange = viewModel::setPenWidth,
                                    onHighlighterWidthChange = viewModel::setHighlighterWidth,
                                    onSelectShape = viewModel::selectShapeType,
                                    onToggleShapeFilled = viewModel::toggleShapeFilled,
                                    onSelectStamp = viewModel::selectStampType,
                                    onTextSizeChange = viewModel::setTextSize,
                                    onToggleTextBold = viewModel::toggleTextBold,
                                    onAddAnnotation = viewModel::addAnnotation,
                                    onUpdateTextAnnotation = viewModel::updateTextAnnotation,
                                    onRemoveAnnotation = viewModel::removeAnnotation,
                                    onUndo = viewModel::undo,
                                    onRedo = viewModel::redo,
                                    onAddPage = viewModel::addPage,
                                    onDuplicatePage = viewModel::duplicatePage,
                                    onRotatePage = viewModel::rotatePage,
                                    onDeletePage = viewModel::deletePage,
                                    onMovePage = viewModel::movePage,
                                    onOpenSignaturePad = { showSignaturePad = true },
                                    onPickImage = {
                                        pickSingleImageLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    onSave = { viewModel.saveDocument() },
                                    onExportPdf = {
                                        val safeName = editorState.title.replace(Regex("[^A-Za-z0-9._-]"), "_")
                                        exportPdfLauncher.launch("$safeName.pdf")
                                    },
                                    onSharePdf = {
                                        viewModel.prepareShareFile { file ->
                                            val shareUri = FileProvider.getUriForFile(
                                                this@MainActivity,
                                                "${packageName}.fileprovider",
                                                file
                                            )
                                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                type = "application/pdf"
                                                putExtra(Intent.EXTRA_STREAM, shareUri)
                                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                            }
                                            startActivity(Intent.createChooser(shareIntent, "Share PDF"))
                                        }
                                    }
                                )
                            }
                        }
                    }
                }

                if (showSignaturePad) {
                    SignaturePadDialog(
                        onDismiss = { showSignaturePad = false },
                        onConfirmSignature = { bmp ->
                            showSignaturePad = false
                            viewModel.saveSignatureAndPlace(bmp)
                        }
                    )
                }
            }
        }
    }

    private fun resolveDisplayName(uri: Uri): String? {
        return contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
        }
    }
}
