package one.only.player.settings.screens.mcp

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import one.only.player.core.model.LocalMcpServerConfig
import one.only.player.core.model.LocalMcpServerErrorReason
import one.only.player.core.model.LocalMcpServerState
import one.only.player.core.model.McpProbeFailureReason
import one.only.player.core.model.McpProbeResult
import one.only.player.core.model.McpServerConfig
import one.only.player.core.model.McpTransport
import one.only.player.core.ui.R
import one.only.player.core.ui.components.AppDialog
import one.only.player.core.ui.components.AppDialogDefaults
import one.only.player.core.ui.components.AppDialogHost
import one.only.player.core.ui.components.AppIconButton
import one.only.player.core.ui.components.AppScaffold
import one.only.player.core.ui.components.AppSwitch
import one.only.player.core.ui.components.AppTopAppBar
import one.only.player.core.ui.components.AppVerticalScrollbar
import one.only.player.core.ui.components.CancelButton
import one.only.player.core.ui.components.ClickablePreferenceItem
import one.only.player.core.ui.components.DoneButton
import one.only.player.core.ui.components.PageContentTopPadding
import one.only.player.core.ui.components.PreferenceGroup
import one.only.player.core.ui.components.PreferenceSwitch
import one.only.player.core.ui.components.SettingsGroupGap
import one.only.player.core.ui.designsystem.AppIcons
import one.only.player.core.ui.extensions.withBottomFallback
import one.only.player.settings.composables.SettingsSectionTitle
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.basic.TextButton as MiuixTextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val StatusGreen = Color(0xFF22C55E)
private val StatusAmber = Color(0xFFF59E0B)
private val StatusRed = Color(0xFFEF4444)

private sealed interface McpDialog {
    data object Help : McpDialog
    data object LocalPort : McpDialog
    data object LocalToken : McpDialog
    data class EditServer(val server: McpServerConfig?) : McpDialog
    data class ConfirmDeleteServer(val server: McpServerConfig) : McpDialog
}

private data class SplitFooterAction(
    val label: String,
    val color: Color,
    val testTag: String,
    val icon: ImageVector? = null,
    val enabled: Boolean = true,
    val onClick: () -> Unit,
)

@Composable
fun McpPreferencesScreen(
    onNavigateUp: () -> Unit,
    onToggleLocalServer: (Context, Boolean) -> Unit,
    viewModel: McpPreferencesViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var activeDialog by remember { mutableStateOf<McpDialog?>(null) }
    val scrollBehavior = MiuixScrollBehavior()
    val scrollState = rememberScrollState()

    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            onToggleLocalServer(context, true)
        } else {
            Toast.makeText(context, R.string.mcp_notifications_required, Toast.LENGTH_LONG).show()
        }
    }
    fun toggleLocalServer(enabled: Boolean) {
        if (enabled &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            onToggleLocalServer(context, enabled)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.refreshLocalEndpoints()
    }

    fun copyText(
        label: String,
        value: String,
        toastRes: Int,
    ) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(label, value))
        Toast.makeText(context, toastRes, Toast.LENGTH_SHORT).show()
    }

    AppScaffold(
        topBar = {
            AppTopAppBar(
                title = stringResource(R.string.mcp_name),
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    AppIconButton(
                        onClick = onNavigateUp,
                        modifier = Modifier
                            .padding(start = 12.dp)
                            .testTag("button_mcp_back"),
                    ) {
                        MiuixIcon(
                            imageVector = AppIcons.ArrowBack,
                            contentDescription = stringResource(R.string.navigate_up),
                            tint = MiuixTheme.colorScheme.onBackground,
                        )
                    }
                },
                actions = {
                    AppIconButton(
                        onClick = { activeDialog = McpDialog.Help },
                        modifier = Modifier.testTag("btn_mcp_help"),
                    ) {
                        MiuixIcon(
                            imageVector = AppIcons.Info,
                            contentDescription = stringResource(R.string.mcp_help_title),
                            tint = MiuixTheme.colorScheme.onBackground,
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        val contentPadding = innerPadding.withBottomFallback()
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(scrollBehavior.nestedScrollConnection)
                    .verticalScroll(state = scrollState)
                    .padding(contentPadding)
                    .padding(top = PageContentTopPadding)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(SettingsGroupGap),
            ) {
                SettingsSectionTitle(stringResource(R.string.mcp_local_section))
                LocalMcpCard(
                    config = uiState.preferences.localServer,
                    serverState = uiState.localServerState,
                    onToggleEnabled = ::toggleLocalServer,
                    onEditPort = { activeDialog = McpDialog.LocalPort },
                    onToggleLanAccess = viewModel::toggleLocalLanAccess,
                    onEditToken = { activeDialog = McpDialog.LocalToken },
                    onCopyEndpoint = { url -> copyText("MCP Endpoint", url, R.string.mcp_endpoint_copied) },
                    onSwitchAvailablePort = viewModel::switchToAvailablePort,
                    onRetryStart = viewModel::retryLocalServer,
                )

                SettingsSectionTitle(stringResource(R.string.mcp_external_section))
                PreferenceGroup {
                    ClickablePreferenceItem(
                        modifier = Modifier.testTag("btn_mcp_add_server"),
                        title = stringResource(R.string.mcp_add_server),
                        description = if (uiState.preferences.externalServers.isEmpty()) {
                            stringResource(R.string.mcp_external_empty)
                        } else {
                            stringResource(R.string.mcp_external_count, uiState.preferences.externalServers.size)
                        },
                        icon = AppIcons.Add,
                        onClick = { activeDialog = McpDialog.EditServer(server = null) },
                    )
                }

                uiState.preferences.externalServers.forEach { server ->
                    ExternalMcpServerCard(
                        server = server,
                        isProbing = server.id in uiState.probingServerIds,
                        probeResult = uiState.probeResults[server.id],
                        onToggle = { viewModel.toggleExternalServer(server.id) },
                        onEdit = { activeDialog = McpDialog.EditServer(server = server) },
                        onProbe = { viewModel.probeExternalServer(server) },
                        onDelete = { activeDialog = McpDialog.ConfirmDeleteServer(server) },
                    )
                }
            }
            AppVerticalScrollbar(
                state = scrollState,
                contentPadding = contentPadding,
            )
        }
    }

    AppDialogHost(dialog = activeDialog) { dialog ->
        when (dialog) {
            McpDialog.Help -> McpHelpDialog(
                config = uiState.preferences.localServer,
                serverState = uiState.localServerState,
                onDismiss = { activeDialog = null },
                onCopyConfig = { snippet ->
                    copyText("MCP Config", snippet, R.string.mcp_help_copied)
                    activeDialog = null
                },
            )

            McpDialog.LocalPort -> LocalPortDialog(
                currentPort = uiState.preferences.localServer.port,
                onDismiss = { activeDialog = null },
                onSave = { port ->
                    viewModel.updateLocalPort(port)
                    activeDialog = null
                },
            )

            McpDialog.LocalToken -> LocalTokenDialog(
                currentToken = uiState.preferences.localServer.bearerToken,
                onGenerate = viewModel::generateRandomToken,
                onDismiss = { activeDialog = null },
                onSave = { token ->
                    viewModel.updateLocalToken(token)
                    activeDialog = null
                },
            )

            is McpDialog.EditServer -> EditMcpServerDialog(
                existing = dialog.server,
                isValidUrl = viewModel::isValidEndpointUrl,
                isDuplicateUrl = { url -> viewModel.hasDuplicateUrl(url, dialog.server?.id) },
                onDismiss = { activeDialog = null },
                onDelete = dialog.server?.let { server ->
                    { activeDialog = McpDialog.ConfirmDeleteServer(server) }
                },
                onSave = { name, url, transport, token, headers ->
                    viewModel.saveExternalServer(
                        editingId = dialog.server?.id,
                        name = name,
                        url = url,
                        transport = transport,
                        bearerToken = token,
                        customHeaders = headers,
                    )
                    activeDialog = null
                },
            )

            is McpDialog.ConfirmDeleteServer -> AppDialog(
                title = stringResource(R.string.mcp_delete_server),
                onDismissRequest = { activeDialog = null },
                content = {
                    MiuixText(stringResource(R.string.mcp_delete_server_confirm, dialog.server.name))
                },
                confirmButton = {
                    MiuixTextButton(
                        modifier = Modifier.testTag("btn_confirm_delete_mcp_server"),
                        text = stringResource(R.string.delete),
                        onClick = {
                            viewModel.deleteExternalServer(dialog.server.id)
                            activeDialog = null
                        },
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                    )
                },
                dismissButton = { CancelButton(onClick = { activeDialog = null }) },
            )
        }
    }
}

@Composable
private fun LocalMcpCard(
    config: LocalMcpServerConfig,
    serverState: LocalMcpServerState,
    onToggleEnabled: (Boolean) -> Unit,
    onEditPort: () -> Unit,
    onToggleLanAccess: (Boolean) -> Unit,
    onEditToken: () -> Unit,
    onCopyEndpoint: (String) -> Unit,
    onSwitchAvailablePort: () -> Unit,
    onRetryStart: () -> Unit,
) {
    val isEnabled = serverState !is LocalMcpServerState.Stopped
    val shouldShowLanAuthWarning = isEnabled &&
        config.shouldAllowLanAccess &&
        config.bearerToken.isBlank()

    PreferenceGroup {
        PreferenceSwitch(
            modifier = Modifier.testTag("switch_mcp_local_enabled"),
            title = stringResource(R.string.mcp_local_enable),
            description = stringResource(R.string.mcp_local_enable_desc),
            icon = AppIcons.Server,
            isChecked = isEnabled,
            onClick = { onToggleEnabled(!isEnabled) },
        )

        if (isEnabled) {
            LocalServerStatusSection(
                serverState = serverState,
                shouldShowLanAuthWarning = shouldShowLanAuthWarning,
                onCopyEndpoint = onCopyEndpoint,
                onEditToken = onEditToken,
                onSwitchAvailablePort = onSwitchAvailablePort,
                onRetryStart = onRetryStart,
            )
            CardHairlineDivider()
        }

        ClickablePreferenceItem(
            modifier = Modifier.testTag("item_mcp_local_port"),
            title = stringResource(R.string.mcp_local_port),
            description = config.port.toString(),
            icon = AppIcons.Link,
            onClick = onEditPort,
        )
        PreferenceSwitch(
            modifier = Modifier.testTag("switch_mcp_local_lan"),
            title = stringResource(R.string.mcp_local_lan_access),
            description = stringResource(R.string.mcp_local_lan_access_desc),
            icon = AppIcons.Cloud,
            isChecked = config.shouldAllowLanAccess,
            onClick = { onToggleLanAccess(!config.shouldAllowLanAccess) },
        )
        ClickablePreferenceItem(
            modifier = Modifier.testTag("item_mcp_local_token"),
            title = stringResource(R.string.mcp_local_token),
            description = if (config.bearerToken.isBlank()) {
                stringResource(R.string.mcp_local_token_not_set)
            } else {
                stringResource(R.string.mcp_local_token_set)
            },
            icon = AppIcons.Lock,
            onClick = onEditToken,
        )
    }
}

@Composable
private fun LocalServerStatusSection(
    serverState: LocalMcpServerState,
    shouldShowLanAuthWarning: Boolean,
    onCopyEndpoint: (String) -> Unit,
    onEditToken: () -> Unit,
    onSwitchAvailablePort: () -> Unit,
    onRetryStart: () -> Unit,
) {
    val colorScheme = MiuixTheme.colorScheme
    val dotColor = when (serverState) {
        is LocalMcpServerState.Running -> StatusGreen
        is LocalMcpServerState.Error -> StatusRed
        LocalMcpServerState.Stopped -> colorScheme.onSurfaceVariantSummary.copy(alpha = 0.45f)
    }
    val primaryEndpoint = (serverState as? LocalMcpServerState.Running)?.let { running ->
        running.lanUrls.firstOrNull() ?: running.loopbackUrl
    }
    val statusLine = when (serverState) {
        is LocalMcpServerState.Running -> primaryEndpoint.orEmpty()
        LocalMcpServerState.Stopped -> stringResource(R.string.mcp_status_stopped)
        is LocalMcpServerState.Error -> when (serverState.reason) {
            LocalMcpServerErrorReason.PORT_IN_USE -> stringResource(R.string.mcp_status_port_in_use, serverState.port)
            LocalMcpServerErrorReason.START_FAILED -> stringResource(
                R.string.mcp_status_error,
                serverState.detail.ifBlank { serverState.port.toString() },
            )
        }
    }
    val statusColor = when (serverState) {
        is LocalMcpServerState.Running -> StatusGreen
        is LocalMcpServerState.Error -> StatusRed
        LocalMcpServerState.Stopped -> colorScheme.onSurfaceVariantSummary
    }
    val copyActionDescription = stringResource(R.string.mcp_copy_endpoint)

    CardHairlineDivider(horizontalPadding = 16.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (primaryEndpoint != null) {
                    Modifier
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = LocalIndication.current,
                            role = Role.Button,
                            onClick = { onCopyEndpoint(primaryEndpoint) },
                        )
                        .semantics { contentDescription = copyActionDescription }
                } else {
                    Modifier
                },
            )
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("status_mcp_local_server"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(dotColor),
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            MiuixText(
                text = statusLine,
                style = if (serverState is LocalMcpServerState.Running) {
                    MiuixTheme.textStyles.footnote1.copy(fontFamily = FontFamily.Monospace)
                } else {
                    MiuixTheme.textStyles.body2
                },
                fontWeight = FontWeight.Medium,
                color = statusColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (serverState is LocalMcpServerState.Running && serverState.lanUrls.isNotEmpty()) {
                MiuixText(
                    text = serverState.loopbackUrl,
                    style = MiuixTheme.textStyles.footnote2.copy(fontFamily = FontFamily.Monospace),
                    color = colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }

    val footerActions = when (serverState) {
        is LocalMcpServerState.Running -> if (shouldShowLanAuthWarning) {
            listOf(
                SplitFooterAction(
                    label = stringResource(R.string.mcp_set_token),
                    color = StatusAmber,
                    testTag = "warning_mcp_lan_no_token",
                    icon = AppIcons.Lock,
                    onClick = onEditToken,
                ),
            )
        } else {
            emptyList()
        }

        is LocalMcpServerState.Error -> buildList {
            if (serverState.reason == LocalMcpServerErrorReason.PORT_IN_USE) {
                add(
                    SplitFooterAction(
                        label = stringResource(R.string.mcp_switch_available_port),
                        color = colorScheme.primary,
                        testTag = "btn_mcp_switch_port",
                        onClick = onSwitchAvailablePort,
                    ),
                )
            }
            add(
                SplitFooterAction(
                    label = stringResource(R.string.retry),
                    color = colorScheme.onSurface,
                    testTag = "btn_mcp_retry_local",
                    onClick = onRetryStart,
                ),
            )
        }

        LocalMcpServerState.Stopped -> emptyList()
    }

    if (footerActions.isNotEmpty()) {
        SplitActionFooter(actions = footerActions)
    }
}

@Composable
private fun ExternalMcpServerCard(
    server: McpServerConfig,
    isProbing: Boolean,
    probeResult: McpProbeResult?,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onProbe: () -> Unit,
    onDelete: () -> Unit,
) {
    val colorScheme = MiuixTheme.colorScheme
    val transportLabel = when (server.transport) {
        McpTransport.STREAMABLE_HTTP -> stringResource(R.string.mcp_transport_streamable_http)
        McpTransport.SSE -> stringResource(R.string.mcp_transport_sse)
    }

    PreferenceGroup {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onEdit)
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .testTag("item_mcp_server_${server.id}"),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        MiuixText(
                            text = server.name,
                            style = MiuixTheme.textStyles.body1,
                            fontWeight = FontWeight.Medium,
                            color = colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        ProbeInlineSummary(
                            result = probeResult,
                            fallbackLabel = transportLabel,
                            serverId = server.id,
                        )
                    }
                    MiuixText(
                        text = server.url,
                        style = MiuixTheme.textStyles.footnote1.copy(fontFamily = FontFamily.Monospace),
                        color = colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                AppSwitch(
                    modifier = Modifier.testTag("switch_mcp_server_${server.id}"),
                    isChecked = server.isEnabled,
                    onCheckedChange = { onToggle() },
                )
            }

            if (probeResult is McpProbeResult.Connected && probeResult.tools.isNotEmpty()) {
                val toolNames = probeResult.tools.joinToString(", ") { it.name }
                MiuixText(
                    text = stringResource(R.string.mcp_tools_discovered, toolNames),
                    style = MiuixTheme.textStyles.footnote2,
                    color = colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        val probeActionLabel = when {
            isProbing -> stringResource(R.string.mcp_testing)
            probeResult is McpProbeResult.Failed -> stringResource(R.string.mcp_retry_connection)
            else -> stringResource(R.string.mcp_test_connection)
        }

        SplitActionFooter(
            actions = listOf(
                SplitFooterAction(
                    label = probeActionLabel,
                    color = if (isProbing) colorScheme.onSurfaceVariantSummary else colorScheme.primary,
                    testTag = "btn_mcp_probe_${server.id}",
                    enabled = !isProbing,
                    onClick = onProbe,
                ),
                SplitFooterAction(
                    label = stringResource(R.string.mcp_edit_action),
                    color = colorScheme.onSurfaceVariantSummary,
                    testTag = "btn_mcp_edit_${server.id}",
                    onClick = onEdit,
                ),
                SplitFooterAction(
                    label = stringResource(R.string.delete),
                    color = StatusRed,
                    testTag = "btn_mcp_delete_${server.id}",
                    onClick = onDelete,
                ),
            ),
        )
    }
}

@Composable
private fun ProbeInlineSummary(
    result: McpProbeResult?,
    fallbackLabel: String,
    serverId: String,
) {
    val colorScheme = MiuixTheme.colorScheme
    when (result) {
        null -> MiuixText(
            text = fallbackLabel,
            style = MiuixTheme.textStyles.footnote2,
            color = colorScheme.onSurfaceVariantSummary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        is McpProbeResult.Connected -> Row(
            modifier = Modifier.testTag("probe_result_mcp_$serverId"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(StatusGreen),
            )
            MiuixText(
                text = stringResource(R.string.mcp_probe_connected, result.tools.size, result.serverName),
                style = MiuixTheme.textStyles.footnote2,
                fontWeight = FontWeight.Medium,
                color = StatusGreen,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        is McpProbeResult.Failed -> Row(
            modifier = Modifier.testTag("probe_result_mcp_$serverId"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(StatusRed),
            )
            MiuixText(
                text = result.localizedReason(),
                style = MiuixTheme.textStyles.footnote2,
                fontWeight = FontWeight.Medium,
                color = StatusRed,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SplitActionFooter(
    actions: List<SplitFooterAction>,
) {
    val dividerColor = MiuixTheme.colorScheme.outline.copy(alpha = 0.16f)
    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(0.5.dp)
                .background(dividerColor),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            actions.forEachIndexed { index, action ->
                if (index > 0) {
                    Box(
                        modifier = Modifier
                            .width(0.5.dp)
                            .fillMaxHeight(0.55f)
                            .background(dividerColor),
                    )
                }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .testTag(action.testTag)
                        .clickable(
                            enabled = action.enabled,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = LocalIndication.current,
                            role = Role.Button,
                            onClick = action.onClick,
                        )
                        .padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (action.icon != null) {
                        MiuixIcon(
                            modifier = Modifier.size(16.dp),
                            imageVector = action.icon,
                            contentDescription = null,
                            tint = action.color,
                        )
                    }
                    MiuixText(
                        text = action.label,
                        style = MiuixTheme.textStyles.footnote1,
                        fontWeight = FontWeight.Medium,
                        color = action.color,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun CardHairlineDivider(
    horizontalPadding: androidx.compose.ui.unit.Dp = 0.dp,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding)
            .height(0.5.dp)
            .background(MiuixTheme.colorScheme.outline.copy(alpha = 0.16f)),
    )
}

@Composable
private fun DialogTitleIconAction(
    icon: ImageVector,
    contentDescription: String,
    testTag: String,
    tint: Color,
    backgroundColor: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .testTag(testTag)
            .size(36.dp)
            .clip(CircleShape)
            .background(backgroundColor)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = LocalIndication.current,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        MiuixIcon(
            modifier = Modifier.size(19.dp),
            imageVector = icon,
            contentDescription = null,
            tint = tint,
        )
    }
}

@Composable
private fun McpProbeResult.Failed.localizedReason(): String = when (reason) {
    McpProbeFailureReason.INVALID_CONFIG -> stringResource(R.string.mcp_error_invalid_config)
    McpProbeFailureReason.TIMEOUT -> stringResource(R.string.mcp_error_timeout)
    McpProbeFailureReason.CONNECTION_REFUSED -> stringResource(R.string.mcp_error_connection_refused)
    McpProbeFailureReason.UNAUTHORIZED -> stringResource(R.string.mcp_error_unauthorized)
    McpProbeFailureReason.HTTP_ERROR -> stringResource(R.string.mcp_error_http, detail)
    McpProbeFailureReason.INVALID_RESPONSE -> stringResource(R.string.mcp_error_invalid_response)
    McpProbeFailureReason.NETWORK_ERROR -> stringResource(R.string.mcp_error_network)
}

@Composable
private fun McpHelpDialog(
    config: LocalMcpServerConfig,
    serverState: LocalMcpServerState,
    onDismiss: () -> Unit,
    onCopyConfig: (String) -> Unit,
) {
    val snippet = remember(config, serverState) {
        buildMcpClientConfigSnippet(config = config, serverState = serverState)
    }

    AppDialog(
        modifier = Modifier.testTag("dialog_mcp_help"),
        title = stringResource(R.string.mcp_help_title),
        onDismissRequest = onDismiss,
        content = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = AppDialogDefaults.contentMaxHeight)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                MiuixText(
                    text = stringResource(R.string.mcp_help_description),
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MiuixTheme.colorScheme.surfaceContainerHigh)
                        .horizontalScroll(rememberScrollState())
                        .padding(12.dp)
                        .testTag("text_mcp_help_snippet"),
                ) {
                    MiuixText(
                        text = snippet,
                        style = MiuixTheme.textStyles.footnote1.copy(fontFamily = FontFamily.Monospace),
                        color = MiuixTheme.colorScheme.onSurface,
                    )
                }
            }
        },
        confirmButton = {
            MiuixTextButton(
                modifier = Modifier.testTag("btn_mcp_help_copy"),
                text = stringResource(R.string.mcp_help_copy),
                colors = ButtonDefaults.textButtonColorsPrimary(),
                onClick = { onCopyConfig(snippet) },
            )
        },
        dismissButton = {
            CancelButton(
                modifier = Modifier.testTag("btn_mcp_help_cancel"),
                onClick = onDismiss,
            )
        },
    )
}

private fun buildMcpClientConfigSnippet(
    config: LocalMcpServerConfig,
    serverState: LocalMcpServerState,
): String {
    val normalized = config.normalized()
    val endpointUrl = when (serverState) {
        is LocalMcpServerState.Running -> serverState.lanUrls.firstOrNull() ?: serverState.loopbackUrl
        else -> {
            val host = if (normalized.shouldAllowLanAccess) "<device-ip>" else "127.0.0.1"
            "http://$host:${normalized.port}/mcp"
        }
    }
    val escapedUrl = escapeJsonString(endpointUrl)
    val token = normalized.bearerToken
    return if (token.isBlank()) {
        """
        {
          "mcpServers": {
            "only-player": {
              "type": "http",
              "url": "$escapedUrl"
            }
          }
        }
        """.trimIndent()
    } else {
        val escapedAuth = escapeJsonString("Bearer $token")
        """
        {
          "mcpServers": {
            "only-player": {
              "type": "http",
              "url": "$escapedUrl",
              "headers": {
                "Authorization": "$escapedAuth"
              }
            }
          }
        }
        """.trimIndent()
    }
}

private fun escapeJsonString(raw: String): String = buildString(raw.length) {
    raw.forEach { ch ->
        when (ch) {
            '\\' -> append("\\\\")
            '"' -> append("\\\"")
            '\n' -> append("\\n")
            '\r' -> append("\\r")
            '\t' -> append("\\t")
            else -> append(ch)
        }
    }
}

@Composable
private fun LocalPortDialog(
    currentPort: Int,
    onDismiss: () -> Unit,
    onSave: (Int) -> Unit,
) {
    var portText by rememberSaveable(currentPort) { mutableStateOf(currentPort.toString()) }
    var hasError by rememberSaveable { mutableStateOf(false) }

    AppDialog(
        title = stringResource(R.string.mcp_local_port),
        onDismissRequest = onDismiss,
        content = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TextField(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_mcp_local_port"),
                    value = portText,
                    onValueChange = {
                        portText = it.filter(Char::isDigit).take(5)
                        hasError = false
                    },
                    label = stringResource(R.string.mcp_local_port_hint),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                if (hasError) {
                    MiuixText(
                        text = stringResource(R.string.mcp_local_port_invalid),
                        style = MiuixTheme.textStyles.footnote1,
                        color = StatusRed,
                    )
                }
            }
        },
        confirmButton = {
            DoneButton(
                onClick = {
                    val parsed = portText.toIntOrNull()
                    if (parsed == null || parsed !in LocalMcpServerConfig.MIN_PORT..LocalMcpServerConfig.MAX_PORT) {
                        hasError = true
                    } else {
                        onSave(parsed)
                    }
                },
            )
        },
        dismissButton = { CancelButton(onClick = onDismiss) },
    )
}

@Composable
private fun LocalTokenDialog(
    currentToken: String,
    onGenerate: () -> String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var tokenText by rememberSaveable(currentToken) { mutableStateOf(currentToken) }

    AppDialog(
        title = stringResource(R.string.mcp_local_token),
        onDismissRequest = onDismiss,
        titleAction = {
            DialogTitleIconAction(
                icon = AppIcons.Magic,
                contentDescription = stringResource(R.string.mcp_generate_token),
                testTag = "btn_mcp_generate_token",
                tint = MiuixTheme.colorScheme.primary,
                backgroundColor = MiuixTheme.colorScheme.primary.copy(alpha = 0.14f),
                onClick = { tokenText = onGenerate() },
            )
        },
        content = {
            TextField(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_mcp_local_token"),
                value = tokenText,
                onValueChange = { tokenText = it },
                label = stringResource(R.string.mcp_local_token_hint),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, autoCorrectEnabled = false),
                trailingIcon = if (tokenText.isNotEmpty()) {
                    {
                        AppIconButton(
                            modifier = Modifier
                                .padding(end = 6.dp)
                                .size(32.dp)
                                .testTag("btn_mcp_clear_token"),
                            onClick = { tokenText = "" },
                        ) {
                            MiuixIcon(
                                modifier = Modifier.size(18.dp),
                                imageVector = AppIcons.Close,
                                contentDescription = stringResource(R.string.mcp_clear_token),
                                tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                } else {
                    null
                },
            )
        },
        confirmButton = { DoneButton(onClick = { onSave(tokenText) }) },
        dismissButton = { CancelButton(onClick = onDismiss) },
    )
}

private enum class EditServerError {
    INVALID,
    DUPLICATE_URL,
}

@Composable
private fun EditMcpServerDialog(
    existing: McpServerConfig?,
    isValidUrl: (String) -> Boolean,
    isDuplicateUrl: (String) -> Boolean,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)?,
    onSave: (
        name: String,
        url: String,
        transport: McpTransport,
        bearerToken: String,
        customHeaders: Map<String, String>,
    ) -> Unit,
) {
    var name by rememberSaveable(existing?.id) { mutableStateOf(existing?.name.orEmpty()) }
    var url by rememberSaveable(existing?.id) { mutableStateOf(existing?.url.orEmpty()) }
    var transport by rememberSaveable(existing?.id) {
        mutableStateOf(existing?.transport ?: McpTransport.STREAMABLE_HTTP)
    }
    var token by rememberSaveable(existing?.id) { mutableStateOf(existing?.bearerToken.orEmpty()) }
    var headersText by rememberSaveable(existing?.id) {
        mutableStateOf(
            existing?.customHeaders?.entries?.joinToString("\n") { (k, v) -> "$k: $v" }.orEmpty(),
        )
    }
    var validationError by rememberSaveable { mutableStateOf<EditServerError?>(null) }

    AppDialog(
        title = stringResource(if (existing == null) R.string.mcp_add_server else R.string.mcp_edit_server),
        onDismissRequest = onDismiss,
        titleAction = onDelete?.let { deleteAction ->
            {
                DialogTitleIconAction(
                    icon = AppIcons.Delete,
                    contentDescription = stringResource(R.string.mcp_delete_server),
                    testTag = "btn_mcp_dialog_delete",
                    tint = StatusRed,
                    backgroundColor = StatusRed.copy(alpha = 0.14f),
                    onClick = deleteAction,
                )
            }
        },
        content = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = AppDialogDefaults.contentMaxHeight)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TextField(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_mcp_server_name"),
                    value = name,
                    onValueChange = {
                        name = it
                        validationError = null
                    },
                    label = stringResource(R.string.mcp_server_name),
                    singleLine = true,
                )
                TextField(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_mcp_server_url"),
                    value = url,
                    onValueChange = {
                        url = it
                        validationError = null
                    },
                    label = stringResource(R.string.mcp_server_url_hint),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, autoCorrectEnabled = false),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TransportOptionChip(
                        label = stringResource(R.string.mcp_transport_streamable_http),
                        isSelected = transport == McpTransport.STREAMABLE_HTTP,
                        testTag = "chip_mcp_transport_http",
                        onClick = { transport = McpTransport.STREAMABLE_HTTP },
                        modifier = Modifier.weight(1f),
                    )
                    TransportOptionChip(
                        label = stringResource(R.string.mcp_transport_sse),
                        isSelected = transport == McpTransport.SSE,
                        testTag = "chip_mcp_transport_sse",
                        onClick = { transport = McpTransport.SSE },
                        modifier = Modifier.weight(1f),
                    )
                }
                TextField(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_mcp_server_token"),
                    value = token,
                    onValueChange = { token = it },
                    label = stringResource(R.string.mcp_local_token_hint),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, autoCorrectEnabled = false),
                )
                TextField(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_mcp_server_headers"),
                    value = headersText,
                    onValueChange = { headersText = it },
                    label = stringResource(R.string.mcp_server_headers_hint),
                    maxLines = 4,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, autoCorrectEnabled = false),
                )
                validationError?.let { error ->
                    val errorRes = when (error) {
                        EditServerError.INVALID -> R.string.mcp_server_invalid
                        EditServerError.DUPLICATE_URL -> R.string.mcp_server_duplicate_url
                    }
                    MiuixText(
                        text = stringResource(errorRes),
                        style = MiuixTheme.textStyles.footnote1,
                        color = StatusRed,
                    )
                }
            }
        },
        confirmButton = {
            DoneButton(
                modifier = Modifier.testTag("btn_mcp_save_server"),
                onClick = {
                    val candidate = McpServerConfig(
                        id = existing?.id.orEmpty(),
                        name = name,
                        url = url,
                        transport = transport,
                        bearerToken = token,
                        customHeaders = parseCustomHeaders(headersText),
                    )
                    when {
                        !candidate.isValid() || !isValidUrl(candidate.url) -> {
                            validationError = EditServerError.INVALID
                        }

                        isDuplicateUrl(candidate.url) -> {
                            validationError = EditServerError.DUPLICATE_URL
                        }

                        else -> onSave(
                            candidate.name,
                            candidate.url,
                            candidate.transport,
                            candidate.bearerToken,
                            candidate.customHeaders,
                        )
                    }
                },
            )
        },
        dismissButton = { CancelButton(onClick = onDismiss) },
    )
}

@Composable
private fun TransportOptionChip(
    label: String,
    isSelected: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MiuixTheme.colorScheme
    Box(
        modifier = modifier
            .testTag(testTag)
            .clip(RoundedCornerShape(12.dp))
            .background(if (isSelected) colorScheme.primary else colorScheme.surfaceContainerHigh)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        MiuixText(
            text = label,
            style = MiuixTheme.textStyles.footnote1,
            fontWeight = FontWeight.Medium,
            color = if (isSelected) colorScheme.onPrimary else colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun parseCustomHeaders(raw: String): Map<String, String> = raw.lineSequence()
    .map(String::trim)
    .filter(String::isNotEmpty)
    .mapNotNull { line ->
        val index = line.indexOf(':')
        if (index <= 0) return@mapNotNull null
        val key = line.substring(0, index).trim()
        val value = line.substring(index + 1).trim()
        if (key.isEmpty()) null else key to value
    }
    .toMap()
