package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.document.CertificatePrintHelper
import com.example.ui.MainViewModel
import com.example.ui.MainViewModelFactory
import com.example.ui.UiEvent
import com.example.ui.screens.BackupRestoreScreen
import com.example.ui.screens.CertificatePreviewScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.RegistrationFormScreen
import com.example.ui.screens.RegistrationListScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.VivahRegisterTheme
import java.io.File

object AppRoutes {
    const val DASHBOARD = "dashboard"
    const val FORM = "form"
    const val LIST = "list"
    const val SEARCH = "search"
    const val PREVIEW = "preview/{recordId}"
    const val BACKUP = "backup"
    const val SETTINGS = "settings"

    fun previewRoute(recordId: Long): String = "preview/$recordId"
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            VivahRegisterTheme {
                VivahRegisterApp()
            }
        }
    }
}

@Composable
fun VivahRegisterApp(
    viewModel: MainViewModel = viewModel(
        factory = MainViewModelFactory(LocalContext.current.applicationContext as android.app.Application)
    )
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val totalCount by viewModel.totalCount.collectAsStateWithLifecycle()
    val allRegistrations by viewModel.allRegistrations.collectAsStateWithLifecycle()
    val filteredRegistrations by viewModel.filteredRegistrations.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val formState by viewModel.formState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.ShowMessage -> {
                    snackbarHostState.showSnackbar(event.message)
                }
                is UiEvent.OpenSavedRecord -> {
                    navController.navigate(AppRoutes.previewRoute(event.recordId)) {
                        popUpTo(AppRoutes.DASHBOARD)
                    }
                }
                is UiEvent.ShareFile -> {
                    shareGeneratedFile(context, event.file, event.mimeType, event.title)
                }
                is UiEvent.PrintPdf -> {
                    CertificatePrintHelper.printPdf(context, event.pdfFile, event.jobName)
                }
            }
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = AppRoutes.DASHBOARD,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            composable(AppRoutes.DASHBOARD) {
                DashboardScreen(
                    totalCount = totalCount,
                    registrations = allRegistrations,
                    onNewRegistration = {
                        viewModel.startNewRegistration()
                        navController.navigate(AppRoutes.FORM)
                    },
                    onOpenList = {
                        viewModel.updateSearchQuery("")
                        navController.navigate(AppRoutes.LIST)
                    },
                    onOpenSearch = {
                        viewModel.updateSearchQuery("")
                        navController.navigate(AppRoutes.SEARCH)
                    },
                    onEditRecord = { id ->
                        viewModel.loadRecordIntoFormById(id)
                        navController.navigate(AppRoutes.FORM)
                    },
                    onPreviewRecord = { id ->
                        navController.navigate(AppRoutes.previewRoute(id))
                    },
                    onGenerateWord = { rec -> viewModel.generateAndShareWord(rec) },
                    onGeneratePdf = { rec -> viewModel.generateAndSharePdf(rec) },
                    onPrintRecord = { rec -> viewModel.generateAndPrint(rec) },
                    onOpenBackupRestore = { navController.navigate(AppRoutes.BACKUP) },
                    onOpenSettings = { navController.navigate(AppRoutes.SETTINGS) }
                )
            }

            composable(AppRoutes.FORM) {
                RegistrationFormScreen(
                    formState = formState,
                    onUpdateField = viewModel::updateFormField,
                    onLoadSample95 = viewModel::loadSampleIntoForm,
                    onSave = viewModel::saveRegistration,
                    onBack = { navController.popBackStack() },
                    onNotifyError = { msg -> viewModel.notifyMessage(msg, isError = true) }
                )
            }

            composable(AppRoutes.LIST) {
                RegistrationListScreen(
                    title = "Registered Marriages",
                    searchQuery = searchQuery,
                    registrations = filteredRegistrations,
                    onSearchQueryChange = viewModel::updateSearchQuery,
                    onNewRegistration = {
                        viewModel.startNewRegistration()
                        navController.navigate(AppRoutes.FORM)
                    },
                    onPreview = { id -> navController.navigate(AppRoutes.previewRoute(id)) },
                    onEdit = { id ->
                        viewModel.loadRecordIntoFormById(id)
                        navController.navigate(AppRoutes.FORM)
                    },
                    onGenerateWord = { rec -> viewModel.generateAndShareWord(rec) },
                    onGeneratePdf = { rec -> viewModel.generateAndSharePdf(rec) },
                    onPrint = { rec -> viewModel.generateAndPrint(rec) },
                    onDuplicate = { rec -> viewModel.createDuplicateCopy(rec) },
                    onDelete = { id -> viewModel.deleteRegistration(id) },
                    onBack = { navController.popBackStack() }
                )
            }

            composable(AppRoutes.SEARCH) {
                RegistrationListScreen(
                    title = "Search Registration",
                    searchQuery = searchQuery,
                    registrations = filteredRegistrations,
                    onSearchQueryChange = viewModel::updateSearchQuery,
                    onNewRegistration = {
                        viewModel.startNewRegistration()
                        navController.navigate(AppRoutes.FORM)
                    },
                    onPreview = { id -> navController.navigate(AppRoutes.previewRoute(id)) },
                    onEdit = { id ->
                        viewModel.loadRecordIntoFormById(id)
                        navController.navigate(AppRoutes.FORM)
                    },
                    onGenerateWord = { rec -> viewModel.generateAndShareWord(rec) },
                    onGeneratePdf = { rec -> viewModel.generateAndSharePdf(rec) },
                    onPrint = { rec -> viewModel.generateAndPrint(rec) },
                    onDuplicate = { rec -> viewModel.createDuplicateCopy(rec) },
                    onDelete = { id -> viewModel.deleteRegistration(id) },
                    onBack = { navController.popBackStack() }
                )
            }

            composable(
                route = AppRoutes.PREVIEW,
                arguments = listOf(navArgument("recordId") { type = NavType.LongType })
            ) { backStackEntry ->
                val recordId = backStackEntry.arguments?.getLong("recordId") ?: 0L
                val record by viewModel.observeRecord(recordId).collectAsStateWithLifecycle(initialValue = null)
                CertificatePreviewScreen(
                    record = record,
                    isBusy = isBusy,
                    onEdit = { id ->
                        viewModel.loadRecordIntoFormById(id)
                        navController.navigate(AppRoutes.FORM)
                    },
                    onGenerateWord = { rec -> viewModel.generateAndShareWord(rec) },
                    onGeneratePdf = { rec -> viewModel.generateAndSharePdf(rec) },
                    onPrint = { rec -> viewModel.generateAndPrint(rec) },
                    onCreateDuplicate = { rec -> viewModel.createDuplicateCopy(rec) },
                    onBack = { navController.popBackStack() }
                )
            }

            composable(AppRoutes.BACKUP) {
                BackupRestoreScreen(
                    totalRecords = totalCount,
                    isBusy = isBusy,
                    onExportBackup = viewModel::exportBackup,
                    onRestoreBackup = viewModel::restoreBackup,
                    onBack = { navController.popBackStack() }
                )
            }

            composable(AppRoutes.SETTINGS) {
                SettingsScreen(
                    settings = settings,
                    isBusy = isBusy,
                    onSetClearHighlight = viewModel::setClearYellowHighlight,
                    onSetAutoGenerateDocs = viewModel::setAutoGenerateDocs,
                    onImportTemplate = viewModel::importCustomTemplate,
                    onResetTemplate = viewModel::resetTemplateToBundled,
                    onReloadSample95 = viewModel::seedOrReloadSample95,
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }
}

private fun shareGeneratedFile(
    context: android.content.Context,
    file: File,
    mimeType: String,
    title: String
) {
    val uri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        file
    )
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = mimeType
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, file.name)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    val chooser = Intent.createChooser(intent, title)
    if (context !is android.app.Activity) {
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(chooser)
}
