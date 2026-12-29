package one.only.player.feature.videopicker.screens.profile

import android.content.Context
import android.net.Uri
import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import one.only.player.core.model.AppEntry
import one.only.player.core.model.ProfilePreferences
import one.only.player.core.ui.R
import one.only.player.core.ui.components.AppIconButton
import one.only.player.core.ui.designsystem.AppIcons
import one.only.player.core.ui.designsystem.icon
import one.only.player.core.ui.designsystem.labelRes
import one.only.player.core.ui.extensions.LocalRootBottomBarPadding
import one.only.player.feature.videopicker.composables.QuickSettingsDialog
import one.only.player.feature.videopicker.screens.mediapicker.NetworkUrlDialog
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun ProfileRoute(
    onNavigate: (AppEntry) -> Unit,
    onPlayUri: (Uri) -> Unit,
    viewModel: ProfileViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var activeDialog by rememberSaveable { mutableStateOf<AppEntry?>(null) }
    var isEditing by rememberSaveable { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current

    BackHandler(enabled = isEditing) {
        isEditing = false
    }

    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let(onPlayUri)
    }

    ProfileScreen(
        uiState = uiState,
        isEditing = isEditing,
        onToggleEditing = { editing ->
            if (editing && !isEditing) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            }
            isEditing = editing
        },
        onEvent = viewModel::onEvent,
        onOpen = { entry ->
            when (entry) {
                AppEntry.OPEN_FILE -> videoPicker.launch("video/*")
                AppEntry.STREAM, AppEntry.VIEW_SETTINGS -> activeDialog = entry
                else -> onNavigate(entry)
            }
        },
    )

    if (activeDialog == AppEntry.STREAM) {
        NetworkUrlDialog(
            onDismiss = { activeDialog = null },
            onDone = { url ->
                activeDialog = null
                onPlayUri(url.toUri())
            },
        )
    }
    if (activeDialog == AppEntry.VIEW_SETTINGS) {
        QuickSettingsDialog(
            applicationPreferences = uiState.preferences,
            isRoot = true,
            onDismiss = { activeDialog = null },
            updatePreferences = { viewModel.onEvent(ProfileEvent.UpdateViewSettings(it)) },
        )
    }
}

@Composable
private fun ProfileScreen(
    uiState: ProfileUiState,
    isEditing: Boolean,
    onToggleEditing: (Boolean) -> Unit,
    onEvent: (ProfileEvent) -> Unit,
    onOpen: (AppEntry) -> Unit,
) {
    val context = LocalContext.current
    val versionName = remember(context) { context.appVersionName() }
    val profile = uiState.preferences.profilePreferences
    val isRecycleEnabled = uiState.preferences.isRecycleBinEnabled
    val quickEntries = remember(profile.quickEntries, isRecycleEnabled) {
        profile.visibleQuickEntries(isRecycleEnabled)
    }
    val hiddenQuick = remember(quickEntries, isRecycleEnabled) {
        ProfilePreferences.ALL_QUICK_ENTRIES
            .filter { it != AppEntry.RECYCLE_BIN || isRecycleEnabled }
            .filterNot(quickEntries::contains)
    }
    val toolEntries = remember(profile.toolEntries, isRecycleEnabled) {
        profile.visibleToolEntries(isRecycleEnabled)
    }
    val hiddenTools = remember(toolEntries, isRecycleEnabled) {
        ProfilePreferences.ALL_TOOL_ENTRIES
            .filter { it != AppEntry.RECYCLE_BIN || isRecycleEnabled }
            .filterNot(toolEntries::contains)
    }
    val quickReorderState = rememberDragReorderState(quickEntries) { updated ->
        onEvent(ProfileEvent.SetQuickEntries(updated))
    }
    val toolReorderState = rememberDragReorderState(toolEntries) { updated ->
        onEvent(ProfileEvent.SetToolEntries(updated))
    }
    val coroutineScope = rememberCoroutineScope()
    val removingQuick = remember { mutableStateListOf<AppEntry>() }
    val removingTools = remember { mutableStateListOf<AppEntry>() }
    var animateNewEntries by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        animateNewEntries = true
    }
    LaunchedEffect(quickEntries) {
        removingQuick.removeAll { it !in quickEntries }
    }
    LaunchedEffect(toolEntries) {
        removingTools.removeAll { it !in toolEntries }
    }

    val removeQuickWithAnimation: (AppEntry) -> Unit = { entry ->
        if (entry !in removingQuick) {
            removingQuick.add(entry)
            coroutineScope.launch {
                delay(REMOVE_ANIMATION_MS.toLong())
                if (removingQuick.remove(entry)) {
                    onEvent(ProfileEvent.ToggleQuickEntry(entry))
                }
            }
        }
    }
    val removeToolWithAnimation: (AppEntry) -> Unit = { entry ->
        if (entry !in removingTools) {
            removingTools.add(entry)
            coroutineScope.launch {
                delay(REMOVE_ANIMATION_MS.toLong())
                if (removingTools.remove(entry)) {
                    onEvent(ProfileEvent.ToggleToolEntry(entry))
                }
            }
        }
    }

    val isAnyDragging = quickReorderState.isDragging || toolReorderState.isDragging
    val bottomPadding = LocalRootBottomBarPadding.current.calculateBottomPadding()
    val topInsets = WindowInsets.statusBars.union(WindowInsets.displayCutout)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MiuixTheme.colorScheme.surface)
            .windowInsetsPadding(topInsets)
            .verticalScroll(rememberScrollState(), enabled = !isAnyDragging)
            .padding(bottom = bottomPadding + 24.dp)
            .testTag("screen_profile"),
    ) {
        // 工具栏独占顶行，不引入页面标题；编辑态原位切换为重置与完成。
        ProfileToolbarRow(
            isEditing = isEditing,
            onEnterEdit = { onToggleEditing(true) },
            onReset = {
                removingQuick.clear()
                removingTools.clear()
                onEvent(ProfileEvent.ResetShortcuts)
            },
            onFinishEdit = { onToggleEditing(false) },
            onOpenSettings = { onOpen(AppEntry.SETTINGS) },
        )

        Spacer(Modifier.height(20.dp))

        ProfileBrandHeader(versionName = versionName)

        Spacer(Modifier.height(24.dp))

        ProfileStorageSection(
            storage = uiState.storage,
            isRecycleBinEnabled = isRecycleEnabled,
        )

        AnimatedVisibility(
            visible = isEditing,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            Text(
                text = stringResource(R.string.profile_edit_drag_hint),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(top = 18.dp)
                    .testTag("text_profile_edit_hint"),
                fontSize = 12.sp,
                color = MiuixTheme.colorScheme.primary,
            )
        }

        Spacer(Modifier.height(if (isEditing) 18.dp else 30.dp))

        if (!isEditing && quickEntries.isEmpty() && toolEntries.isEmpty()) {
            Text(
                text = stringResource(R.string.profile_shortcuts_empty),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 24.dp)
                    .testTag("text_profile_empty"),
                fontSize = 13.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                textAlign = TextAlign.Center,
            )
        }

        if (quickEntries.isNotEmpty()) {
            ProfileQuickEntryGrid(
                reorderState = quickReorderState,
                isEditing = isEditing,
                animateNewEntries = animateNewEntries,
                removingEntries = removingQuick,
                onOpen = onOpen,
                onEnterEdit = { onToggleEditing(true) },
                onRemove = removeQuickWithAnimation,
            )
        }

        AnimatedVisibility(
            visible = isEditing && hiddenQuick.isNotEmpty(),
            enter = expandVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
            exit = shrinkVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeOut(),
        ) {
            HiddenEntryAddRow(
                entries = hiddenQuick,
                tagPrefix = "quick",
                modifier = Modifier.padding(horizontal = 24.dp).padding(bottom = 20.dp),
                onAdd = { onEvent(ProfileEvent.ToggleQuickEntry(it)) },
            )
        }

        if ((quickEntries.isNotEmpty() || (isEditing && hiddenQuick.isNotEmpty())) &&
            (toolEntries.isNotEmpty() || (isEditing && hiddenTools.isNotEmpty()))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .height(0.5.dp)
                    .background(MiuixTheme.colorScheme.onSurface.copy(alpha = 0.08f)),
            )
        }

        if (toolEntries.isNotEmpty() || (isEditing && hiddenTools.isNotEmpty())) {
            ProfileToolFlowRow(
                reorderState = toolReorderState,
                hiddenEntries = if (isEditing) hiddenTools else emptyList(),
                isEditing = isEditing,
                animateNewEntries = animateNewEntries,
                removingEntries = removingTools,
                onOpen = onOpen,
                onEnterEdit = { onToggleEditing(true) },
                onRemove = removeToolWithAnimation,
                onAdd = { onEvent(ProfileEvent.ToggleToolEntry(it)) },
            )
        }

        AnimatedVisibility(
            visible = isEditing,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            Text(
                text = stringResource(R.string.profile_nav_customize_hint),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(top = 24.dp),
                fontSize = 12.sp,
                lineHeight = 17.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    }
}

@Composable
private fun ProfileToolbarRow(
    isEditing: Boolean,
    onEnterEdit: () -> Unit,
    onReset: () -> Unit,
    onFinishEdit: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (isEditing) {
            AppIconButton(
                onClick = onReset,
                modifier = Modifier.testTag("btn_profile_edit_reset"),
            ) {
                Icon(
                    imageVector = AppIcons.History,
                    contentDescription = stringResource(R.string.reset),
                    tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            AppIconButton(
                onClick = onFinishEdit,
                modifier = Modifier.testTag("btn_profile_edit_done"),
            ) {
                Icon(
                    imageVector = AppIcons.Check,
                    contentDescription = stringResource(R.string.menu_reorder_done),
                    tint = MiuixTheme.colorScheme.primary,
                )
            }
        } else {
            AppIconButton(
                onClick = onEnterEdit,
                modifier = Modifier.testTag("btn_profile_edit"),
            ) {
                Icon(
                    imageVector = AppIcons.Edit,
                    contentDescription = stringResource(R.string.profile_edit),
                    tint = MiuixTheme.colorScheme.onBackground,
                )
            }
            AppIconButton(
                onClick = onOpenSettings,
                modifier = Modifier.testTag("btn_profile_settings"),
            ) {
                Icon(
                    imageVector = AppIcons.SettingsLine,
                    contentDescription = stringResource(R.string.settings),
                    tint = MiuixTheme.colorScheme.onBackground,
                )
            }
        }
    }
}

@Composable
private fun ProfileBrandHeader(versionName: String) {
    val colors = MiuixTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // 复用完整启动图标前后景并按 1.5 倍自适应安全区裁切，保持清晰度和品牌一致性。
        Box(
            modifier = Modifier
                .size(APP_ICON_CONTAINER_SIZE)
                .clip(RoundedCornerShape(13.dp))
                .testTag("img_profile_app_icon"),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(R.drawable.ic_launcher_background),
                contentDescription = null,
                modifier = Modifier.requiredSize(LAUNCHER_ICON_CANVAS_SIZE),
            )
            Image(
                painter = painterResource(R.drawable.ic_launcher_foreground),
                contentDescription = stringResource(R.string.app_name),
                modifier = Modifier.requiredSize(LAUNCHER_ICON_CANVAS_SIZE),
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = stringResource(R.string.app_name),
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(R.string.profile_subtitle, versionName),
                fontSize = 12.sp,
                color = colors.onSurfaceVariantSummary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProfileStorageSection(
    storage: ProfileStorageSummary,
    isRecycleBinEnabled: Boolean,
) {
    val context = LocalContext.current
    val colors = MiuixTheme.colorScheme
    val isDark = colors.surface.luminance() < 0.5f
    val videoColor = colors.primary
    val thumbnailColor = if (isDark) Color(0xFF4ADE80) else Color(0xFF16A34A)
    val recycleColor = colors.error
    val totalSizeText = remember(context, storage.totalBytes) {
        Formatter.formatShortFileSize(context, storage.totalBytes.coerceAtLeast(0L))
    }

    val segments = remember(storage, isRecycleBinEnabled, videoColor, thumbnailColor, recycleColor) {
        buildStorageSegments(
            storage = storage,
            isRecycleBinEnabled = isRecycleBinEnabled,
            videoColor = videoColor,
            thumbnailColor = thumbnailColor,
            recycleColor = recycleColor,
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .testTag("section_profile_storage"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.profile_indexed_space),
                fontSize = 12.sp,
                color = colors.onSurfaceVariantSummary,
            )
            Text(
                text = totalSizeText,
                style = MiuixTheme.textStyles.footnote1.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Medium,
                color = colors.onSurface,
                modifier = Modifier.testTag("text_profile_storage_total"),
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(CircleShape)
                .background(colors.onSurface.copy(alpha = 0.08f)),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            segments.forEach { (weight, color) ->
                Box(
                    modifier = Modifier
                        .weight(weight)
                        .fillMaxHeight()
                        .background(color),
                )
            }
        }

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            StorageLegendItem(
                color = videoColor,
                label = stringResource(R.string.profile_storage_videos, storage.videoCount),
            )
            StorageLegendItem(
                color = thumbnailColor,
                label = stringResource(R.string.profile_storage_thumbnails),
            )
            if (isRecycleBinEnabled) {
                StorageLegendItem(
                    color = recycleColor,
                    label = stringResource(R.string.profile_storage_recycle_bin, storage.recycledCount),
                )
            }
        }
    }
}

private fun buildStorageSegments(
    storage: ProfileStorageSummary,
    isRecycleBinEnabled: Boolean,
    videoColor: Color,
    thumbnailColor: Color,
    recycleColor: Color,
): List<Pair<Float, Color>> {
    val total = storage.totalBytes
    if (total <= 0L) return emptyList()
    val raw = buildList {
        if (storage.videoBytes > 0L) add(storage.videoBytes to videoColor)
        if (storage.thumbnailBytes > 0L) add(storage.thumbnailBytes to thumbnailColor)
        if (isRecycleBinEnabled && storage.recycledBytes > 0L) add(storage.recycledBytes to recycleColor)
    }
    // 给非零小段保留最小可见宽度，避免缩略图或回收站占比过小时完全不可见。
    return raw.map { (bytes, color) ->
        (bytes.toFloat() / total.toFloat()).coerceAtLeast(MIN_STORAGE_SEGMENT_WEIGHT) to color
    }
}

@Composable
private fun StorageLegendItem(
    color: Color,
    label: String,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .background(color, CircleShape),
        )
        Text(
            text = label,
            fontSize = 11.sp,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ProfileQuickEntryGrid(
    reorderState: DragReorderState<AppEntry>,
    isEditing: Boolean,
    animateNewEntries: Boolean,
    removingEntries: List<AppEntry>,
    onOpen: (AppEntry) -> Unit,
    onEnterEdit: () -> Unit,
    onRemove: (AppEntry) -> Unit,
) {
    val entries = reorderState.workingItems
    val columns = if (entries.size <= QUICK_ENTRY_COLUMNS) entries.size.coerceAtLeast(1) else QUICK_ENTRY_COLUMNS

    // 全部图标直接挂在单一 Layout 下并用 key 固定身份，跨行拖动时手势不会中断。
    Layout(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(spring(stiffness = Spring.StiffnessMediumLow))
            .padding(horizontal = 16.dp)
            .padding(bottom = if (isEditing) 14.dp else 24.dp)
            .testTag("grid_profile_shortcuts"),
        content = {
            entries.forEach { entry ->
                key(entry) {
                    ProfileCircleShortcut(
                        entry = entry,
                        isEditing = isEditing,
                        isDragging = reorderState.draggedKey == entry,
                        animateAppear = animateNewEntries,
                        isRemoving = entry in removingEntries,
                        modifier = Modifier.dragReorderItem(
                            state = reorderState,
                            key = entry,
                            enabled = isEditing && entry !in removingEntries,
                        ),
                        onClick = { onOpen(entry) },
                        onLongClick = onEnterEdit,
                        onRemove = { onRemove(entry) },
                    )
                }
            }
        },
    ) { measurables, constraints ->
        if (measurables.isEmpty()) return@Layout layout(constraints.maxWidth, 0) {}
        val colGapPx = 8.dp.roundToPx()
        val rowGapPx = 16.dp.roundToPx()
        val totalGap = colGapPx * (columns - 1)
        val slotWidth = ((constraints.maxWidth - totalGap) / columns).coerceAtLeast(0)
        val childConstraints = Constraints(
            minWidth = slotWidth,
            maxWidth = slotWidth,
            minHeight = 0,
            maxHeight = Constraints.Infinity,
        )
        val placeables = measurables.map { it.measure(childConstraints) }
        val rowHeights = placeables.chunked(columns).map { row -> row.maxOf { it.height } }
        val totalHeight = rowHeights.sum() + rowGapPx * (rowHeights.size - 1).coerceAtLeast(0)

        layout(constraints.maxWidth, totalHeight) {
            var y = 0
            placeables.chunked(columns).forEachIndexed { rowIndex, row ->
                row.forEachIndexed { colIndex, placeable ->
                    val x = colIndex * (slotWidth + colGapPx)
                    placeable.placeRelative(x, y)
                }
                y += rowHeights[rowIndex] + rowGapPx
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ProfileCircleShortcut(
    entry: AppEntry,
    isEditing: Boolean,
    isDragging: Boolean,
    animateAppear: Boolean,
    isRemoving: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onRemove: () -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    val key = entry.name.lowercase()
    Column(
        modifier = modifier
            .entryPresenceMotion(animateAppear = animateAppear, isRemoving = isRemoving)
            .clip(RoundedCornerShape(16.dp))
            .then(
                if (isEditing) {
                    Modifier
                } else {
                    Modifier.combinedClickable(
                        role = Role.Button,
                        onClick = onClick,
                        onLongClick = onLongClick,
                    )
                },
            )
            .padding(vertical = 6.dp, horizontal = 2.dp)
            .testTag("profile_shortcut_$key"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            val circleFill = if (isDragging) {
                colors.onSurface.copy(alpha = 0.08f).compositeOver(colors.surface)
            } else {
                colors.onSurface.copy(alpha = 0.06f)
            }
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .background(circleFill, CircleShape)
                    .then(
                        if (isEditing) {
                            Modifier.border(
                                width = if (isDragging) 1.5.dp else 1.dp,
                                color = if (isDragging) colors.primary else colors.onSurface.copy(alpha = 0.14f),
                                shape = CircleShape,
                            )
                        } else {
                            Modifier
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = entry.icon(),
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                    tint = colors.onSurface.copy(alpha = 0.86f),
                )
            }
            androidx.compose.animation.AnimatedVisibility(
                visible = isEditing,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 4.dp, y = (-4).dp),
                enter = scaleIn(
                    initialScale = 0.4f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium,
                    ),
                ) + fadeIn(tween(150)),
                exit = scaleOut(targetScale = 0.4f, animationSpec = tween(140)) + fadeOut(tween(120)),
            ) {
                val removeDescription = stringResource(R.string.remove)
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(colors.surface)
                        .border(1.dp, colors.onSurface.copy(alpha = 0.2f), CircleShape)
                        .semantics { contentDescription = removeDescription }
                        .clickable(role = Role.Button, onClick = onRemove)
                        .testTag("btn_profile_remove_quick_$key"),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 8.dp, height = 1.6.dp)
                            .background(colors.onSurfaceVariantSummary, CircleShape),
                    )
                }
            }
        }
        Text(
            text = stringResource(entry.labelRes),
            fontSize = 12.sp,
            color = colors.onSurface.copy(alpha = 0.82f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
private fun ProfileToolFlowRow(
    reorderState: DragReorderState<AppEntry>,
    hiddenEntries: List<AppEntry>,
    isEditing: Boolean,
    animateNewEntries: Boolean,
    removingEntries: List<AppEntry>,
    onOpen: (AppEntry) -> Unit,
    onEnterEdit: () -> Unit,
    onRemove: (AppEntry) -> Unit,
    onAdd: (AppEntry) -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    val entries = reorderState.workingItems
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(spring(stiffness = Spring.StiffnessMediumLow))
            .padding(horizontal = 24.dp)
            .padding(top = 22.dp)
            .testTag("section_profile_tools"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.profile_tools),
            fontSize = 12.sp,
            color = colors.onSurfaceVariantSummary,
        )
        if (entries.isNotEmpty()) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                entries.forEach { entry ->
                    key(entry) {
                        val itemKey = entry.name.lowercase()
                        val isDragging = reorderState.draggedKey == entry
                        val isRemoving = entry in removingEntries
                        val pillFill = if (isDragging) {
                            colors.onSurface.copy(alpha = 0.08f).compositeOver(colors.surface)
                        } else {
                            colors.onSurface.copy(alpha = 0.06f)
                        }
                        Row(
                            modifier = Modifier
                                .dragReorderItem(
                                    state = reorderState,
                                    key = entry,
                                    enabled = isEditing && !isRemoving,
                                )
                                .entryPresenceMotion(
                                    animateAppear = animateNewEntries,
                                    isRemoving = isRemoving,
                                )
                                .heightIn(min = 38.dp)
                                .clip(CircleShape)
                                .background(pillFill)
                                .then(
                                    if (isEditing) {
                                        Modifier.border(
                                            width = if (isDragging) 1.5.dp else 1.dp,
                                            color = if (isDragging) colors.primary else colors.onSurface.copy(alpha = 0.14f),
                                            shape = CircleShape,
                                        )
                                    } else {
                                        Modifier.combinedClickable(
                                            role = Role.Button,
                                            onClick = { onOpen(entry) },
                                            onLongClick = onEnterEdit,
                                        )
                                    },
                                )
                                .padding(
                                    start = 14.dp,
                                    end = if (isEditing) 8.dp else 14.dp,
                                    top = 8.dp,
                                    bottom = 8.dp,
                                )
                                .testTag("profile_tool_$itemKey"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            Icon(
                                imageVector = entry.icon(),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = colors.onSurface.copy(alpha = 0.80f),
                            )
                            Text(
                                text = stringResource(entry.labelRes),
                                fontSize = 13.sp,
                                color = colors.onSurface,
                                maxLines = 1,
                            )
                            AnimatedVisibility(
                                visible = isEditing,
                                enter = expandHorizontally(tween(160)) + fadeIn(tween(140)),
                                exit = shrinkHorizontally(tween(140)) + fadeOut(tween(120)),
                            ) {
                                val removeDescription = stringResource(R.string.remove)
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .semantics { contentDescription = removeDescription }
                                        .clickable(role = Role.Button, onClick = { onRemove(entry) })
                                        .testTag("btn_profile_remove_tool_$itemKey"),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(width = 8.dp, height = 1.6.dp)
                                            .background(colors.onSurfaceVariantSummary, CircleShape),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        AnimatedVisibility(
            visible = hiddenEntries.isNotEmpty(),
            enter = expandVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
            exit = shrinkVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeOut(),
        ) {
            HiddenEntryAddRow(
                entries = hiddenEntries,
                tagPrefix = "tool",
                onAdd = onAdd,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HiddenEntryAddRow(
    entries: List<AppEntry>,
    tagPrefix: String,
    modifier: Modifier = Modifier,
    onAdd: (AppEntry) -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    FlowRow(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(spring(stiffness = Spring.StiffnessMediumLow)),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        entries.forEach { entry ->
            key(entry) {
                val key = entry.name.lowercase()
                Row(
                    modifier = Modifier
                        .entryPresenceMotion(animateAppear = true, isRemoving = false)
                        .heightIn(min = 34.dp)
                        .clip(CircleShape)
                        .border(
                            width = 1.dp,
                            color = colors.onSurface.copy(alpha = 0.14f),
                            shape = CircleShape,
                        )
                        .clickable(role = Role.Button, onClick = { onAdd(entry) })
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .testTag("btn_profile_add_${tagPrefix}_$key"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = AppIcons.AddPlain,
                        contentDescription = stringResource(R.string.add),
                        modifier = Modifier.size(14.dp),
                        tint = colors.primary,
                    )
                    Text(
                        text = stringResource(entry.labelRes),
                        fontSize = 12.sp,
                        color = colors.onSurfaceVariantSummary,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun Modifier.entryPresenceMotion(
    animateAppear: Boolean,
    isRemoving: Boolean,
): Modifier {
    val appear = remember { Animatable(if (animateAppear) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (appear.value < 1f) {
            appear.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.72f,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            )
        }
    }
    val exitProgress by animateFloatAsState(
        targetValue = if (isRemoving) 0f else 1f,
        animationSpec = tween(durationMillis = REMOVE_ANIMATION_MS, easing = FastOutSlowInEasing),
        label = "entry_exit",
    )
    return graphicsLayer {
        val appearScale = 0.72f + 0.28f * appear.value
        val exitScale = 0.65f + 0.35f * exitProgress
        val combinedScale = appearScale * exitScale
        scaleX = combinedScale
        scaleY = combinedScale
        alpha = appear.value * exitProgress
    }
}

private fun Context.appVersionName(): String = runCatching {
    packageManager.getPackageInfo(packageName, 0).versionName.orEmpty()
}.getOrDefault("")

private const val QUICK_ENTRY_COLUMNS = 4
private const val MIN_STORAGE_SEGMENT_WEIGHT = 0.03f
private const val REMOVE_ANIMATION_MS = 170
private val APP_ICON_CONTAINER_SIZE = 48.dp
private val LAUNCHER_ICON_CANVAS_SIZE = APP_ICON_CONTAINER_SIZE * 1.5f
