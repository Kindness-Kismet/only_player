package one.only.player.settings.screens.mcp

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import one.only.player.core.model.LocalMcpServerConfig
import one.only.player.core.model.LocalMcpServerState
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
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.basic.TextButton as MiuixTextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val StatusGreen = Color(0xFF22C55E)
private val StatusRed = Color(0xFFEF4444)

private sealed interface McpDialog {
    data object LocalPort : McpDialog
    data object LocalToken : McpDialog
    data class EditServer(val server: McpServerConfig?) : McpDialog
    data class ConfirmDeleteServer(val server: McpServerConfig) : McpDialog
}

@Composable
fun McpPreferencesScreen(
    onNavigateUp: () -> Unit,
    viewModel: McpPreferencesViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var activeDialog by remember { mutableStateOf<McpDialog?>(null) }
    val scrollBehavior = MiuixScrollBehavior()
    val scrollState = rememberScrollState()

    fun copyEndpoint(url: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("MCP Endpoint", url))
        Toast.makeText(context, R.string.mcp_endpoint_copied, Toast.LENGTH_SHORT).show()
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
                LocalMcpSection(
                    config = uiState.preferences.localServer,
                    serverState = uiState.localServerState,
                    onToggleEnabled = viewModel::toggleLocalServer,
                    onEditPort = { activeDialog = McpDialog.LocalPort },
                    onToggleLanAccess = viewModel::toggleLocalLanAccess,
                    onEditToken = { activeDialog = McpDialog.LocalToken },
                    onCopyEndpoint = ::copyEndpoint,
                )

                ExternalMcpSection(
                    servers = uiState.preferences.externalServers,
                    probingServerIds = uiState.probingServerIds,
                    probeResults = uiState.probeResults,
                    onAddServer = { activeDialog = McpDialog.EditServer(server = null) },
                    onEditServer = { server -> activeDialog = McpDialog.EditServer(server = server) },
                    onToggleServer = viewModel::toggleExternalServer,
                    onProbeServer = viewModel::probeExternalServer,
                    onDeleteServer = { server -> activeDialog = McpDialog.ConfirmDeleteServer(server) },
                )
            }
            AppVerticalScrollbar(
                state = scrollState,
                contentPadding = contentPadding,
            )
        }
    }

    AppDialogHost(dialog = activeDialog) { dialog ->
        when (dialog) {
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
                onDismiss = { activeDialog = null },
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
private fun McpSectionHeader(title: String) {
    MiuixText(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        text = title,
        style = MiuixTheme.textStyles.footnote1,
        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
    )
}

@Composable
private fun LocalMcpSection(
    config: LocalMcpServerConfig,
    serverState: LocalMcpServerState,
    onToggleEnabled: (Boolean) -> Unit,
    onEditPort: () -> Unit,
    onToggleLanAccess: (Boolean) -> Unit,
    onEditToken: () -> Unit,
    onCopyEndpoint: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        McpSectionHeader(title = stringResource(R.string.mcp_local_section))
        PreferenceGroup {
            LocalServerStatusBanner(
                serverState = serverState,
                onCopyEndpoint = onCopyEndpoint,
            )
            PreferenceSwitch(
                modifier = Modifier.testTag("switch_mcp_local_enabled"),
                title = stringResource(R.string.mcp_local_enable),
                description = stringResource(R.string.mcp_local_enable_desc),
                icon = AppIcons.Server,
                isChecked = config.isEnabled,
                onClick = { onToggleEnabled(!config.isEnabled) },
            )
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
}

@Composable
private fun LocalServerStatusBanner(
    serverState: LocalMcpServerState,
    onCopyEndpoint: (String) -> Unit,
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
    val statusText = when (serverState) {
        is LocalMcpServerState.Running -> stringResource(R.string.mcp_status_running, primaryEndpoint.orEmpty())
        LocalMcpServerState.Stopped -> stringResource(R.string.mcp_status_stopped)
        is LocalMcpServerState.Error -> stringResource(R.string.mcp_status_error, serverState.message)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("status_mcp_local_server"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(dotColor),
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            MiuixText(
                text = statusText,
                style = MiuixTheme.textStyles.body2,
                fontWeight = FontWeight.Medium,
                color = colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (serverState is LocalMcpServerState.Running && serverState.lanUrls.isNotEmpty()) {
                MiuixText(
                    text = serverState.loopbackUrl,
                    style = MiuixTheme.textStyles.footnote1,
                    color = colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (primaryEndpoint != null) {
            val copyDesc = stringResource(R.string.mcp_copy_endpoint)
            Box(
                modifier = Modifier
                    .testTag("btn_mcp_copy_endpoint")
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(colorScheme.onBackground.copy(alpha = 0.08f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = LocalIndication.current,
                        role = Role.Button,
                        onClick = { onCopyEndpoint(primaryEndpoint) },
                    )
                    .semantics { contentDescription = copyDesc },
                contentAlignment = Alignment.Center,
            ) {
                MiuixIcon(
                    modifier = Modifier.size(18.dp),
                    imageVector = AppIcons.Copy,
                    contentDescription = null,
                    tint = colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
private fun ExternalMcpSection(
    servers: List<McpServerConfig>,
    probingServerIds: Set<String>,
    probeResults: Map<String, McpProbeResult>,
    onAddServer: () -> Unit,
    onEditServer: (McpServerConfig) -> Unit,
    onToggleServer: (String) -> Unit,
    onProbeServer: (McpServerConfig) -> Unit,
    onDeleteServer: (McpServerConfig) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        McpSectionHeader(title = stringResource(R.string.mcp_external_section))
        PreferenceGroup {
            if (servers.isEmpty()) {
                MiuixText(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                        .testTag("text_mcp_external_empty"),
                    text = stringResource(R.string.mcp_external_empty),
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            } else {
                servers.forEach { server ->
                    ExternalMcpServerCardRow(
                        server = server,
                        isProbing = server.id in probingServerIds,
                        probeResult = probeResults[server.id],
                        onToggle = { onToggleServer(server.id) },
                        onEdit = { onEditServer(server) },
                        onProbe = { onProbeServer(server) },
                        onDelete = { onDeleteServer(server) },
                    )
                }
            }
            ClickablePreferenceItem(
                modifier = Modifier.testTag("btn_mcp_add_server"),
                title = stringResource(R.string.mcp_add_server),
                icon = AppIcons.Add,
                onClick = onAddServer,
            )
        }
    }
}

@Composable
private fun ExternalMcpServerCardRow(
    server: McpServerConfig,
    isProbing: Boolean,
    probeResult: McpProbeResult?,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onProbe: () -> Unit,
    onDelete: () -> Unit,
) {
    val colorScheme = MiuixTheme.colorScheme
    val editDesc = stringResource(R.string.mcp_edit_server)
    val deleteDesc = stringResource(R.string.mcp_delete_server)
    val transportLabel = when (server.transport) {
        McpTransport.STREAMABLE_HTTP -> stringResource(R.string.mcp_transport_streamable_http)
        McpTransport.SSE -> stringResource(R.string.mcp_transport_sse)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("item_mcp_server_${server.id}"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    MiuixText(
                        text = server.name,
                        style = MiuixTheme.textStyles.body1,
                        fontWeight = FontWeight.Medium,
                        color = colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    MiuixText(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(colorScheme.primary.copy(alpha = 0.14f))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        text = transportLabel,
                        style = MiuixTheme.textStyles.footnote2,
                        color = colorScheme.primary,
                    )
                }
                MiuixText(
                    text = server.url,
                    style = MiuixTheme.textStyles.footnote1,
                    color = colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            AppSwitch(
                modifier = Modifier.testTag("switch_mcp_server_${server.id}"),
                isChecked = server.isEnabled,
                onCheckedChange = { onToggle() },
            )
        }

        if (probeResult != null) {
            ProbeResultBadge(result = probeResult, serverId = server.id)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MiuixTextButton(
                modifier = Modifier.testTag("btn_mcp_probe_${server.id}"),
                text = if (isProbing) {
                    stringResource(R.string.mcp_testing)
                } else {
                    stringResource(R.string.mcp_test_connection)
                },
                enabled = !isProbing,
                onClick = onProbe,
            )
            Spacer(modifier = Modifier.weight(1f))
            SmallActionIcon(
                icon = AppIcons.Edit,
                contentDescription = editDesc,
                testTag = "btn_mcp_edit_${server.id}",
                onClick = onEdit,
            )
            SmallActionIcon(
                icon = AppIcons.Delete,
                contentDescription = deleteDesc,
                testTag = "btn_mcp_delete_${server.id}",
                onClick = onDelete,
            )
        }
    }
}

@Composable
private fun ProbeResultBadge(
    result: McpProbeResult,
    serverId: String,
) {
    val (bgColor, textColor, summary) = when (result) {
        is McpProbeResult.Connected -> Triple(
            StatusGreen.copy(alpha = 0.14f),
            StatusGreen,
            stringResource(R.string.mcp_probe_connected, result.tools.size, result.serverName),
        )

        is McpProbeResult.Failed -> Triple(
            StatusRed.copy(alpha = 0.14f),
            StatusRed,
            stringResource(R.string.mcp_probe_failed, result.reason),
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(bgColor)
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag("probe_result_mcp_$serverId"),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        MiuixText(
            text = summary,
            style = MiuixTheme.textStyles.footnote1,
            fontWeight = FontWeight.Medium,
            color = textColor,
        )
        if (result is McpProbeResult.Connected && result.tools.isNotEmpty()) {
            val toolNames = result.tools.joinToString(", ") { it.name }
            MiuixText(
                text = stringResource(R.string.mcp_tools_discovered, toolNames),
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SmallActionIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    testTag: String,
    onClick: () -> Unit,
) {
    val colorScheme = MiuixTheme.colorScheme
    Box(
        modifier = Modifier
            .testTag(testTag)
            .size(32.dp)
            .clip(CircleShape)
            .background(colorScheme.onBackground.copy(alpha = 0.08f))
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
            modifier = Modifier.size(18.dp),
            imageVector = icon,
            contentDescription = null,
            tint = colorScheme.onSurfaceVariantSummary,
        )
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
        content = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                TextField(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_mcp_local_token"),
                    value = tokenText,
                    onValueChange = { tokenText = it },
                    label = stringResource(R.string.mcp_local_token_hint),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, autoCorrectEnabled = false),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MiuixTextButton(
                        modifier = Modifier.testTag("btn_mcp_generate_token"),
                        text = stringResource(R.string.mcp_generate_token),
                        onClick = { tokenText = onGenerate() },
                    )
                    if (tokenText.isNotEmpty()) {
                        MiuixTextButton(
                            modifier = Modifier.testTag("btn_mcp_clear_token"),
                            text = stringResource(R.string.mcp_clear_token),
                            onClick = { tokenText = "" },
                        )
                    }
                }
            }
        },
        confirmButton = { DoneButton(onClick = { onSave(tokenText) }) },
        dismissButton = { CancelButton(onClick = onDismiss) },
    )
}

@Composable
private fun EditMcpServerDialog(
    existing: McpServerConfig?,
    onDismiss: () -> Unit,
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
    var hasError by rememberSaveable { mutableStateOf(false) }

    AppDialog(
        title = stringResource(if (existing == null) R.string.mcp_add_server else R.string.mcp_edit_server),
        onDismissRequest = onDismiss,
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
                        hasError = false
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
                        hasError = false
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
                if (hasError) {
                    MiuixText(
                        text = stringResource(R.string.mcp_server_invalid),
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
                    if (!candidate.isValid()) {
                        hasError = true
                    } else {
                        onSave(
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
