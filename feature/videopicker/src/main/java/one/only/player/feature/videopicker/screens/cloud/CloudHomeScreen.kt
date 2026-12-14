package one.only.player.feature.videopicker.screens.cloud

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Card as MaterialCard
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.MenuDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.itos.coui.layout.Group
import com.itos.coui.layout.Item
import com.itos.coui.menu.CouiMenuItem
import com.itos.coui.menu.Menu as CouiMenu
import com.itos.coui.text.CouiTextKind
import com.itos.coui.text.Text as CouiText
import one.only.player.core.common.needsLocalNetworkPermission
import one.only.player.core.model.DesignSystem
import one.only.player.core.model.RemoteServer
import one.only.player.core.model.ServerProtocol
import one.only.player.core.ui.R
import one.only.player.core.ui.components.AppDialog
import one.only.player.core.ui.components.AppDialogHost
import one.only.player.core.ui.components.AppIconButton
import one.only.player.core.ui.components.AppIconButton as IconButton
import one.only.player.core.ui.components.AppScaffold
import one.only.player.core.ui.components.AppTopAppBar
import one.only.player.core.ui.components.CancelButton
import one.only.player.core.ui.components.PageContentTopPadding
import one.only.player.core.ui.components.PreferenceSwitch
import one.only.player.core.ui.designsystem.AppIcons
import one.only.player.core.ui.designsystem.LocalDesignSystem
import one.only.player.core.ui.designsystem.components.AppIcon
import one.only.player.core.ui.designsystem.components.AppPreferenceRow
import one.only.player.core.ui.designsystem.components.AppText
import one.only.player.core.ui.designsystem.components.AppTextButton
import one.only.player.core.ui.designsystem.components.AppTextField
import one.only.player.core.ui.designsystem.components.AppTextRole
import one.only.player.core.ui.designsystem.components.appListSpacing
import one.only.player.core.ui.designsystem.components.appPageTopPadding
import one.only.player.core.ui.designsystem.components.rememberAppColors
import one.only.player.core.ui.designsystem.components.rememberAppScrollBehavior
import one.only.player.core.ui.extensions.copy
import one.only.player.core.ui.extensions.withBottomFallback
import one.only.player.feature.videopicker.composables.MediaMessageActionButton
import one.only.player.feature.videopicker.composables.MediaMessageState
import one.only.player.feature.videopicker.composables.RequestLocalNetworkPermissionIfNeeded
import one.only.player.feature.videopicker.composables.rememberLocalNetworkPermissionState
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.DropdownArrowEndAction
import top.yukonga.miuix.kmp.basic.DropdownImpl
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.ListPopupColumn
import top.yukonga.miuix.kmp.basic.PopupPositionProvider
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.window.WindowListPopup

@Composable
fun CloudHomeRoute(
    viewModel: CloudHomeViewModel = hiltViewModel(),
    onNavigateUp: () -> Unit,
    onServerClick: (Long) -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val localNetworkPermissionState = rememberLocalNetworkPermissionState()
    var pendingServerId by rememberSaveable { mutableStateOf<Long?>(null) }

    RequestLocalNetworkPermissionIfNeeded(permissionState = localNetworkPermissionState)

    LaunchedEffect(localNetworkPermissionState.isGranted, pendingServerId) {
        val serverId = pendingServerId ?: return@LaunchedEffect
        if (needsLocalNetworkPermission() && !localNetworkPermissionState.isGranted) {
            return@LaunchedEffect
        }
        pendingServerId = null
        onServerClick(serverId)
    }

    CloudHomeScreen(
        uiState = uiState,
        onNavigateUp = onNavigateUp,
        onServerClick = { serverId ->
            if (needsLocalNetworkPermission() && !localNetworkPermissionState.isGranted) {
                pendingServerId = serverId
                localNetworkPermissionState.launchPermissionRequest()
                return@CloudHomeScreen
            }
            onServerClick(serverId)
        },
        onEvent = viewModel::onEvent,
    )
}

@Composable
internal fun CloudHomeScreen(
    uiState: CloudHomeUiState,
    onNavigateUp: () -> Unit = {},
    onServerClick: (Long) -> Unit = {},
    onEvent: (CloudHomeEvent) -> Unit = {},
) {
    var shouldShowAddDialog by rememberSaveable { mutableStateOf(false) }
    var editingServer: RemoteServer? by remember { mutableStateOf(null) }
    var deletingServer: RemoteServer? by remember { mutableStateOf(null) }
    val scrollBehavior = rememberAppScrollBehavior()

    AppScaffold(
        topBar = {
            AppTopAppBar(
                title = stringResource(R.string.cloud_servers),
                scrollBehavior = scrollBehavior,
                actions = {
                    IconButton(
                        onClick = { shouldShowAddDialog = true },
                        modifier = Modifier.testTag("btn_cloud_add_server"),
                    ) {
                        AppIcon(
                            imageVector = AppIcons.Add,
                            contentDescription = stringResource(R.string.add_server),
                        )
                    }
                },
            )
        },
        contentWindowInsets = WindowInsets.displayCutout,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(scrollBehavior.nestedScrollConnection)
                .padding(top = innerPadding.calculateTopPadding())
                .padding(start = innerPadding.calculateStartPadding(LocalLayoutDirection.current)),
        ) {
            val contentPadding = innerPadding.copy(top = appPageTopPadding(PageContentTopPadding), start = 0.dp).withBottomFallback()
            if (uiState.servers.isEmpty()) {
                EmptyCloudHomeContent(
                    contentPadding = contentPadding,
                    onAddServerClick = { shouldShowAddDialog = true },
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize(),
                    contentPadding = contentPadding,
                    verticalArrangement = Arrangement.spacedBy(appListSpacing(12.dp)),
                ) {
                    items(uiState.servers, key = { it.id }) { server ->
                        ServerListItem(
                            server = server,
                            onClick = { onServerClick(server.id) },
                            onEditClick = { editingServer = server },
                            onDeleteClick = { deletingServer = server },
                        )
                    }
                }
            }
        }
    }

    AppDialogHost(dialog = Unit.takeIf { shouldShowAddDialog }) {
        AddEditServerDialog(
            server = null,
            onDismiss = { shouldShowAddDialog = false },
            onSave = { server ->
                onEvent(CloudHomeEvent.SaveServer(server))
                shouldShowAddDialog = false
            },
        )
    }

    AppDialogHost(dialog = editingServer) { server ->
        AddEditServerDialog(
            server = server,
            onDismiss = { editingServer = null },
            onSave = { updated ->
                onEvent(CloudHomeEvent.SaveServer(updated))
                editingServer = null
            },
        )
    }

    deletingServer?.let { server ->
        AppDialog(
            onDismissRequest = { deletingServer = null },
            title = stringResource(R.string.delete_server),
            content = {
                AppText(text = stringResource(R.string.delete_server_confirmation, server.name))
            },
            confirmButton = {
                AppTextButton(
                    modifier = Modifier.testTag("btn_cloud_delete_server_confirm"),
                    text = stringResource(R.string.delete),
                    onClick = {
                        onEvent(CloudHomeEvent.DeleteServer(server.id))
                        deletingServer = null
                    },
                    isPrimary = true,
                )
            },
            dismissButton = { CancelButton(onClick = { deletingServer = null }) },
        )
    }
}

@Composable
private fun EmptyCloudHomeContent(
    contentPadding: PaddingValues,
    onAddServerClick: () -> Unit,
) {
    MediaMessageState(
        icon = AppIcons.Cloud,
        title = stringResource(R.string.no_servers_configured),
        message = stringResource(R.string.empty_cloud_servers_hint),
        contentPadding = contentPadding,
        action = {
            MediaMessageActionButton(
                text = stringResource(R.string.add_server),
                icon = AppIcons.Add,
                onClick = onAddServerClick,
                testTag = "btn_cloud_empty_add_server",
            )
        },
    )
}

@Composable
private fun ServerListItem(
    server: RemoteServer,
    onClick: () -> Unit,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit,
) {
    if (LocalDesignSystem.current == DesignSystem.COUI) {
        Group(modifier = Modifier.testTag("cloud_server_item_${server.id}")) {
            Item(
                onClick = onClick,
                icon = {
                    AppIcon(
                        imageVector = AppIcons.Cloud,
                        contentDescription = null,
                        modifier = Modifier.size(25.dp),
                    )
                },
                trailing = {
                    Row {
                        AppIconButton(onClick = onEditClick) {
                            AppIcon(
                                imageVector = AppIcons.Edit,
                                contentDescription = stringResource(R.string.edit_server),
                            )
                        }
                        AppIconButton(onClick = onDeleteClick) {
                            AppIcon(
                                imageVector = AppIcons.Delete,
                                contentDescription = stringResource(R.string.delete_server),
                            )
                        }
                    }
                },
            ) {
                Column {
                    CouiText(
                        text = server.name.ifBlank { server.host },
                        kind = CouiTextKind.ItemTitle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    CouiText(
                        text = "${server.protocol.name} · ${server.host}${server.port?.let { ":$it" } ?: ""}",
                        kind = CouiTextKind.ItemSummary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        return
    }
    if (LocalDesignSystem.current == DesignSystem.MATERIAL3) {
        MaterialCard(
            onClick = onClick,
            modifier = Modifier
                .padding(horizontal = 12.dp)
                .testTag("cloud_server_item_${server.id}"),
        ) {
            Box(
                modifier = Modifier.padding(start = 10.dp, end = 16.dp, top = 10.dp, bottom = 10.dp),
            ) {
                ServerItemRowContent(
                    server = server,
                    onEditClick = onEditClick,
                    onDeleteClick = onDeleteClick,
                )
            }
        }
        return
    }
    Card(
        modifier = Modifier
            .padding(horizontal = 12.dp)
            .testTag("cloud_server_item_${server.id}"),
        onClick = onClick,
        showIndication = true,
        insideMargin = PaddingValues(start = 10.dp, end = 16.dp, top = 10.dp, bottom = 10.dp),
    ) {
        ServerItemRowContent(
            server = server,
            onEditClick = onEditClick,
            onDeleteClick = onDeleteClick,
        )
    }
}

@Composable
private fun ServerItemRowContent(
    server: RemoteServer,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit,
) {
    Row(
        modifier = Modifier.heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .padding(end = 10.dp)
                .size(40.dp),
            contentAlignment = Alignment.Center,
        ) {
            AppIcon(
                imageVector = AppIcons.Cloud,
                contentDescription = null,
                modifier = Modifier.size(25.dp),
            )
        }
        Column(
            modifier = Modifier.weight(1f),
        ) {
            AppText(
                text = server.name.ifBlank { server.host },
                maxLines = 1,
                role = AppTextRole.TITLE3,
                fontSize = 17.sp,
                color = rememberAppColors().onSurface,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
            AppText(
                text = "${server.protocol.name} · ${server.host}${server.port?.let { ":$it" } ?: ""}",
                maxLines = 1,
                role = AppTextRole.BODY2,
                color = rememberAppColors().onSurfaceVariant,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
        }
        Row {
            IconButton(onClick = onEditClick) {
                AppIcon(
                    imageVector = AppIcons.Edit,
                    contentDescription = stringResource(R.string.edit_server),
                )
            }
            IconButton(onClick = onDeleteClick) {
                AppIcon(
                    imageVector = AppIcons.Delete,
                    contentDescription = stringResource(R.string.delete_server),
                )
            }
        }
    }
}

@Composable
private fun AddEditServerDialog(
    server: RemoteServer?,
    onDismiss: () -> Unit,
    onSave: (RemoteServer) -> Unit,
) {
    val isEditing = server != null
    val name = rememberTextFieldState(server?.name ?: "")
    var protocol by rememberSaveable { mutableStateOf(server?.protocol ?: ServerProtocol.WEBDAV) }
    val host = rememberTextFieldState(server?.host ?: "")
    val port = rememberTextFieldState(server?.port?.toString() ?: "")
    val path = rememberTextFieldState(server?.path ?: "/")
    val username = rememberTextFieldState(server?.username ?: "")
    val password = rememberTextFieldState(server?.password ?: "")
    var isPasswordVisible by rememberSaveable { mutableStateOf(false) }
    var isProxyEnabled by rememberSaveable { mutableStateOf(server?.isProxyEnabled ?: false) }
    val proxyHost = rememberTextFieldState(server?.proxyHost ?: "")
    val proxyPort = rememberTextFieldState(server?.proxyPort?.toString() ?: "")
    val digitsOnly = remember {
        InputTransformation {
            if (asCharSequence().any { it !in '0'..'9' }) revertAllChanges()
        }
    }
    val passwordMask = remember {
        OutputTransformation {
            if (length > 0) replace(0, length, "•".repeat(length))
        }
    }
    AppDialog(
        modifier = Modifier.testTag("dialog_cloud_server"),
        onDismissRequest = onDismiss,
        title = stringResource(
            if (isEditing) R.string.edit_server else R.string.add_server,
        ),
        content = {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ServerProtocolPreference(protocol = protocol, onSelect = { protocol = it })

                AppTextField(
                    state = name,
                    label = stringResource(R.string.server_name),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("input_cloud_server_name"),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    AppTextField(
                        state = host,
                        label = stringResource(R.string.server_host),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("input_cloud_server_host"),
                    )
                    AppTextField(
                        state = port,
                        inputTransformation = digitsOnly,
                        label = stringResource(R.string.server_port),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.width(140.dp).testTag("input_cloud_server_port"),
                    )
                }
                AppTextField(
                    state = path,
                    label = stringResource(R.string.server_path),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("input_cloud_server_path"),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    AppTextField(
                        state = username,
                        label = stringResource(R.string.server_username),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("input_cloud_server_username"),
                    )
                    AppTextField(
                        state = password,
                        label = stringResource(R.string.server_password),
                        singleLine = true,
                        outputTransformation = if (isPasswordVisible) null else passwordMask,
                        trailingIcon = {
                            AppIconButton(onClick = { isPasswordVisible = !isPasswordVisible }) {
                                AppIcon(
                                    imageVector = if (isPasswordVisible) {
                                        Icons.Filled.VisibilityOff
                                    } else {
                                        Icons.Filled.Visibility
                                    },
                                    contentDescription = stringResource(
                                        if (isPasswordVisible) R.string.hide_password else R.string.show_password,
                                    ),
                                )
                            }
                        },
                        modifier = Modifier.weight(1f).testTag("input_cloud_server_password"),
                    )
                }

                PreferenceSwitch(
                    modifier = Modifier
                        .then(
                            if (LocalDesignSystem.current != DesignSystem.MIUIX) {
                                Modifier
                            } else {
                                Modifier.squircleClip(16.dp)
                            },
                        )
                        .testTag("switch_cloud_server_proxy"),
                    title = stringResource(R.string.proxy_settings),
                    isChecked = isProxyEnabled,
                    onClick = { isProxyEnabled = !isProxyEnabled },
                )
                if (isProxyEnabled) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        AppTextField(
                            state = proxyHost,
                            label = stringResource(R.string.proxy_host),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("input_cloud_server_proxy_host"),
                        )
                        AppTextField(
                            state = proxyPort,
                            inputTransformation = digitsOnly,
                            label = stringResource(R.string.proxy_port),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.width(140.dp).testTag("input_cloud_server_proxy_port"),
                        )
                    }
                }
            }
        },
        confirmButton = {
            AppTextButton(
                modifier = Modifier.testTag("btn_cloud_server_save"),
                text = stringResource(R.string.save),
                isEnabled = host.text.isNotBlank(),
                isPrimary = true,
                onClick = {
                    val result = RemoteServer(
                        id = server?.id ?: 0,
                        name = name.text.toString().trim(),
                        protocol = protocol,
                        host = host.text.toString().trim(),
                        port = port.text.toString().toIntOrNull(),
                        path = path.text.toString().ifBlank { "/" },
                        username = username.text.toString(),
                        password = password.text.toString(),
                        isProxyEnabled = isProxyEnabled,
                        proxyHost = proxyHost.text.toString().trim(),
                        proxyPort = proxyPort.text.toString().toIntOrNull(),
                    )
                    onSave(result)
                },
            )
        },
        dismissButton = { CancelButton(onClick = onDismiss) },
    )
}

@Composable
private fun ServerProtocolPreference(
    protocol: ServerProtocol,
    onSelect: (ServerProtocol) -> Unit,
) {
    var isExpanded by remember { mutableStateOf(false) }
    var isHeld by remember { mutableStateOf(false) }
    if (LocalDesignSystem.current == DesignSystem.COUI) {
        Item(
            modifier = Modifier.testTag("item_cloud_server_protocol"),
            onClick = { isExpanded = !isExpanded },
            summary = {
                CouiText(text = protocol.name, kind = CouiTextKind.ItemSummary)
            },
            trailing = {
                AppIcon(imageVector = AppIcons.ExpandMore, contentDescription = null)
            },
        ) {
            CouiText(text = stringResource(R.string.server_protocol), kind = CouiTextKind.ItemTitle)
        }
        CouiMenu(
            expanded = isExpanded,
            onDismissRequest = { isExpanded = false },
            items = ServerProtocol.entries.map { item ->
                CouiMenuItem(value = item, text = item.name)
            },
            onItemClick = { item ->
                onSelect(item.value)
                isExpanded = false
            },
        )
        return
    }
    if (LocalDesignSystem.current == DesignSystem.MATERIAL3) {
        Box {
            AppPreferenceRow(
                modifier = Modifier.testTag("item_cloud_server_protocol"),
                title = stringResource(R.string.server_protocol),
                summary = protocol.name,
                onClick = { isExpanded = !isExpanded },
            )
            AppIcon(
                imageVector = AppIcons.ExpandMore,
                contentDescription = null,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 16.dp),
            )
            DropdownMenuPopup(
                expanded = isExpanded,
                onDismissRequest = { isExpanded = false },
            ) {
                DropdownMenuGroup(shapes = MenuDefaults.groupShape(0, 1)) {
                    ServerProtocol.entries.forEachIndexed { index, item ->
                        DropdownMenuItem(
                            onClick = {
                                onSelect(item)
                                isExpanded = false
                            },
                            text = { AppText(text = item.name, role = AppTextRole.BODY1) },
                            shape = MenuDefaults.itemShape(index, ServerProtocol.entries.size).shape,
                            modifier = Modifier.testTag("option_cloud_server_protocol_${item.name.lowercase()}"),
                        )
                    }
                }
            }
        }
        return
    }
    BasicComponent(
        title = stringResource(R.string.server_protocol),
        summary = protocol.name,
        modifier = Modifier.squircleClip(16.dp).testTag("item_cloud_server_protocol"),
        role = Role.DropdownList,
        holdDownState = isHeld,
        onClick = {
            isExpanded = !isExpanded
            if (isExpanded) isHeld = true
        },
        endActions = {
            DropdownArrowEndAction(rememberAppColors().onSurfaceVariantActions)
            WindowListPopup(
                show = isExpanded,
                alignment = PopupPositionProvider.Align.End,
                popupModifier = Modifier.semantics { testTagsAsResourceId = true },
                onDismissRequest = { isExpanded = false },
                onDismissFinished = { isHeld = false },
            ) {
                ListPopupColumn {
                    ServerProtocol.entries.forEachIndexed { index, item ->
                        Box(
                            modifier = Modifier.fillMaxWidth().squircleClip(16.dp).testTag("option_cloud_server_protocol_${item.name.lowercase()}"),
                            propagateMinConstraints = true,
                        ) {
                            DropdownImpl(
                                item = DropdownItem(text = item.name),
                                optionSize = ServerProtocol.entries.size,
                                index = index,
                                isSelected = protocol == item,
                                onSelectedIndexChange = {
                                    onSelect(item)
                                    isExpanded = false
                                },
                            )
                        }
                    }
                }
            }
        },
    )
}
