package one.only.player.feature.player.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import one.only.player.core.ui.R as coreUiR
import one.only.player.feature.player.cast.CastDevice
import one.only.player.feature.player.cast.CastErrorReason
import one.only.player.feature.player.cast.CastSessionState
import one.only.player.feature.player.ui.panel.PanelActionButton
import one.only.player.feature.player.ui.panel.PanelOptionList
import one.only.player.feature.player.ui.panel.PanelOptionRow
import one.only.player.feature.player.ui.panel.rememberPlayerPanelTokens
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.theme.MiuixTheme

// 投屏设备发现与手动连接面板，沿用 FloatingPlayerPanel 与 PanelOptionRow 视觉体系。
@Composable
internal fun CastPanelContent(
    castState: CastSessionState,
    onStartDiscovery: () -> Unit,
    onStopDiscovery: () -> Unit,
    onSelectDevice: (CastDevice) -> Unit,
    onManualConnect: (String) -> Unit,
    onDisconnect: () -> Unit,
) {
    val tokens = rememberPlayerPanelTokens()
    var isManualInputExpanded by rememberSaveable { mutableStateOf(false) }
    var manualAddress by rememberSaveable { mutableStateOf("") }

    DisposableEffect(Unit) {
        onStartDiscovery()
        onDispose { onStopDiscovery() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("panel_cast_devices")
            .padding(horizontal = 16.dp)
            .padding(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        CastDiscoveryStatusRow(castState = castState)

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(tokens.itemSpacing),
        ) {
            if (castState.devices.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(tokens.itemCornerRadius))
                        .background(tokens.itemColor)
                        .padding(horizontal = 16.dp, vertical = 22.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    MiuixText(
                        text = stringResource(
                            if (castState.isScanning) {
                                coreUiR.string.cast_scanning
                            } else {
                                coreUiR.string.cast_no_devices
                            },
                        ),
                        color = tokens.secondaryContentColor,
                        style = MiuixTheme.textStyles.body2,
                    )
                }
            } else {
                PanelOptionList {
                    castState.devices.forEachIndexed { index, device ->
                        val isConnected = castState.isCastingActive && castState.activeDevice?.id == device.id
                        val description = buildString {
                            append(device.host)
                            if (isConnected) {
                                append(" · ")
                                append(stringResource(coreUiR.string.cast_connected))
                            }
                        }
                        PanelOptionRow(
                            isSelected = isConnected,
                            text = device.friendlyName,
                            description = description,
                            testTag = "item_cast_device_$index",
                            onClick = { onSelectDevice(device) },
                        )
                    }
                }
            }

            if (isManualInputExpanded) {
                CastManualAddressRow(
                    address = manualAddress,
                    errorReason = castState.errorReason,
                    onAddressChange = { manualAddress = it },
                    onSubmit = { onManualConnect(manualAddress) },
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PanelActionButton(
                modifier = Modifier
                    .weight(1f)
                    .testTag("btn_cast_manual_toggle"),
                text = stringResource(coreUiR.string.cast_manual_connect),
                onClick = { isManualInputExpanded = !isManualInputExpanded },
            )
            if (castState.isRemoteControlled) {
                PanelActionButton(
                    modifier = Modifier
                        .weight(1f)
                        .testTag("btn_cast_panel_disconnect"),
                    text = stringResource(coreUiR.string.cast_disconnect),
                    isProminent = true,
                    onClick = onDisconnect,
                )
            } else {
                PanelActionButton(
                    modifier = Modifier
                        .weight(1f)
                        .testTag("btn_cast_rescan"),
                    text = stringResource(coreUiR.string.cast_rescan),
                    isProminent = castState.devices.isEmpty(),
                    onClick = onStartDiscovery,
                )
            }
        }
    }
}

@Composable
private fun CastDiscoveryStatusRow(
    castState: CastSessionState,
) {
    val tokens = rememberPlayerPanelTokens()
    val statusText = when {
        castState.isConnecting -> stringResource(
            coreUiR.string.cast_connecting_to,
            castState.activeDevice?.friendlyName.orEmpty(),
        )

        castState.isScanning -> stringResource(coreUiR.string.cast_scanning)
        castState.devices.isNotEmpty() -> stringResource(coreUiR.string.cast_devices_found, castState.devices.size)
        else -> stringResource(coreUiR.string.cast_no_devices)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(tokens.itemColor)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (castState.isScanning || castState.isConnecting) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
                color = tokens.accentColor,
            )
        } else {
            val dotColor = if (castState.devices.isNotEmpty()) tokens.accentColor else tokens.secondaryContentColor
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(dotColor),
            )
        }
        MiuixText(
            modifier = Modifier.weight(1f),
            text = statusText,
            color = tokens.secondaryContentColor,
            style = MiuixTheme.textStyles.footnote1,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        MiuixText(
            text = "DLNA",
            color = tokens.accentColor,
            style = MiuixTheme.textStyles.footnote1,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun CastManualAddressRow(
    address: String,
    errorReason: CastErrorReason?,
    onAddressChange: (String) -> Unit,
    onSubmit: () -> Unit,
) {
    val tokens = rememberPlayerPanelTokens()
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(tokens.itemColor)
                    .border(1.dp, tokens.containerBorderColor, RoundedCornerShape(16.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                if (address.isEmpty()) {
                    MiuixText(
                        text = stringResource(coreUiR.string.cast_manual_address_hint),
                        color = tokens.secondaryContentColor,
                        style = MiuixTheme.textStyles.body2,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = address,
                    onValueChange = onAddressChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_cast_manual_address"),
                    singleLine = true,
                    textStyle = MiuixTheme.textStyles.body2.copy(color = tokens.contentColor),
                    cursorBrush = SolidColor(tokens.accentColor),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { onSubmit() }),
                )
            }
            PanelActionButton(
                modifier = Modifier
                    .testTag("btn_cast_manual_connect")
                    .fillMaxWidth(0.28f),
                text = stringResource(coreUiR.string.cast_connect),
                isProminent = true,
                isEnabled = address.isNotBlank(),
                onClick = onSubmit,
            )
        }
        if (errorReason != null) {
            MiuixText(
                text = stringResource(errorReason.toMessageResId()),
                color = MaterialTheme.colorScheme.error,
                style = MiuixTheme.textStyles.footnote1,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }
}

internal fun CastErrorReason.toMessageResId(): Int = when (this) {
    CastErrorReason.CONNECT_FAILED -> coreUiR.string.cast_error_connect_failed
    CastErrorReason.INVALID_ADDRESS -> coreUiR.string.cast_error_invalid_address
    CastErrorReason.NO_NETWORK -> coreUiR.string.cast_error_no_network
    CastErrorReason.MEDIA_UNAVAILABLE -> coreUiR.string.cast_error_media_unavailable
}
