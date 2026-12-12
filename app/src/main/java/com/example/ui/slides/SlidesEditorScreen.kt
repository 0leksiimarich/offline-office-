package com.example.ui.slides

import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.SlideElement
import com.example.data.model.SlideElementKind
import com.example.data.model.SlideLayout
import com.example.data.model.SlidePage
import com.example.data.model.SlideShapeType
import com.example.data.model.SlideTransition
import com.example.data.model.SlidesDocument
import com.example.data.model.TextAlignMode
import com.example.data.storage.ExportFormat
import com.example.engine.common.XmlHelpers
import com.example.ui.theme.SlidesAmber
import kotlin.math.roundToInt

private val SlideBgColors = listOf(
    "#FFFFFF", "#F8FAFC", "#FEF3C7", "#DBEAFE",
    "#D1FAE5", "#1E293B", "#1B385A", "#0F172A"
)

private val ElementColors = listOf(
    "#121826", "#FFFFFF", "#1B385A", "#2563EB",
    "#059669", "#EA580C", "#DC2626", "#7C3AED"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SlidesEditorScreen(
    viewModel: SlidesViewModel,
    onNavigateBack: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var pendingExportFormat by remember { mutableStateOf<ExportFormat?>(null) }
    var showExportMenu by remember { mutableStateOf(false) }
    var showLayoutMenu by remember { mutableStateOf(false) }
    var showTransitionMenu by remember { mutableStateOf(false) }
    var showShapeMenu by remember { mutableStateOf(false) }
    var showBgColorDialog by remember { mutableStateOf(false) }
    var showElementColorDialog by remember { mutableStateOf(false) }
    var showEditTextDialog by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showAddSlideLayoutMenu by remember { mutableStateOf(false) }
    var isPresenting by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        val fmt = pendingExportFormat
        pendingExportFormat = null
        if (uri != null && fmt != null) {
            viewModel.exportToUri(fmt, uri)
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.addImageElementFromUri(uri)
        }
    }

    LaunchedEffect(toastMessage) {
        toastMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearToast()
        }
    }

    DisposableEffect(Unit) {
        onDispose { viewModel.saveBlockingOnExit() }
    }

    val readyState = uiState as? SlidesUiState.Ready
    if (isPresenting && readyState != null) {
        FullscreenPresentationOverlay(
            document = readyState.document,
            initialIndex = readyState.activeSlideIndex,
            onExit = { isPresenting = false }
        )
        return
    }

    BackHandler {
        viewModel.saveBlockingOnExit()
        onNavigateBack()
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(
                        onClick = {
                            viewModel.saveBlockingOnExit()
                            onNavigateBack()
                        },
                        modifier = Modifier.testTag("slides_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                    }
                },
                title = {
                    Column(
                        modifier = Modifier.clickable(enabled = readyState != null) {
                            showRenameDialog = true
                        }
                    ) {
                        Text(
                            text = readyState?.document?.title ?: "Slides",
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (readyState != null) {
                            Text(
                                text = readyState.saveStatus,
                                style = MaterialTheme.typography.labelSmall,
                                color = SlidesAmber
                            )
                        }
                    }
                },
                actions = {
                    if (readyState != null) {
                        IconButton(
                            onClick = { isPresenting = true },
                            modifier = Modifier.testTag("slides_present_button")
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = "Показ презентації", tint = SlidesAmber)
                        }
                        Box {
                            IconButton(
                                onClick = { showExportMenu = true },
                                modifier = Modifier.testTag("slides_export_menu")
                            ) {
                                Icon(Icons.Filled.FileDownload, contentDescription = "Експорт")
                            }
                            DropdownMenu(
                                expanded = showExportMenu,
                                onDismissRequest = { showExportMenu = false }
                            ) {
                                listOf(ExportFormat.PPTX, ExportFormat.PDF).forEach { fmt ->
                                    DropdownMenuItem(
                                        text = { Text("Експорт у ${fmt.labelUk}") },
                                        onClick = {
                                            showExportMenu = false
                                            pendingExportFormat = fmt
                                            exportLauncher.launch("${readyState.document.title}.${fmt.extension}")
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        when (val state = uiState) {
            SlidesUiState.Loading -> {
                Box(Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            is SlidesUiState.Error -> {
                Box(Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                    Text(state.message, color = MaterialTheme.colorScheme.error)
                }
            }
            is SlidesUiState.Ready -> {
                val activeSlide = state.document.slides.getOrElse(state.activeSlideIndex) {
                    state.document.slides.first()
                }
                val selectedEl = activeSlide.elements.find { it.id == state.selectedElementId }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // Classic Slide & Object Toolbar
                    Surface(color = MaterialTheme.colorScheme.surface) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            SlidesToolbarButton(
                                icon = Icons.Filled.TextFields,
                                label = "Текст",
                                onClick = { viewModel.addTextElement() },
                                modifier = Modifier.testTag("slides_add_text")
                            )
                            Box {
                                SlidesToolbarButton(
                                    icon = Icons.Filled.Category,
                                    label = "Фігура",
                                    onClick = { showShapeMenu = true },
                                    modifier = Modifier.testTag("slides_add_shape")
                                )
                                DropdownMenu(expanded = showShapeMenu, onDismissRequest = { showShapeMenu = false }) {
                                    SlideShapeType.entries.forEach { shape ->
                                        DropdownMenuItem(
                                            text = { Text(shape.labelUk) },
                                            onClick = {
                                                showShapeMenu = false
                                                viewModel.addShapeElement(shape)
                                            }
                                        )
                                    }
                                }
                            }
                            SlidesToolbarButton(
                                icon = Icons.Filled.Image,
                                label = "Фото",
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                modifier = Modifier.testTag("slides_add_image")
                            )
                            VerticalDivider(modifier = Modifier.height(22.dp).padding(horizontal = 4.dp))
                            Box {
                                SlidesToolbarButton(
                                    icon = Icons.Filled.Dashboard,
                                    label = "Макет",
                                    onClick = { showLayoutMenu = true }
                                )
                                DropdownMenu(expanded = showLayoutMenu, onDismissRequest = { showLayoutMenu = false }) {
                                    SlideLayout.entries.forEach { layout ->
                                        DropdownMenuItem(
                                            text = { Text(layout.labelUk) },
                                            onClick = {
                                                showLayoutMenu = false
                                                viewModel.applyLayoutToActiveSlide(layout)
                                            }
                                        )
                                    }
                                }
                            }
                            Box {
                                SlidesToolbarButton(
                                    icon = Icons.Filled.Animation,
                                    label = activeSlide.transition.labelUk,
                                    onClick = { showTransitionMenu = true }
                                )
                                DropdownMenu(expanded = showTransitionMenu, onDismissRequest = { showTransitionMenu = false }) {
                                    SlideTransition.entries.forEach { tr ->
                                        DropdownMenuItem(
                                            text = { Text(tr.labelUk) },
                                            onClick = {
                                                showTransitionMenu = false
                                                viewModel.setSlideTransition(tr)
                                            }
                                        )
                                    }
                                }
                            }
                            SlidesToolbarButton(
                                icon = Icons.Filled.ColorLens,
                                label = "Фон",
                                onClick = { showBgColorDialog = true }
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // Selected element quick controls
                    if (selectedEl != null) {
                        Surface(
                            color = SlidesAmber.copy(alpha = 0.08f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                if (selectedEl.kind != SlideElementKind.IMAGE) {
                                    SlidesToolbarButton(
                                        icon = Icons.Filled.Edit,
                                        label = "Текст",
                                        onClick = { showEditTextDialog = true }
                                    )
                                    IconButton(onClick = { viewModel.toggleSelectedBold() }, modifier = Modifier.size(34.dp)) {
                                        Icon(Icons.Filled.FormatBold, "Жирний", tint = if (selectedEl.bold) SlidesAmber else MaterialTheme.colorScheme.onSurface)
                                    }
                                    IconButton(onClick = { viewModel.toggleSelectedItalic() }, modifier = Modifier.size(34.dp)) {
                                        Icon(Icons.Filled.FormatItalic, "Курсив", tint = if (selectedEl.italic) SlidesAmber else MaterialTheme.colorScheme.onSurface)
                                    }
                                    TextButton(onClick = { viewModel.adjustSelectedFontSize(-2f) }) { Text("A-") }
                                    TextButton(onClick = { viewModel.adjustSelectedFontSize(2f) }) { Text("A+") }
                                    SlidesToolbarButton(
                                        icon = Icons.Filled.ColorLens,
                                        label = "Колір",
                                        onClick = { showElementColorDialog = true }
                                    )
                                }
                                IconButton(onClick = { viewModel.deleteSelectedElement() }, modifier = Modifier.size(34.dp)) {
                                    Icon(Icons.Filled.DeleteOutline, "Видалити об'єкт", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }

                    // Main 16:9 Interactive Slide Canvas
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.background)
                            .padding(14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        InteractiveSlideCanvas(
                            slide = activeSlide,
                            selectedElementId = state.selectedElementId,
                            editable = true,
                            onSelectElement = { viewModel.selectElement(it) },
                            onDoubleTapElement = {
                                viewModel.selectElement(it)
                                val el = activeSlide.elements.find { e -> e.id == it }
                                if (el != null && el.kind != SlideElementKind.IMAGE) {
                                    showEditTextDialog = true
                                }
                            },
                            onMoveElement = { id, dx, dy -> viewModel.moveElement(id, dx, dy) },
                            onResizeElement = { id, dw, dh -> viewModel.resizeElement(id, dw, dh) }
                        )
                    }

                    // Slide Deck Controls + Filmstrip
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Surface(
                        color = MaterialTheme.colorScheme.surface
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Слайд ${state.activeSlideIndex + 1} з ${state.document.slides.size}",
                                    style = MaterialTheme.typography.labelLarge
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Box {
                                        TextButton(
                                            onClick = { showAddSlideLayoutMenu = true },
                                            modifier = Modifier.testTag("slides_add_slide")
                                        ) {
                                            Icon(Icons.Filled.Add, null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Слайд")
                                        }
                                        DropdownMenu(
                                            expanded = showAddSlideLayoutMenu,
                                            onDismissRequest = { showAddSlideLayoutMenu = false }
                                        ) {
                                            SlideLayout.entries.forEach { layout ->
                                                DropdownMenuItem(
                                                    text = { Text(layout.labelUk) },
                                                    onClick = {
                                                        showAddSlideLayoutMenu = false
                                                        viewModel.addSlide(layout)
                                                    }
                                                )
                                            }
                                        }
                                    }
                                    IconButton(
                                        onClick = { viewModel.duplicateActiveSlide() },
                                        modifier = Modifier.testTag("slides_duplicate_slide")
                                    ) {
                                        Icon(Icons.Filled.ContentCopy, "Дублювати слайд")
                                    }
                                    IconButton(
                                        onClick = { viewModel.deleteActiveSlide() },
                                        modifier = Modifier.testTag("slides_delete_slide")
                                    ) {
                                        Icon(Icons.Filled.DeleteOutline, "Видалити слайд")
                                    }
                                }
                            }

                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                itemsIndexed(state.document.slides, key = { _, s -> s.id }) { idx, slide ->
                                    val isSelected = idx == state.activeSlideIndex
                                    Card(
                                        modifier = Modifier
                                            .width(120.dp)
                                            .aspectRatio(16f / 9f)
                                            .clickable { viewModel.selectSlide(idx) }
                                            .testTag("slide_thumb_$idx"),
                                        border = BorderStroke(
                                            width = if (isSelected) 2.5.dp else 1.dp,
                                            color = if (isSelected) SlidesAmber else MaterialTheme.colorScheme.outlineVariant
                                        ),
                                        colors = CardDefaults.cardColors(
                                            containerColor = Color(XmlHelpers.parseColorSafe(slide.backgroundColorHex, android.graphics.Color.WHITE))
                                        )
                                    ) {
                                        Box(modifier = Modifier.fillMaxSize().padding(6.dp)) {
                                            Text(
                                                text = slide.elements.firstOrNull { it.text.isNotBlank() }?.text ?: "Слайд ${idx + 1}",
                                                fontSize = 9.sp,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                color = if (slide.backgroundColorHex.equals("#1E293B", true) ||
                                                    slide.backgroundColorHex.equals("#1B385A", true) ||
                                                    slide.backgroundColorHex.equals("#0F172A", true)
                                                ) Color.White else Color(0xFF121826),
                                                modifier = Modifier.align(Alignment.Center)
                                            )
                                            Surface(
                                                color = Color.Black.copy(alpha = 0.55f),
                                                shape = RoundedCornerShape(4.dp),
                                                modifier = Modifier.align(Alignment.BottomEnd)
                                            ) {
                                                Text(
                                                    text = "${idx + 1}",
                                                    color = Color.White,
                                                    fontSize = 9.sp,
                                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Dialogs
                if (showBgColorDialog) {
                    ColorPickerDialog(
                        title = "Колір фону слайда",
                        colors = SlideBgColors,
                        selectedHex = activeSlide.backgroundColorHex,
                        onSelect = {
                            viewModel.setSlideBackground(it)
                            showBgColorDialog = false
                        },
                        onDismiss = { showBgColorDialog = false }
                    )
                }

                if (showElementColorDialog && selectedEl != null) {
                    ColorPickerDialog(
                        title = if (selectedEl.kind == SlideElementKind.SHAPE) "Колір фігури" else "Колір тексту",
                        colors = ElementColors,
                        selectedHex = if (selectedEl.kind == SlideElementKind.SHAPE) selectedEl.fillColorHex else selectedEl.textColorHex,
                        onSelect = {
                            if (selectedEl.kind == SlideElementKind.SHAPE) {
                                viewModel.setSelectedFillColor(it)
                            } else {
                                viewModel.setSelectedTextColor(it)
                            }
                            showElementColorDialog = false
                        },
                        onDismiss = { showElementColorDialog = false }
                    )
                }

                if (showEditTextDialog && selectedEl != null) {
                    var txt by remember(selectedEl.id) { mutableStateOf(selectedEl.text) }
                    AlertDialog(
                        onDismissRequest = { showEditTextDialog = false },
                        title = { Text("Текст елемента") },
                        text = {
                            OutlinedTextField(
                                value = txt,
                                onValueChange = { txt = it },
                                minLines = 3,
                                maxLines = 6,
                                modifier = Modifier.fillMaxWidth()
                            )
                        },
                        confirmButton = {
                            Button(onClick = {
                                viewModel.updateSelectedText(txt)
                                showEditTextDialog = false
                            }) { Text("Готово") }
                        },
                        dismissButton = {
                            TextButton(onClick = { showEditTextDialog = false }) { Text("Скасувати") }
                        }
                    )
                }

                if (showRenameDialog) {
                    var titleInput by remember(state.document.title) { mutableStateOf(state.document.title) }
                    AlertDialog(
                        onDismissRequest = { showRenameDialog = false },
                        title = { Text("Назва презентації") },
                        text = {
                            OutlinedTextField(value = titleInput, onValueChange = { titleInput = it }, singleLine = true)
                        },
                        confirmButton = {
                            Button(onClick = {
                                viewModel.renameTitle(titleInput)
                                showRenameDialog = false
                            }) { Text("Зберегти") }
                        },
                        dismissButton = {
                            TextButton(onClick = { showRenameDialog = false }) { Text("Скасувати") }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun SlidesToolbarButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .clickable { onClick() }
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun InteractiveSlideCanvas(
    slide: SlidePage,
    selectedElementId: String?,
    editable: Boolean,
    onSelectElement: (String?) -> Unit,
    onDoubleTapElement: (String) -> Unit,
    onMoveElement: (String, Float, Float) -> Unit,
    onResizeElement: (String, Float, Float) -> Unit
) {
    val bgColor = Color(XmlHelpers.parseColorSafe(slide.backgroundColorHex, android.graphics.Color.WHITE))
    val density = LocalDensity.current

    Card(
        modifier = Modifier
            .aspectRatio(16f / 9f, matchHeightConstraintsFirst = true)
            .pointerInput(editable) {
                if (editable) {
                    detectTapGestures { onSelectElement(null) }
                }
            },
        shape = RoundedCornerShape(8.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(bgColor)
        ) {
            val canvasW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
            val canvasH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
            val scaleFactor = (canvasW / 960f).coerceIn(0.32f, 1.4f)

            slide.elements.forEach { el ->
                val isSelected = editable && el.id == selectedElementId
                val leftPx = (el.xPercent * canvasW).roundToInt()
                val topPx = (el.yPercent * canvasH).roundToInt()
                val widthDp = with(density) { (el.widthPercent * canvasW).toDp() }
                val heightDp = with(density) { (el.heightPercent * canvasH).toDp() }

                Box(
                    modifier = Modifier
                        .offset { IntOffset(leftPx, topPx) }
                        .size(widthDp, heightDp)
                        .then(
                            if (isSelected) {
                                Modifier.border(2.dp, SlidesAmber, RoundedCornerShape(4.dp))
                            } else Modifier
                        )
                        .pointerInput(el.id, editable) {
                            if (editable) {
                                detectTapGestures(
                                    onTap = { onSelectElement(el.id) },
                                    onDoubleTap = { onDoubleTapElement(el.id) }
                                )
                            }
                        }
                        .pointerInput(el.id, editable) {
                            if (editable) {
                                detectDragGestures { change, dragAmount ->
                                    change.consume()
                                    onSelectElement(el.id)
                                    onMoveElement(el.id, dragAmount.x / canvasW, dragAmount.y / canvasH)
                                }
                            }
                        }
                ) {
                    SlideElementContent(el = el, textScale = scaleFactor)

                    if (isSelected) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(16.dp)
                                .background(Color.White, RoundedCornerShape(2.dp))
                                .border(2.dp, SlidesAmber, RoundedCornerShape(2.dp))
                                .pointerInput(el.id) {
                                    detectDragGestures { change, dragAmount ->
                                        change.consume()
                                        onResizeElement(el.id, dragAmount.x / canvasW, dragAmount.y / canvasH)
                                    }
                                }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SlideElementContent(el: SlideElement, textScale: Float) {
    when (el.kind) {
        SlideElementKind.IMAGE -> {
            val bmp = remember(el.imagePath) {
                el.imagePath?.let { BitmapFactory.decodeFile(it)?.asImageBitmap() }
            }
            if (bmp != null) {
                Image(
                    bitmap = bmp,
                    contentDescription = "Зображення слайда",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        SlideElementKind.SHAPE -> {
            val fill = Color(XmlHelpers.parseColorSafe(el.fillColorHex, android.graphics.Color.parseColor("#2563EB")))
            val stroke = Color(XmlHelpers.parseColorSafe(el.strokeColorHex, android.graphics.Color.parseColor("#1E40AF")))
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    when (el.shapeType) {
                        SlideShapeType.RECTANGLE -> {
                            drawRect(fill)
                            drawRect(stroke, style = Stroke(width = 3f))
                        }
                        SlideShapeType.ROUNDED_RECT -> {
                            drawRoundRect(fill, cornerRadius = androidx.compose.ui.geometry.CornerRadius(16f, 16f))
                            drawRoundRect(stroke, cornerRadius = androidx.compose.ui.geometry.CornerRadius(16f, 16f), style = Stroke(width = 3f))
                        }
                        SlideShapeType.OVAL -> {
                            drawOval(fill)
                            drawOval(stroke, style = Stroke(width = 3f))
                        }
                        SlideShapeType.TRIANGLE -> {
                            val p = Path().apply {
                                moveTo(size.width / 2f, 0f)
                                lineTo(size.width, size.height)
                                lineTo(0f, size.height)
                                close()
                            }
                            drawPath(p, fill)
                            drawPath(p, stroke, style = Stroke(width = 3f))
                        }
                        SlideShapeType.ARROW_RIGHT -> {
                            val p = Path().apply {
                                val headX = size.width * 0.65f
                                moveTo(0f, size.height * 0.28f)
                                lineTo(headX, size.height * 0.28f)
                                lineTo(headX, 0f)
                                lineTo(size.width, size.height / 2f)
                                lineTo(headX, size.height)
                                lineTo(headX, size.height * 0.72f)
                                lineTo(0f, size.height * 0.72f)
                                close()
                            }
                            drawPath(p, fill)
                            drawPath(p, stroke, style = Stroke(width = 3f))
                        }
                    }
                }
                if (el.text.isNotEmpty()) {
                    Text(
                        text = el.text,
                        color = Color(XmlHelpers.parseColorSafe(el.textColorHex, android.graphics.Color.WHITE)),
                        fontSize = (el.fontSizeSp * textScale).sp,
                        fontWeight = if (el.bold) FontWeight.Bold else FontWeight.Normal,
                        fontStyle = if (el.italic) FontStyle.Italic else FontStyle.Normal,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(6.dp)
                    )
                }
            }
        }
        SlideElementKind.TEXT -> {
            val align = when (el.align) {
                TextAlignMode.START -> TextAlign.Start
                TextAlignMode.CENTER -> TextAlign.Center
                TextAlignMode.END -> TextAlign.End
                TextAlignMode.JUSTIFY -> TextAlign.Justify
            }
            Text(
                text = el.text,
                color = Color(XmlHelpers.parseColorSafe(el.textColorHex, android.graphics.Color.parseColor("#121826"))),
                fontSize = (el.fontSizeSp * textScale).sp,
                fontWeight = if (el.bold) FontWeight.Bold else FontWeight.Normal,
                fontStyle = if (el.italic) FontStyle.Italic else FontStyle.Normal,
                textAlign = align,
                lineHeight = (el.fontSizeSp * textScale * 1.25f).sp,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(4.dp)
            )
        }
    }
}

@Composable
private fun ColorPickerDialog(
    title: String,
    colors: List<String>,
    selectedHex: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                colors.forEach { hex ->
                    val c = Color(XmlHelpers.parseColorSafe(hex))
                    val selected = hex.equals(selectedHex, ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(c)
                            .border(
                                width = if (selected) 3.dp else 1.dp,
                                color = if (selected) SlidesAmber else Color.Gray,
                                shape = CircleShape
                            )
                            .clickable { onSelect(hex) }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Закрити") }
        }
    )
}

@Composable
private fun FullscreenPresentationOverlay(
    document: SlidesDocument,
    initialIndex: Int,
    onExit: () -> Unit
) {
    var index by remember { mutableIntStateOf(initialIndex.coerceIn(0, document.slides.lastIndex)) }
    val currentSlide = document.slides.getOrElse(index) { document.slides.first() }

    BackHandler { onExit() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .safeDrawingPadding()
    ) {
        AnimatedContent(
            targetState = index,
            transitionSpec = {
                val tr = document.slides.getOrNull(targetState)?.transition ?: SlideTransition.FADE
                when (tr) {
                    SlideTransition.NONE -> ContentTransform(fadeIn(), fadeOut())
                    SlideTransition.FADE -> fadeIn() togetherWith fadeOut()
                    SlideTransition.SLIDE -> {
                        val forward = targetState >= initialState
                        slideInHorizontally { if (forward) it else -it } togetherWith
                            slideOutHorizontally { if (forward) -it else it }
                    }
                    SlideTransition.ZOOM -> (scaleIn(initialScale = 0.85f) + fadeIn()) togetherWith
                        (scaleOut(targetScale = 1.1f) + fadeOut())
                }
            },
            label = "presentation_slide",
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
                .clickable {
                    if (index < document.slides.lastIndex) index++
                }
        ) { targetIdx ->
            val slide = document.slides.getOrElse(targetIdx) { currentSlide }
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                InteractiveSlideCanvas(
                    slide = slide,
                    selectedElementId = null,
                    editable = false,
                    onSelectElement = {},
                    onDoubleTapElement = {},
                    onMoveElement = { _, _, _ -> },
                    onResizeElement = { _, _, _ -> }
                )
            }
        }

        // Controls bar
        Surface(
            color = Color.Black.copy(alpha = 0.65f),
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 18.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = { if (index > 0) index-- },
                    enabled = index > 0
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Попередній", tint = Color.White)
                }
                Text(
                    text = "${index + 1} / ${document.slides.size}",
                    color = Color.White,
                    style = MaterialTheme.typography.labelLarge
                )
                IconButton(
                    onClick = { if (index < document.slides.lastIndex) index++ },
                    enabled = index < document.slides.lastIndex
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, "Наступний", tint = Color.White)
                }
                IconButton(
                    onClick = onExit,
                    modifier = Modifier.testTag("presentation_exit_button")
                ) {
                    Icon(Icons.Filled.Close, "Вийти", tint = Color.White)
                }
            }
        }
    }
}
