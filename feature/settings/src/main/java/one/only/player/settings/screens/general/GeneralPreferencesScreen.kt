package one.only.player.settings.screens.general

import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import one.only.player.core.ui.R
import one.only.player.core.ui.components.AppDialog
import one.only.player.core.ui.components.AppDialogHost
import one.only.player.core.ui.components.AppIconButton as MiuixIconButton
import one.only.player.core.ui.components.AppScaffold
import one.only.player.core.ui.components.AppTopAppBar
import one.only.player.core.ui.components.AppVerticalScrollbar
import one.only.player.core.ui.components.CancelButton
import one.only.player.core.ui.components.ClickablePreferenceItem
import one.only.player.core.ui.components.PageContentTopPadding
import one.only.player.core.ui.components.PreferenceGroup
import one.only.player.core.ui.components.PreferenceSwitch
import one.only.player.core.ui.components.SettingsGroupGap
import one.only.player.core.ui.components.TvInitialFocusColumn
import one.only.player.core.ui.designsystem.AppIcons
import one.only.player.core.ui.extensions.withBottomFallback
import one.only.player.settings.composables.SettingsResetButton
import one.only.player.settings.composables.SettingsSectionTitle
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun GeneralPreferencesScreen(
    onNavigateUp: () -> Unit,
    viewModel: GeneralPreferencesViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    GeneralPreferencesContent(
        uiState = uiState,
        onEvent = viewModel::onEvent,
        onNavigateUp = onNavigateUp,
    )
}

@Composable
private fun GeneralPreferencesContent(
    uiState: GeneralPreferencesUiState,
    onEvent: (GeneralPreferencesUiEvent) -> Unit,
    onNavigateUp: () -> Unit,
) {
    val context = LocalContext.current
    val backupFileName = stringResource(R.string.settings_backup_file_name)
    val backupSucceededMessage = stringResource(R.string.backup_settings_success)
    val backupFailedMessage = stringResource(R.string.backup_settings_failed)
    val restoreSucceededMessage = stringResource(R.string.restore_settings_success)
    val restoreFailedMessage = stringResource(R.string.restore_settings_failed)
    val createBackupLauncher = rememberLauncherForActivityResult(
        contract = CreateDocument("application/json"),
    ) { uri ->
        onEvent(GeneralPreferencesUiEvent.OnBackupFileSelected(context, uri))
    }
    val restoreBackupLauncher = rememberLauncherForActivityResult(
        contract = OpenDocument(),
    ) { uri ->
        onEvent(GeneralPreferencesUiEvent.OnRestoreFileSelected(context, uri))
    }

    LaunchedEffect(uiState.pendingAction) {
        when (uiState.pendingAction) {
            GeneralPreferencesPendingAction.BackupSettings -> {
                createBackupLauncher.launch(backupFileName)
            }
            GeneralPreferencesPendingAction.RestoreSettings -> {
                restoreBackupLauncher.launch(arrayOf("application/json"))
            }
            null -> Unit
        }
    }

    LaunchedEffect(uiState.resultMessage) {
        val message = when (uiState.resultMessage) {
            GeneralPreferencesResultMessage.BackupSucceeded -> backupSucceededMessage
            GeneralPreferencesResultMessage.BackupFailed -> backupFailedMessage
            GeneralPreferencesResultMessage.RestoreSucceeded -> restoreSucceededMessage
            GeneralPreferencesResultMessage.RestoreFailed -> restoreFailedMessage
            null -> null
        } ?: return@LaunchedEffect

        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        onEvent(GeneralPreferencesUiEvent.ClearResultMessage)
    }

    val scrollBehavior = MiuixScrollBehavior()
    val scrollState = rememberScrollState()

    AppScaffold(
        topBar = {
            AppTopAppBar(
                title = stringResource(id = R.string.general_name),
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    MiuixIconButton(
                        onClick = onNavigateUp,
                        modifier = Modifier
                            .padding(start = 12.dp)
                            .testTag("button_general_back"),
                    ) {
                        MiuixIcon(
                            imageVector = AppIcons.ArrowBack,
                            contentDescription = stringResource(id = R.string.navigate_up),
                            tint = MiuixTheme.colorScheme.onBackground,
                        )
                    }
                },
                actions = {
                    SettingsResetButton(
                        description = stringResource(R.string.reset_settings_description),
                        testTag = "item_settings_general_reset_settings",
                        onClick = { onEvent(GeneralPreferencesUiEvent.ShowDialog(GeneralPreferencesDialog.ResetSettingsDialog)) },
                    )
                },
            )
        },
    ) { innerPadding ->
        val contentPadding = innerPadding.withBottomFallback()
        Box(modifier = Modifier.fillMaxSize()) {
            TvInitialFocusColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(scrollBehavior.nestedScrollConnection)
                    .verticalScroll(state = scrollState)
                    .padding(contentPadding)
                    .padding(top = PageContentTopPadding)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(SettingsGroupGap),
            ) {
                val isHideInRecentsAvailable = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

                SettingsSectionTitle(stringResource(R.string.settings_section_privacy))
                PreferenceGroup {
                    PreferenceSwitch(
                        modifier = Modifier.testTag("switch_settings_privacy_prevent_screenshots"),
                        title = stringResource(id = R.string.prevent_screenshots),
                        description = stringResource(id = R.string.prevent_screenshots_description),
                        icon = AppIcons.PreventScreenshot,
                        isChecked = uiState.preferences.shouldPreventScreenshots,
                        onClick = { onEvent(GeneralPreferencesUiEvent.TogglePreventScreenshots) },
                    )
                    if (isHideInRecentsAvailable) {
                        PreferenceSwitch(
                            modifier = Modifier.testTag("switch_settings_privacy_hide_in_recents"),
                            title = stringResource(id = R.string.hide_in_recents),
                            description = stringResource(id = R.string.hide_in_recents_description),
                            icon = AppIcons.Incognito,
                            isChecked = uiState.preferences.shouldHideInRecents,
                            onClick = { onEvent(GeneralPreferencesUiEvent.ToggleHideInRecents) },
                        )
                    }
                }
                SettingsSectionTitle(stringResource(R.string.settings_section_backup_restore))
                PreferenceGroup {
                    ClickablePreferenceItem(
                        modifier = Modifier.testTag("item_settings_general_backup_settings"),
                        title = stringResource(R.string.backup_settings),
                        description = stringResource(R.string.backup_settings_description),
                        icon = AppIcons.BackupExport,
                        onClick = { onEvent(GeneralPreferencesUiEvent.BackupSettings) },
                    )
                    ClickablePreferenceItem(
                        modifier = Modifier.testTag("item_settings_general_restore_settings"),
                        title = stringResource(R.string.restore_settings),
                        description = stringResource(R.string.restore_settings_description),
                        icon = AppIcons.BackupRestore,
                        onClick = { onEvent(GeneralPreferencesUiEvent.RestoreSettings) },
                    )
                }
                SettingsSectionTitle(stringResource(R.string.settings_section_cache))
                PreferenceGroup {
                    ClickablePreferenceItem(
                        modifier = Modifier.testTag("item_settings_general_clear_video_cache"),
                        title = stringResource(R.string.delete_video_cache),
                        description = stringResource(R.string.delete_video_cache_description),
                        icon = AppIcons.DeleteSweep,
                        onClick = { onEvent(GeneralPreferencesUiEvent.ShowDialog(GeneralPreferencesDialog.ClearVideoCacheDialog)) },
                    )
                }
            }
            AppVerticalScrollbar(
                state = scrollState,
                contentPadding = contentPadding,
            )
        }

        AppDialogHost(dialog = uiState.showDialog) { dialog ->
            when (dialog) {
                GeneralPreferencesDialog.ClearVideoCacheDialog -> {
                    AppDialog(
                        onDismissRequest = { onEvent(GeneralPreferencesUiEvent.ShowDialog(null)) },
                        title = stringResource(R.string.delete_video_cache),
                        confirmButton = {
                            TextButton(
                                text = stringResource(R.string.delete),
                                modifier = Modifier.testTag("btn_confirm_settings_general_clear_video_cache"),
                                colors = ButtonDefaults.textButtonColorsPrimary(),
                                onClick = {
                                    onEvent(GeneralPreferencesUiEvent.ClearVideoCache)
                                    onEvent(GeneralPreferencesUiEvent.ShowDialog(null))
                                },
                            )
                        },
                        dismissButton = { CancelButton(onClick = { onEvent(GeneralPreferencesUiEvent.ShowDialog(null)) }) },
                        content = {
                            Text(
                                text = stringResource(R.string.delete_video_cache_confirmation),
                                style = MiuixTheme.textStyles.body1,
                            )
                        },
                    )
                }
                GeneralPreferencesDialog.ResetSettingsDialog -> {
                    AppDialog(
                        onDismissRequest = { onEvent(GeneralPreferencesUiEvent.ShowDialog(null)) },
                        title = stringResource(R.string.reset_settings),
                        confirmButton = {
                            TextButton(
                                text = stringResource(R.string.reset),
                                modifier = Modifier.testTag("btn_confirm_settings_general_reset_settings"),
                                colors = ButtonDefaults.textButtonColorsPrimary(),
                                onClick = {
                                    onEvent(GeneralPreferencesUiEvent.ResetSettings)
                                    onEvent(GeneralPreferencesUiEvent.ShowDialog(null))
                                },
                            )
                        },
                        dismissButton = { CancelButton(onClick = { onEvent(GeneralPreferencesUiEvent.ShowDialog(null)) }) },
                        content = {
                            Text(
                                text = stringResource(R.string.reset_settings_confirmation),
                                style = MiuixTheme.textStyles.body1,
                            )
                        },
                    )
                }
            }
        }
    }
}
