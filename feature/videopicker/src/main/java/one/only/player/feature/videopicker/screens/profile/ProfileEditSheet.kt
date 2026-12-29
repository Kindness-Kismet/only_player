package one.only.player.feature.videopicker.screens.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import one.only.player.core.model.AppEntry
import one.only.player.core.model.ProfilePreferences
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
internal fun ProfileEditSheet(
    shouldShow: Boolean,
    profile: ProfilePreferences,
    isRecycleBinEnabled: Boolean,
    onEvent: (ProfileEvent) -> Unit,
    onDismiss: () -> Unit,
) {
    WindowBottomSheet(
        show = shouldShow,
        modifier = Modifier.semantics { testTagsAsResourceId = true },
        title = stringResource(R.string.profile_edit),
        startAction = {
            AppIconButton(
                modifier = Modifier.testTag("btn_profile_edit_reset"),
                onClick = { onEvent(ProfileEvent.ResetShortcuts) },
            ) {
                Icon(
                    imageVector = AppIcons.History,
                    contentDescription = stringResource(R.string.reset),
                    tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        },
        endAction = {
            AppIconButton(
                modifier = Modifier.testTag("btn_profile_edit_done"),
                onClick = onDismiss,
            ) {
                Icon(
                    imageVector = AppIcons.Check,
                    contentDescription = stringResource(R.string.menu_reorder_done),
                    tint = MiuixTheme.colorScheme.primary,
                )
            }
        },
        onDismissRequest = onDismiss,
    ) {
        ProfileEditContent(
            profile = profile,
            isRecycleBinEnabled = isRecycleBinEnabled,
            onEvent = onEvent,
        )
    }
}

@Composable
private fun ProfileEditContent(
    profile: ProfilePreferences,
    isRecycleBinEnabled: Boolean,
    onEvent: (ProfileEvent) -> Unit,
) {
    val visibleQuick = remember(profile.quickEntries, isRecycleBinEnabled) {
        profile.visibleQuickEntries(isRecycleBinEnabled)
    }
    val hiddenQuick = remember(visibleQuick, isRecycleBinEnabled) {
        ProfilePreferences.ALL_QUICK_ENTRIES
            .filter { it != AppEntry.RECYCLE_BIN || isRecycleBinEnabled }
            .filterNot(visibleQuick::contains)
    }
    val visibleTools = remember(profile.toolEntries, isRecycleBinEnabled) {
        profile.visibleToolEntries(isRecycleBinEnabled)
    }
    val hiddenTools = remember(visibleTools, isRecycleBinEnabled) {
        ProfilePreferences.ALL_TOOL_ENTRIES
            .filter { it != AppEntry.RECYCLE_BIN || isRecycleBinEnabled }
            .filterNot(visibleTools::contains)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 18.dp)
            .testTag("sheet_profile_edit"),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        EntryEditorSection(
            title = stringResource(R.string.profile_shortcuts),
            tagPrefix = "quick",
            visibleEntries = visibleQuick,
            hiddenEntries = hiddenQuick,
            onMove = { entry, offset -> onEvent(ProfileEvent.MoveQuickEntry(entry, offset)) },
            onToggle = { entry -> onEvent(ProfileEvent.ToggleQuickEntry(entry)) },
        )

        Spacer(
            modifier = Modifier
                .fillMaxWidth()
                .height(0.5.dp)
                .background(MiuixTheme.colorScheme.onSurface.copy(alpha = 0.08f)),
        )

        EntryEditorSection(
            title = stringResource(R.string.profile_tools),
            tagPrefix = "tool",
            visibleEntries = visibleTools,
            hiddenEntries = hiddenTools,
            onMove = { entry, offset -> onEvent(ProfileEvent.MoveToolEntry(entry, offset)) },
            onToggle = { entry -> onEvent(ProfileEvent.ToggleToolEntry(entry)) },
        )

        Text(
            text = stringResource(R.string.profile_shortcuts_hint),
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
            fontSize = 12.sp,
            lineHeight = 17.sp,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
    }
}

@Composable
private fun EntryEditorSection(
    title: String,
    tagPrefix: String,
    visibleEntries: List<AppEntry>,
    hiddenEntries: List<AppEntry>,
    onMove: (AppEntry, Int) -> Unit,
    onToggle: (AppEntry) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = title,
            modifier = Modifier.padding(horizontal = 4.dp),
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = MiuixTheme.colorScheme.onSurface,
        )
        if (visibleEntries.isNotEmpty()) {
            SubSectionCaption(stringResource(R.string.profile_visible_entries))
            visibleEntries.forEachIndexed { index, entry ->
                EntryEditorRow(
                    entry = entry,
                    tagPrefix = tagPrefix,
                    isVisible = true,
                    canMoveUp = index > 0,
                    canMoveDown = index < visibleEntries.lastIndex,
                    onMoveUp = { onMove(entry, -1) },
                    onMoveDown = { onMove(entry, 1) },
                    onToggle = { onToggle(entry) },
                )
            }
        }
        if (hiddenEntries.isNotEmpty()) {
            SubSectionCaption(stringResource(R.string.profile_hidden_entries))
            hiddenEntries.forEach { entry ->
                EntryEditorRow(
                    entry = entry,
                    tagPrefix = tagPrefix,
                    isVisible = false,
                    canMoveUp = false,
                    canMoveDown = false,
                    onMoveUp = {},
                    onMoveDown = {},
                    onToggle = { onToggle(entry) },
                )
            }
        }
    }
}

@Composable
private fun SubSectionCaption(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
        fontSize = 12.sp,
        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
    )
}

@Composable
private fun EntryEditorRow(
    entry: AppEntry,
    tagPrefix: String,
    isVisible: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onToggle: () -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    val key = entry.name.lowercase()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.onSurface.copy(alpha = if (isVisible) 0.05f else 0.025f))
            .clickable(onClick = onToggle)
            .heightIn(min = 50.dp)
            .padding(start = 14.dp, end = 6.dp)
            .testTag("row_profile_${tagPrefix}_$key"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = entry.icon(),
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = if (isVisible) colors.onSurface else colors.onSurfaceVariantSummary,
        )
        Text(
            text = stringResource(entry.labelRes),
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp),
            fontSize = 14.sp,
            color = if (isVisible) colors.onSurface else colors.onSurfaceVariantSummary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (canMoveUp) {
            AppIconButton(
                onClick = onMoveUp,
                modifier = Modifier.testTag("btn_profile_move_up_${tagPrefix}_$key"),
            ) {
                Icon(
                    imageVector = AppIcons.ArrowUpward,
                    contentDescription = stringResource(R.string.home_move_earlier),
                    modifier = Modifier.size(18.dp),
                    tint = colors.onSurface,
                )
            }
        }
        if (canMoveDown) {
            AppIconButton(
                onClick = onMoveDown,
                modifier = Modifier.testTag("btn_profile_move_down_${tagPrefix}_$key"),
            ) {
                Icon(
                    imageVector = AppIcons.ArrowDownward,
                    contentDescription = stringResource(R.string.home_move_later),
                    modifier = Modifier.size(18.dp),
                    tint = colors.onSurface,
                )
            }
        }
        AppIconButton(
            onClick = onToggle,
            modifier = Modifier.testTag("btn_profile_toggle_${tagPrefix}_$key"),
        ) {
            Icon(
                imageVector = if (isVisible) AppIcons.Remove else AppIcons.AddPlain,
                contentDescription = stringResource(if (isVisible) R.string.remove else R.string.add),
                modifier = Modifier.size(18.dp),
                tint = if (isVisible) colors.onSurfaceVariantSummary else colors.primary,
            )
        }
    }
}
