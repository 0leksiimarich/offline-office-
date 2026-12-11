package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.local.OfficeDocumentEntity
import com.example.data.model.DocumentType
import com.example.data.storage.ExportFormat
import com.example.ui.hub.CreateDocumentDialog
import com.example.ui.hub.FilesScreen
import com.example.ui.hub.HomeScreen
import com.example.ui.hub.MainViewModel
import com.example.ui.hub.SearchScreen
import com.example.ui.hub.SettingsScreen
import com.example.ui.sheets.SheetsEditorScreen
import com.example.ui.sheets.SheetsViewModel
import com.example.ui.slides.SlidesEditorScreen
import com.example.ui.slides.SlidesViewModel
import com.example.ui.theme.OfflineOfficeTheme
import com.example.ui.writer.WriterEditorScreen
import com.example.ui.writer.WriterViewModel

object Routes {
    const val HOME = "home"
    const val FILES = "files"
    const val SEARCH = "search"
    const val SETTINGS = "settings"
    const val WRITER = "writer/{docId}"
    const val SHEETS = "sheets/{docId}"
    const val SLIDES = "slides/{docId}"

    fun editorRoute(id: String, type: DocumentType): String = when (type) {
        DocumentType.WRITER -> "writer/$id"
        DocumentType.SHEETS -> "sheets/$id"
        DocumentType.SLIDES -> "slides/$id"
    }
}

private data class NavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val HubTabs = listOf(
    NavTab(Routes.HOME, "Головна", Icons.Filled.Home, Icons.Outlined.Home),
    NavTab(Routes.FILES, "Мої файли", Icons.Filled.Folder, Icons.Outlined.Folder),
    NavTab(Routes.SEARCH, "Пошук", Icons.Filled.Search, Icons.Outlined.Search),
    NavTab(Routes.SETTINGS, "Налаштування", Icons.Filled.Settings, Icons.Outlined.Settings)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as OfflineOfficeApp
        setContent {
            val mainViewModel: MainViewModel = viewModel(
                factory = MainViewModel.Factory(app.repository, app.settingsRepository)
            )
            val settings by mainViewModel.settings.collectAsStateWithLifecycle()

            OfflineOfficeTheme(themeMode = settings.themeMode) {
                OfflineOfficeRoot(app = app, mainViewModel = mainViewModel)
            }
        }
    }
}

@Composable
fun OfflineOfficeRoot(
    app: OfflineOfficeApp,
    mainViewModel: MainViewModel
) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val settings by mainViewModel.settings.collectAsStateWithLifecycle()
    val recentDocs by mainViewModel.recentDocuments.collectAsStateWithLifecycle()
    val filteredFiles by mainViewModel.filteredFiles.collectAsStateWithLifecycle()
    val selectedTypeFilter by mainViewModel.selectedTypeFilter.collectAsStateWithLifecycle()
    val sortOrder by mainViewModel.sortOrder.collectAsStateWithLifecycle()
    val searchQuery by mainViewModel.searchQuery.collectAsStateWithLifecycle()
    val searchTypeFilter by mainViewModel.searchTypeFilter.collectAsStateWithLifecycle()
    val searchResults by mainViewModel.searchResults.collectAsStateWithLifecycle()
    val statusMessage by mainViewModel.statusMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var createDialogType by remember { mutableStateOf<DocumentType?>(null) }
    var pendingExportDoc by remember { mutableStateOf<Pair<OfficeDocumentEntity, ExportFormat>?>(null) }

    val openExternalLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            mainViewModel.importExternalFile(uri) { id, type ->
                navController.navigate(Routes.editorRoute(id, type))
            }
        }
    }

    val exportDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        val pending = pendingExportDoc
        pendingExportDoc = null
        if (uri != null && pending != null) {
            mainViewModel.exportDocument(pending.first.id, pending.second, uri)
        }
    }

    val backupExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) mainViewModel.exportBackup(uri)
    }

    val backupRestoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) mainViewModel.restoreBackup(uri)
    }

    LaunchedEffect(statusMessage) {
        statusMessage?.let {
            snackbarHostState.showSnackbar(it)
            mainViewModel.clearStatusMessage()
        }
    }

    val isHubScreen = currentRoute in HubTabs.map { it.route }

    fun launchExternalOpen() {
        openExternalLauncher.launch(
            arrayOf(
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                "application/vnd.openxmlformats-officedocument.presentationml.presentation",
                "text/plain",
                "text/csv",
                "*/*"
            )
        )
    }

    fun launchDocumentExport(doc: OfficeDocumentEntity, format: ExportFormat) {
        pendingExportDoc = doc to format
        exportDocLauncher.launch("${doc.title}.${format.extension}")
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 680.dp && isHubScreen

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (isHubScreen && !useNavRail) {
                    NavigationBar {
                        HubTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(Routes.HOME) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                modifier = Modifier.testTag("nav_${tab.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        HubTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(Routes.HOME) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("rail_${tab.route}")
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = Routes.HOME,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                ) {
                    composable(Routes.HOME) {
                        HomeScreen(
                            recentDocs = recentDocs,
                            themeMode = settings.themeMode,
                            onToggleTheme = { mainViewModel.toggleQuickTheme() },
                            onCreateWithType = { type -> createDialogType = type },
                            onOpenExternalFile = { launchExternalOpen() },
                            onOpenDocument = { doc ->
                                navController.navigate(Routes.editorRoute(doc.id, doc.type))
                            },
                            onRenameDocument = { id, name -> mainViewModel.renameDocument(id, name) },
                            onDuplicateDocument = { id -> mainViewModel.duplicateDocument(id) },
                            onTogglePin = { id -> mainViewModel.togglePin(id) },
                            onDeleteDocument = { id -> mainViewModel.deleteDocument(id) },
                            onExportDocument = { doc, fmt -> launchDocumentExport(doc, fmt) },
                            onViewAllFiles = {
                                navController.navigate(Routes.FILES) {
                                    popUpTo(Routes.HOME) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        )
                    }

                    composable(Routes.FILES) {
                        FilesScreen(
                            files = filteredFiles,
                            selectedFilter = selectedTypeFilter,
                            sortOrder = sortOrder,
                            onSelectFilter = { mainViewModel.setTypeFilter(it) },
                            onChangeSortOrder = { mainViewModel.setSortOrder(it) },
                            onCreateNew = { createDialogType = selectedTypeFilter ?: DocumentType.WRITER },
                            onOpenExternal = { launchExternalOpen() },
                            onOpenDocument = { doc ->
                                navController.navigate(Routes.editorRoute(doc.id, doc.type))
                            },
                            onRenameDocument = { id, name -> mainViewModel.renameDocument(id, name) },
                            onDuplicateDocument = { id -> mainViewModel.duplicateDocument(id) },
                            onTogglePin = { id -> mainViewModel.togglePin(id) },
                            onDeleteDocument = { id -> mainViewModel.deleteDocument(id) },
                            onExportDocument = { doc, fmt -> launchDocumentExport(doc, fmt) }
                        )
                    }

                    composable(Routes.SEARCH) {
                        SearchScreen(
                            query = searchQuery,
                            typeFilter = searchTypeFilter,
                            results = searchResults,
                            onQueryChange = { mainViewModel.updateSearchQuery(it) },
                            onTypeFilterChange = { mainViewModel.setSearchTypeFilter(it) },
                            onOpenDocument = { doc ->
                                navController.navigate(Routes.editorRoute(doc.id, doc.type))
                            },
                            onRenameDocument = { id, name -> mainViewModel.renameDocument(id, name) },
                            onDuplicateDocument = { id -> mainViewModel.duplicateDocument(id) },
                            onTogglePin = { id -> mainViewModel.togglePin(id) },
                            onDeleteDocument = { id -> mainViewModel.deleteDocument(id) },
                            onExportDocument = { doc, fmt -> launchDocumentExport(doc, fmt) }
                        )
                    }

                    composable(Routes.SETTINGS) {
                        SettingsScreen(
                            settings = settings,
                            totalDocumentsCount = filteredFiles.size,
                            onSetThemeMode = { mainViewModel.setThemeMode(it) },
                            onSetAutoSaveEnabled = { mainViewModel.setAutoSaveEnabled(it) },
                            onSetAutoSaveInterval = { mainViewModel.setAutoSaveInterval(it) },
                            onSetDefaultFont = { mainViewModel.setDefaultFont(it) },
                            onSetShowPageNumbers = { mainViewModel.setShowPageNumbersByDefault(it) },
                            onCreateBackup = {
                                backupExportLauncher.launch("OfflineOffice_Backup.zip")
                            },
                            onRestoreBackup = {
                                backupRestoreLauncher.launch(arrayOf("application/zip", "*/*"))
                            }
                        )
                    }

                    composable(
                        route = Routes.WRITER,
                        arguments = listOf(navArgument("docId") { type = NavType.StringType })
                    ) { backStack ->
                        val docId = backStack.arguments?.getString("docId") ?: return@composable
                        val vm: WriterViewModel = viewModel(
                            key = "writer_$docId",
                            factory = WriterViewModel.Factory(docId, app.repository, app.settingsRepository)
                        )
                        WriterEditorScreen(
                            viewModel = vm,
                            onNavigateBack = { navController.popBackStack() }
                        )
                    }

                    composable(
                        route = Routes.SHEETS,
                        arguments = listOf(navArgument("docId") { type = NavType.StringType })
                    ) { backStack ->
                        val docId = backStack.arguments?.getString("docId") ?: return@composable
                        val vm: SheetsViewModel = viewModel(
                            key = "sheets_$docId",
                            factory = SheetsViewModel.Factory(docId, app.repository, app.settingsRepository)
                        )
                        SheetsEditorScreen(
                            viewModel = vm,
                            onNavigateBack = { navController.popBackStack() }
                        )
                    }

                    composable(
                        route = Routes.SLIDES,
                        arguments = listOf(navArgument("docId") { type = NavType.StringType })
                    ) { backStack ->
                        val docId = backStack.arguments?.getString("docId") ?: return@composable
                        val vm: SlidesViewModel = viewModel(
                            key = "slides_$docId",
                            factory = SlidesViewModel.Factory(docId, app.repository, app.settingsRepository)
                        )
                        SlidesEditorScreen(
                            viewModel = vm,
                            onNavigateBack = { navController.popBackStack() }
                        )
                    }
                }
            }
        }
    }

    createDialogType?.let { initialType ->
        CreateDocumentDialog(
            initialType = initialType,
            onDismiss = { createDialogType = null },
            onCreate = { selectedType, title ->
                createDialogType = null
                mainViewModel.createNewDocument(selectedType, title) { id, type ->
                    navController.navigate(Routes.editorRoute(id, type))
                }
            }
        )
    }
}
