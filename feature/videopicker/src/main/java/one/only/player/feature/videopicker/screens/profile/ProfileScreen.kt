package one.only.player.feature.videopicker.screens.profile

import android.content.Context
import android.net.Uri
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import one.only.player.core.model.AppEntry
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
    var shouldShowEditor by rememberSaveable { mutableStateOf(false) }

    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let(onPlayUri)
    }

    ProfileScreen(
        uiState = uiState,
        shouldShowEditor = shouldShowEditor,
        onOpenEditor = { shouldShowEditor = true },
        onDismissEditor = { shouldShowEditor = false },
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
    shouldShowEditor: Boolean,
    onOpenEditor: () -> Unit,
    onDismissEditor: () -> Unit,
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
    val toolEntries = remember(profile.toolEntries, isRecycleEnabled) {
        profile.visibleToolEntries(isRecycleEnabled)
    }
    val bottomPadding = LocalRootBottomBarPadding.current.calculateBottomPadding()
    val topInsets = WindowInsets.statusBars.union(WindowInsets.displayCutout)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MiuixTheme.colorScheme.surface)
            .windowInsetsPadding(topInsets)
            .verticalScroll(rememberScrollState())
            .padding(bottom = bottomPadding + 24.dp)
            .testTag("screen_profile"),
    ) {
        // 工具栏独占顶行，不引入页面标题。
        ProfileToolbarRow(
            onOpenEditor = onOpenEditor,
            onOpenSettings = { onOpen(AppEntry.SETTINGS) },
        )

        Spacer(Modifier.height(20.dp))

        ProfileBrandHeader(versionName = versionName)

        Spacer(Modifier.height(24.dp))

        ProfileStorageSection(
            storage = uiState.storage,
            isRecycleBinEnabled = isRecycleEnabled,
        )

        Spacer(Modifier.height(30.dp))

        if (quickEntries.isEmpty() && toolEntries.isEmpty()) {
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
                entries = quickEntries,
                onOpen = onOpen,
            )
        }

        if (quickEntries.isNotEmpty() && toolEntries.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .height(0.5.dp)
                    .background(MiuixTheme.colorScheme.onSurface.copy(alpha = 0.08f)),
            )
        }

        if (toolEntries.isNotEmpty()) {
            ProfileToolFlowRow(
                entries = toolEntries,
                onOpen = onOpen,
            )
        }
    }

    ProfileEditSheet(
        shouldShow = shouldShowEditor,
        profile = profile,
        isRecycleBinEnabled = isRecycleEnabled,
        onEvent = onEvent,
        onDismiss = onDismissEditor,
    )
}

@Composable
private fun ProfileToolbarRow(
    onOpenEditor: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIconButton(
            onClick = onOpenEditor,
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
        // 与关于页采用同款前景图及 2 倍画布比例，保持图标视觉一致。
        Box(
            modifier = Modifier
                .size(APP_ICON_CONTAINER_SIZE)
                .clip(RoundedCornerShape(14.dp))
                .background(colors.primary.copy(alpha = 0.12f))
                .testTag("img_profile_app_icon"),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(R.drawable.ic_launcher_foreground),
                contentDescription = stringResource(R.string.app_name),
                colorFilter = ColorFilter.tint(colors.primary),
                modifier = Modifier.requiredSize(APP_ICON_CONTAINER_SIZE * 2f),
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
    entries: List<AppEntry>,
    onOpen: (AppEntry) -> Unit,
) {
    val rows = remember(entries) { entries.chunked(QUICK_ENTRY_COLUMNS) }
    val isMultiRow = rows.size > 1
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 24.dp)
            .testTag("grid_profile_shortcuts"),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        rows.forEach { rowEntries ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                rowEntries.forEach { entry ->
                    ProfileCircleShortcut(
                        entry = entry,
                        modifier = Modifier.weight(1f),
                        onClick = { onOpen(entry) },
                    )
                }
                if (isMultiRow && rowEntries.size < QUICK_ENTRY_COLUMNS) {
                    Spacer(Modifier.weight((QUICK_ENTRY_COLUMNS - rowEntries.size).toFloat()))
                }
            }
        }
    }
}

@Composable
private fun ProfileCircleShortcut(
    entry: AppEntry,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 2.dp)
            .testTag("profile_shortcut_${entry.name.lowercase()}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .background(colors.onSurface.copy(alpha = 0.06f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = entry.icon(),
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = colors.onSurface.copy(alpha = 0.86f),
            )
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProfileToolFlowRow(
    entries: List<AppEntry>,
    onOpen: (AppEntry) -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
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
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            entries.forEach { entry ->
                Row(
                    modifier = Modifier
                        .heightIn(min = 38.dp)
                        .clip(CircleShape)
                        .background(colors.onSurface.copy(alpha = 0.06f))
                        .clickable(role = Role.Button, onClick = { onOpen(entry) })
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                        .testTag("profile_tool_${entry.name.lowercase()}"),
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
                }
            }
        }
    }
}

private fun Context.appVersionName(): String = runCatching {
    packageManager.getPackageInfo(packageName, 0).versionName.orEmpty()
}.getOrDefault("")

private const val QUICK_ENTRY_COLUMNS = 4
private const val MIN_STORAGE_SEGMENT_WEIGHT = 0.03f
private val APP_ICON_CONTAINER_SIZE = 46.dp
