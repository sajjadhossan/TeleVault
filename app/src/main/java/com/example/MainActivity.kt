package com.example

import android.Manifest
import android.os.Bundle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.FragmentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.CloudQueue
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.local.OfflineCryptoManager
import com.example.data.local.RoomLocalVaultDataSource
import com.example.data.local.VaultDatabase
import com.example.data.local.VaultPreferences
import com.example.data.model.UiState
import com.example.data.model.VaultFile
import com.example.data.repository.VaultRepository
import com.example.data.telegram.TdAuthState
import com.example.data.telegram.TdLibClientManager
import com.example.data.telegram.TelegramAccountInfo
import com.example.data.telegram.TelegramAuthService
import com.example.domain.FileScannerEngine
import com.example.ui.auth.TelegramLoginScreen
import com.example.ui.components.OfflinePinLockOverlay
import com.example.ui.screens.CloudFileManagerScreen
import com.example.ui.screens.ExplorerScreen
import com.example.ui.screens.FileViewerScreen
import com.example.ui.screens.FormatConversionUtilityScreen
import com.example.ui.screens.GalleryScreen
import com.example.ui.screens.OfflineCacheManagerScreen
import com.example.ui.screens.ScannerStudioScreen
import com.example.ui.screens.TelegramCloudScreen
import com.example.ui.screens.ToolsHubScreen
import com.example.ui.theme.TeleVaultTheme
import com.example.viewmodel.TelegramAuthViewModel
import com.example.viewmodel.VaultViewModel
import com.google.firebase.firestore.FirebaseFirestore

import android.app.PictureInPictureParams
import android.content.res.Configuration
import android.os.Build
import android.util.Rational
import com.example.data.media.VaultPlaybackManager

object VaultRoutes {
    const val ROUTE_EXPLORER = "explorer"
    const val ROUTE_GALLERY = "gallery"
    const val ROUTE_SCANNER = "scanner"
    const val ROUTE_STUDIO = "studio"
    const val ROUTE_CLOUD = "cloud"
    const val ROUTE_VIEWER = "viewer"
    const val ROUTE_CACHE_MANAGER = "cache_manager"
    const val ROUTE_FORMAT_CONVERTER = "format_converter"
    const val ROUTE_CLOUD_FILE_MANAGER = "cloud_file_manager"
    const val ROUTE_CLOUD_TRASH_BIN = "cloud_trash_bin"
}

private data class NavTabItem(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TeleVaultRoot()
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        VaultPlaybackManager.setInPipMode(isInPictureInPictureMode)
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        val playback = VaultPlaybackManager.playbackState.value
        if (playback != null && playback.isVideo && playback.isPlaying) {
            enterPipMode()
        }
    }

    fun enterPipMode() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                val params = PictureInPictureParams.Builder()
                    .setAspectRatio(Rational(16, 9))
                    .build()
                enterPictureInPictureMode(params)
            }
        }
    }
}

@Composable
fun TeleVaultRoot() {
    val context = LocalContext.current
    val tdLibManager = remember(context) { TdLibClientManager.getInstance(context) }
    val authService = remember(context) { TelegramAuthService.getInstance(context) }
    val authState by authService.authState.collectAsStateWithLifecycle()

    // Immediate app-opening permission request (Camera, Notifications, Media, Storage)
    val permissionsToRequest = remember {
        val list = mutableListOf(
            Manifest.permission.CAMERA,
            Manifest.permission.POST_NOTIFICATIONS
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            list.add(Manifest.permission.READ_MEDIA_IMAGES)
            list.add(Manifest.permission.READ_MEDIA_VIDEO)
            list.add(Manifest.permission.READ_MEDIA_AUDIO)
        } else {
            list.add(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
        list.toTypedArray()
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { /* permissions granted/handled */ }

    LaunchedEffect(Unit) {
        permissionLauncher.launch(permissionsToRequest)
    }

    LaunchedEffect(authService) {
        authService.initializeSession()
    }

    when (val current = authState) {
        is TdAuthState.Ready -> {
            key(current.account.ownerKey) {
                AuthenticatedTeleVaultShell(
                    telegramAccount = current.account,
                    tdLibManager = tdLibManager,
                    authService = authService
                )
            }
        }
        else -> {
            val authViewModel: TelegramAuthViewModel = viewModel(
                factory = viewModelFactory {
                    initializer { TelegramAuthViewModel(authService) }
                }
            )
            TeleVaultTheme(darkTheme = true) {
                TelegramLoginScreen(viewModel = authViewModel)
            }
        }
    }
}

@Composable
private fun AuthenticatedTeleVaultShell(
    telegramAccount: TelegramAccountInfo,
    tdLibManager: TdLibClientManager,
    authService: TelegramAuthService
) {
    val viewModel: VaultViewModel = viewModel(
        key = telegramAccount.ownerKey,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val firestore = FirebaseFirestore.getInstance(databaseId)
                val localDb = VaultDatabase.getInstance(app)
                val localDataSource = RoomLocalVaultDataSource(localDb.vaultDao())
                val prefs = VaultPreferences(app)
                val crypto = OfflineCryptoManager()
                val scanner = FileScannerEngine(app, crypto)
                val repo = VaultRepository(
                    db = firestore,
                    localDataSource = localDataSource,
                    preferences = prefs,
                    scannerEngine = scanner,
                    telegramSyncClient = tdLibManager,
                    cryptoManager = crypto,
                    appContext = app,
                    telegramAccount = telegramAccount
                )
                VaultViewModel(
                    repository = repo,
                    telegramAccount = telegramAccount,
                    tdLibManager = tdLibManager,
                    authService = authService
                )
            }
        }
    )

    val securityPrefs by viewModel.securityPrefs.collectAsStateWithLifecycle()
    val vaultUnlocked by viewModel.vaultUnlocked.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val busyLabel by viewModel.busyLabel.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val filesState by viewModel.filesState.collectAsStateWithLifecycle()

    val isDark = securityPrefs.darkThemeOverride ?: isSystemInDarkTheme()
    val snackbarHostState = remember { SnackbarHostState() }
    val navController = rememberNavController()
    var activeViewingFile by remember { mutableStateOf<VaultFile?>(null) }

    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearSnackbar()
    }

    // Comprehensive startup permissions request for full device backup & gallery exploration
    val permissionsToRequest = remember {
        val list = mutableListOf(
            Manifest.permission.CAMERA,
            Manifest.permission.POST_NOTIFICATIONS
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            list.add(Manifest.permission.READ_MEDIA_IMAGES)
            list.add(Manifest.permission.READ_MEDIA_VIDEO)
            list.add(Manifest.permission.READ_MEDIA_AUDIO)
        } else {
            list.add(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
        list.toTypedArray()
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.rescanLocalVault()
    }

    LaunchedEffect(Unit) {
        permissionLauncher.launch(permissionsToRequest)
    }

    val navTabs = remember {
        listOf(
            NavTabItem(VaultRoutes.ROUTE_EXPLORER, R.string.nav_explorer, Icons.Filled.Folder, Icons.Outlined.Folder),
            NavTabItem(VaultRoutes.ROUTE_GALLERY, R.string.nav_gallery, Icons.Filled.PhotoLibrary, Icons.Outlined.PhotoLibrary),
            NavTabItem(VaultRoutes.ROUTE_SCANNER, R.string.nav_scanner, Icons.Filled.DocumentScanner, Icons.Outlined.DocumentScanner),
            NavTabItem(VaultRoutes.ROUTE_STUDIO, R.string.nav_tools, Icons.Filled.Build, Icons.Outlined.Build),
            NavTabItem(VaultRoutes.ROUTE_CLOUD, R.string.nav_cloud, Icons.Filled.CloudQueue, Icons.Outlined.CloudQueue)
        )
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: VaultRoutes.ROUTE_EXPLORER

    fun openFileInViewer(file: VaultFile) {
        activeViewingFile = file
        navController.navigate(VaultRoutes.ROUTE_VIEWER)
    }

    fun navigateTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    val isInPip by VaultPlaybackManager.isInPipMode.collectAsStateWithLifecycle()

    TeleVaultTheme(darkTheme = isDark) {
        if (securityPrefs.offlineLockEnabled && !vaultUnlocked && !securityPrefs.pinHash.isNullOrBlank()) {
            OfflinePinLockOverlay(onVerifyPin = { pin -> viewModel.unlockVaultWithPin(pin) })
            return@TeleVaultTheme
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavRail = maxWidth >= 680.dp && !isInPip
            val showChromeNav = currentRoute != VaultRoutes.ROUTE_VIEWER && !isInPip

            Scaffold(
                contentWindowInsets = if (isInPip) WindowInsets(0, 0, 0, 0) else WindowInsets.safeDrawing,
                snackbarHost = { if (!isInPip) SnackbarHost(snackbarHostState) },
                bottomBar = {
                    if (!useNavRail && showChromeNav) {
                        NavigationBar {
                            navTabs.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTab(tab.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.labelRes)
                                        )
                                    },
                                    label = { Text(stringResource(tab.labelRes)) },
                                    modifier = Modifier.testTag("nav_tab_${tab.route}")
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
                    if (useNavRail && showChromeNav) {
                        NavigationRail {
                            navTabs.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateTab(tab.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.labelRes),
                                            modifier = Modifier.size(22.dp)
                                        )
                                    },
                                    label = { Text(stringResource(tab.labelRes)) },
                                    modifier = Modifier.testTag("nav_rail_${tab.route}")
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f)) {
                        NavHost(
                            navController = navController,
                            startDestination = VaultRoutes.ROUTE_EXPLORER,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            composable(VaultRoutes.ROUTE_EXPLORER) {
                                ExplorerScreen(
                                    viewModel = viewModel,
                                    onOpenFile = ::openFileInViewer,
                                    onNavigateToCloud = { navigateTab(VaultRoutes.ROUTE_CLOUD) },
                                    onNavigateToScanner = { navigateTab(VaultRoutes.ROUTE_SCANNER) },
                                    onNavigateToCacheManager = { navController.navigate(VaultRoutes.ROUTE_CACHE_MANAGER) },
                                    onNavigateToConverter = { navController.navigate(VaultRoutes.ROUTE_FORMAT_CONVERTER) },
                                    onNavigateToCloudFileManager = { navController.navigate(VaultRoutes.ROUTE_CLOUD_FILE_MANAGER) }
                                )
                            }
                            composable(VaultRoutes.ROUTE_GALLERY) {
                                GalleryScreen(
                                    viewModel = viewModel,
                                    onOpenFile = ::openFileInViewer
                                )
                            }
                            composable(VaultRoutes.ROUTE_SCANNER) {
                                ScannerStudioScreen(
                                    viewModel = viewModel,
                                    onSavedAndOpen = ::openFileInViewer
                                )
                            }
                            composable(VaultRoutes.ROUTE_STUDIO) {
                                ToolsHubScreen(
                                    viewModel = viewModel,
                                    onOpenFile = ::openFileInViewer,
                                    onNavigateToConverter = { navController.navigate(VaultRoutes.ROUTE_FORMAT_CONVERTER) }
                                )
                            }
                            composable(VaultRoutes.ROUTE_CLOUD) {
                                TelegramCloudScreen(
                                    viewModel = viewModel,
                                    onNavigateToCloudFileManager = { navController.navigate(VaultRoutes.ROUTE_CLOUD_FILE_MANAGER) },
                                    onNavigateToTrashBin = { navController.navigate(VaultRoutes.ROUTE_CLOUD_TRASH_BIN) }
                                )
                            }
                            composable(VaultRoutes.ROUTE_VIEWER) {
                                val latestFile = (filesState as? UiState.Success)?.data
                                    ?.firstOrNull { it.id == activeViewingFile?.id }
                                    ?: activeViewingFile
                                if (latestFile != null) {
                                    FileViewerScreen(
                                        file = latestFile,
                                        viewModel = viewModel,
                                        onBack = { navController.popBackStack() },
                                        onOpenConverted = { converted ->
                                            activeViewingFile = converted
                                        }
                                    )
                                } else {
                                    LaunchedEffect(Unit) { navController.popBackStack() }
                                }
                            }
                            composable(VaultRoutes.ROUTE_CACHE_MANAGER) {
                                OfflineCacheManagerScreen(
                                    viewModel = viewModel,
                                    onOpenFile = ::openFileInViewer,
                                    onBack = { navController.popBackStack() }
                                )
                            }
                            composable(VaultRoutes.ROUTE_FORMAT_CONVERTER) {
                                FormatConversionUtilityScreen(
                                    viewModel = viewModel,
                                    onOpenFile = ::openFileInViewer,
                                    onBack = { navController.popBackStack() }
                                )
                            }
                            composable(VaultRoutes.ROUTE_CLOUD_FILE_MANAGER) {
                                CloudFileManagerScreen(
                                    viewModel = viewModel,
                                    onOpenFile = ::openFileInViewer,
                                    onBack = { navController.popBackStack() }
                                )
                            }
                            composable(VaultRoutes.ROUTE_CLOUD_TRASH_BIN) {
                                TelegramCloudTrashBinScreen(
                                    viewModel = viewModel,
                                    onBack = { navController.popBackStack() }
                                )
                            }
                        }

                        if (isBusy) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f),
                                tonalElevation = 6.dp,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = busyLabel ?: "Processing…",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    LinearProgressIndicator(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
