package one.only.player.feature.videopicker.screens.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import one.only.player.core.model.AppEntry
import one.only.player.core.model.ApplicationPreferences
import one.only.player.core.model.HomeShortcuts
import one.only.player.core.ui.R
import one.only.player.core.ui.components.AppIconButton
import one.only.player.core.ui.designsystem.AppIcons
import one.only.player.core.ui.designsystem.icon
import one.only.player.core.ui.designsystem.labelRes
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowBottomSheet

@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun ShortcutPanel(
    preferences: ApplicationPreferences,
    onEvent: (HomeEvent) -> Unit,
    onOpen: (AppEntry) -> Unit,
) {
    var shouldShowMore by rememberSaveable { mutableStateOf(false) }
    var isEditing by rememberSaveable { mutableStateOf(false) }
    var slot by rememberSaveable { mutableIntStateOf(0) }
    var pendingEntry by remember { mutableStateOf<AppEntry?>(null) }
    val pinned = preferences.homeShortcuts.visible(preferences.isRecycleBinEnabled)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(MiuixTheme.colorScheme.surfaceContainer)
            .padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        pinned.forEach { entry ->
            ShortcutTile(entry, Modifier.weight(1f).testTag("home_shortcut_${entry.name.lowercase()}")) { onOpen(entry) }
        }
        ShortcutTile(null, Modifier.weight(1f).testTag("btn_home_more")) { shouldShowMore = true }
    }
    WindowBottomSheet(
        show = shouldShowMore,
        modifier = Modifier.semantics { testTagsAsResourceId = true },
        title = stringResource(if (isEditing) R.string.home_edit_shortcuts else R.string.more_actions),
        startAction = { Spacer(Modifier.size(44.dp)) },
        endAction = {
            AppIconButton(onClick = { isEditing = !isEditing }, modifier = Modifier.testTag("btn_home_edit")) {
                Icon(
                    if (isEditing) AppIcons.Check else AppIcons.Edit,
                    stringResource(if (isEditing) R.string.menu_reorder_done else R.string.home_edit_shortcuts),
                    tint = MiuixTheme.colorScheme.primary,
                )
            }
        },
        onDismissRequest = { shouldShowMore = false },
        onDismissFinished = {
            isEditing = false
            slot = 0
            // 退出后再分发，避免分页和窗口同时播放动画。
            val target = pendingEntry
            pendingEntry = null
            target?.let(onOpen)
        },
    ) {
        ShortcutSheetContent(
            pinned = pinned,
            isRecycleBinEnabled = preferences.isRecycleBinEnabled,
            editingSlot = slot.takeIf { isEditing },
            onSelectSlot = { slot = it },
            onSelect = { entry ->
                if (isEditing) {
                    onEvent(HomeEvent.Assign(slot, entry))
                } else {
                    pendingEntry = entry
                    shouldShowMore = false
                }
            },
        )
    }
}

@Composable
private fun ShortcutSheetContent(
    pinned: List<AppEntry>,
    isRecycleBinEnabled: Boolean,
    editingSlot: Int?,
    onSelectSlot: (Int) -> Unit,
    onSelect: (AppEntry) -> Unit,
) {
    val available = HomeShortcuts.available(isRecycleBinEnabled).filter { editingSlot != null || it !in pinned }
    val active = editingSlot?.let(pinned::get)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .testTag("home_more_panel"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (editingSlot != null) ShortcutSlots(pinned, editingSlot, onSelectSlot)
        EntryGroup(R.string.media_library, available.filter { it in HomeShortcuts.library }, active, onSelect)
        EntryGroup(R.string.home_tools, available.filter { it in HomeShortcuts.tools }, active, onSelect)
        if (editingSlot == null) NavigationAction { onSelect(AppEntry.NAVIGATION) }
    }
}

@Composable
private fun ShortcutSlots(
    pinned: List<AppEntry>,
    editingSlot: Int,
    onSelectSlot: (Int) -> Unit,
) {
    Text(
        text = stringResource(R.string.home_edit_hint),
        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        fontSize = 13.sp,
    )
    Row(Modifier.fillMaxWidth()) {
        pinned.forEachIndexed { index, entry ->
            ShortcutTile(entry, Modifier.weight(1f).testTag("shortcut_slot_$index"), index == editingSlot) {
                onSelectSlot(index)
            }
        }
    }
}

@Composable
private fun NavigationAction(onClick: () -> Unit) {
    val colors = MiuixTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.onSurface.copy(alpha = 0.05f))
            .testTag("btn_home_navigation")
            .clickable(onClick = onClick)
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(AppIcons.BottomBarStyle, null, Modifier.size(22.dp), tint = colors.onSurface)
        Text(stringResource(R.string.customize_navigation), Modifier.weight(1f), fontSize = 15.sp)
        NextArrow()
    }
}

@Composable
private fun EntryGroup(
    title: Int,
    entries: List<AppEntry>,
    active: AppEntry?,
    onSelect: (AppEntry) -> Unit,
) {
    Column {
        HomeSectionTitle(stringResource(title), Modifier.padding(horizontal = 6.dp))
        entries.chunked(4).forEach { row -> EntryRow(row, active, onSelect) }
    }
}

@Composable
private fun EntryRow(
    row: List<AppEntry>,
    active: AppEntry?,
    onSelect: (AppEntry) -> Unit,
) {
    Row(Modifier.fillMaxWidth()) {
        row.forEach { entry ->
            ShortcutTile(
                entry = entry,
                modifier = Modifier.weight(1f).testTag("home_more_${entry.name.lowercase()}"),
                isSelected = active?.let { it == entry },
            ) { onSelect(entry) }
        }
        if (row.size < 4) Spacer(Modifier.weight(4f - row.size))
    }
}

@Composable
private fun ShortcutTile(
    entry: AppEntry?,
    modifier: Modifier,
    isSelected: Boolean? = null,
    onClick: () -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    val tint = if (isSelected == true) colors.primary else colors.onSurface
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (isSelected == true) colors.primary.copy(alpha = 0.12f) else Color.Transparent)
            .semantics { if (isSelected != null) selected = isSelected }
            .clickable(onClick = onClick)
            .heightIn(min = 70.dp)
            .padding(horizontal = 2.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterVertically),
    ) {
        Icon(entry?.icon() ?: AppIcons.DashBoard, null, Modifier.size(25.dp), tint = tint)
        Text(
            text = stringResource(entry?.labelRes ?: R.string.more_actions),
            color = tint,
            fontSize = 12.sp,
            lineHeight = 15.sp,
            maxLines = 2,
            textAlign = TextAlign.Center,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
