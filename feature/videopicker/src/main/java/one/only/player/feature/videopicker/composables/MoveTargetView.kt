package one.only.player.feature.videopicker.composables

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import one.only.player.core.common.Utils
import one.only.player.core.media.services.MediaMoveSpaceCheck
import one.only.player.core.media.services.MediaMoveTargetDirectory
import one.only.player.core.media.services.MediaMoveTargetDirectoryContent
import one.only.player.core.ui.R
import one.only.player.core.ui.components.AppVerticalScrollbar
import one.only.player.core.ui.components.CardItemGap
import one.only.player.core.ui.components.CardListItem
import one.only.player.core.ui.components.ListSectionTitle
import one.only.player.core.ui.components.MediaMessageState
import one.only.player.core.ui.designsystem.AppIcons
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val FLOATING_ISLAND_BOTTOM_GAP = 14.dp
private val FLOATING_ISLAND_CONTENT_CLEARANCE = 76.dp
private const val LOW_SPACE_WARNING_PERCENT = 10

@Composable
fun MoveTargetView(
    content: MediaMoveTargetDirectoryContent,
    spaceCheck: MediaMoveSpaceCheck?,
    canMoveHere: Boolean,
    isMoving: Boolean,
    contentPadding: PaddingValues,
    onDirectoryClick: (MediaMoveTargetDirectory) -> Unit,
    onMoveHere: () -> Unit,
) {
    val currentDirectory = content.currentDirectory
    val baseBottomPadding = contentPadding.calculateBottomPadding()
    val navBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val islandBottomPadding = navBottomPadding + FLOATING_ISLAND_BOTTOM_GAP
    val listBottomPadding = if (currentDirectory != null) {
        islandBottomPadding + FLOATING_ISLAND_CONTENT_CLEARANCE
    } else {
        baseBottomPadding
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (currentDirectory != null && content.directories.isEmpty()) {
            // 空目录保持既有星状轨道环视觉，并为底部悬浮胶囊预留空间。
            MediaMessageState(
                icon = AppIcons.Folder,
                title = stringResource(R.string.empty_directory),
                contentPadding = PaddingValues(bottom = listBottomPadding),
            )
        } else {
            MoveTargetDirectoryList(
                directories = content.directories,
                isStorageRoot = currentDirectory == null,
                bottomPadding = listBottomPadding,
                onDirectoryClick = onDirectoryClick,
            )
        }

        if (currentDirectory != null) {
            FloatingCapacityIsland(
                directory = currentDirectory,
                spaceCheck = spaceCheck,
                isEnabled = canMoveHere,
                isMoving = isMoving,
                bottomPadding = islandBottomPadding,
                onMoveHere = onMoveHere,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}

@Composable
private fun MoveTargetDirectoryList(
    directories: List<MediaMoveTargetDirectory>,
    isStorageRoot: Boolean,
    bottomPadding: Dp,
    onDirectoryClick: (MediaMoveTargetDirectory) -> Unit,
) {
    val listState = rememberLazyListState()
    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 12.dp,
                top = 8.dp,
                end = 12.dp,
                bottom = bottomPadding,
            ),
            verticalArrangement = Arrangement.spacedBy(if (isStorageRoot) 10.dp else CardItemGap),
        ) {
            item {
                ListSectionTitle(
                    text = stringResource(if (isStorageRoot) R.string.storage_locations else R.string.folders),
                    contentPadding = PaddingValues(
                        start = 4.dp,
                        top = 2.dp,
                        bottom = 2.dp,
                    ),
                )
            }
            items(
                items = directories,
                key = { directory -> directory.path },
            ) { directory ->
                if (isStorageRoot && directory.storage != null) {
                    StorageTargetItem(
                        directory = directory,
                        onClick = { onDirectoryClick(directory) },
                    )
                } else {
                    FolderTargetItem(
                        directory = directory,
                        onClick = { onDirectoryClick(directory) },
                    )
                }
            }
        }
        AppVerticalScrollbar(
            state = listState,
            contentPadding = PaddingValues(top = 8.dp, bottom = bottomPadding),
        )
    }
}

@Composable
private fun StorageTargetItem(
    directory: MediaMoveTargetDirectory,
    onClick: () -> Unit,
) {
    val storage = requireNotNull(directory.storage)
    val availableBytes = storage.availableBytes
    val totalBytes = storage.totalBytes
    val availablePercent = if (availableBytes != null && totalBytes != null && totalBytes > 0L) {
        ((availableBytes.toDouble() / totalBytes) * 100).toInt().coerceIn(0, 100)
    } else {
        null
    }
    val usedFraction = availablePercent?.let { percent -> (1f - percent / 100f).coerceIn(0f, 1f) } ?: 0f
    val isLowSpace = availablePercent != null && availablePercent <= LOW_SPACE_WARNING_PERCENT
    val accentColor = if (isLowSpace) MiuixTheme.colorScheme.error else MiuixTheme.colorScheme.primary
    val trackColor = MiuixTheme.colorScheme.outline.copy(alpha = 0.22f)

    CardListItem(
        modifier = Modifier.testTag("item_move_target_${directory.path}"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        onClick = onClick,
        leadingContent = {
            StorageCapacityRing(
                usedFraction = usedFraction,
                activeColor = accentColor,
                trackColor = trackColor,
            )
        },
        content = {
            Text(
                text = storage.name,
                style = MiuixTheme.textStyles.title4,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        supportingContent = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (availableBytes != null && availablePercent != null) {
                    val summary = if (totalBytes != null) {
                        "${stringResource(R.string.storage_available_percent, Utils.formatFileSize(availableBytes), availablePercent)} · ${stringResource(R.string.storage_total, Utils.formatFileSize(totalBytes))}"
                    } else {
                        stringResource(R.string.storage_available_percent, Utils.formatFileSize(availableBytes), availablePercent)
                    }
                    Text(
                        text = summary,
                        style = MiuixTheme.textStyles.body2,
                        color = if (isLowSpace) MiuixTheme.colorScheme.error else MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = directory.path,
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
        trailingContent = {
            TargetChevronIcon()
        },
    )
}

@Composable
private fun StorageCapacityRing(
    usedFraction: Float,
    activeColor: Color,
    trackColor: Color,
) {
    Box(
        modifier = Modifier.size(48.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 4.5.dp.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(size.width - strokePx, size.height - strokePx)
            val topLeft = Offset(inset, inset)
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx),
            )
            if (usedFraction > 0.005f) {
                drawArc(
                    color = activeColor,
                    startAngle = -90f,
                    sweepAngle = 360f * usedFraction,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )
            }
        }
        Icon(
            imageVector = AppIcons.DriveFileMove,
            contentDescription = null,
            tint = activeColor,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun FolderTargetItem(
    directory: MediaMoveTargetDirectory,
    onClick: () -> Unit,
) {
    val accent = MiuixTheme.colorScheme.primary
    CardListItem(
        modifier = Modifier.testTag("item_move_target_${directory.path}"),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        onClick = onClick,
        leadingContent = {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = AppIcons.Folder,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(22.dp),
                )
            }
        },
        content = {
            Text(
                text = directory.name,
                style = MiuixTheme.textStyles.title4,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        },
        trailingContent = {
            TargetChevronIcon()
        },
    )
}

@Composable
private fun TargetChevronIcon() {
    Icon(
        imageVector = AppIcons.ExpandMore,
        contentDescription = null,
        tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        modifier = Modifier
            .size(18.dp)
            .rotate(-90f),
    )
}

@Composable
private fun FloatingCapacityIsland(
    directory: MediaMoveTargetDirectory,
    spaceCheck: MediaMoveSpaceCheck?,
    isEnabled: Boolean,
    isMoving: Boolean,
    bottomPadding: Dp,
    onMoveHere: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isInsufficient = spaceCheck?.hasEnoughSpace == false
    val statusText = moveSpaceStatusText(directory = directory, spaceCheck = spaceCheck)
        ?: directory.path
    val borderColor = if (isInsufficient) {
        MiuixTheme.colorScheme.error.copy(alpha = 0.45f)
    } else {
        MiuixTheme.colorScheme.outline.copy(alpha = 0.18f)
    }
    val dotColor = when {
        isInsufficient -> MiuixTheme.colorScheme.error
        isEnabled -> MiuixTheme.colorScheme.primary
        else -> MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.55f)
    }
    val buttonContainerColor = when {
        isInsufficient -> MiuixTheme.colorScheme.error.copy(alpha = 0.16f)
        isEnabled && !isMoving -> MiuixTheme.colorScheme.primary
        else -> MiuixTheme.colorScheme.surfaceContainerHighest
    }
    val buttonContentColor = when {
        isInsufficient -> MiuixTheme.colorScheme.error
        isEnabled && !isMoving -> MiuixTheme.colorScheme.onPrimary
        else -> MiuixTheme.colorScheme.onSurfaceVariantSummary
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = bottomPadding)
            .shadow(elevation = 10.dp, shape = CircleShape, clip = false)
            .clip(CircleShape)
            // 先垫不透明 surface 底色，再叠 container 层级，滚动列表内容被完整遮住。
            .background(MiuixTheme.colorScheme.surface)
            .background(MiuixTheme.colorScheme.surfaceContainerHigh)
            .border(1.dp, borderColor, CircleShape)
            .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp)
            .testTag("move_space_status"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(dotColor),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            Text(
                text = directory.name,
                style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.SemiBold),
                color = MiuixTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = statusText,
                style = MiuixTheme.textStyles.footnote1,
                color = if (isInsufficient) MiuixTheme.colorScheme.error else MiuixTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Box(
            modifier = Modifier
                .height(40.dp)
                .clip(CircleShape)
                .background(buttonContainerColor)
                .clickable(
                    enabled = isEnabled && !isMoving,
                    onClick = onMoveHere,
                )
                .padding(horizontal = 16.dp)
                .testTag("btn_move_here"),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                when {
                    isMoving -> CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                    )
                    isInsufficient -> Icon(
                        imageVector = AppIcons.Priority,
                        contentDescription = null,
                        tint = buttonContentColor,
                        modifier = Modifier.size(16.dp),
                    )
                    else -> Icon(
                        imageVector = AppIcons.DriveFileMove,
                        contentDescription = null,
                        tint = buttonContentColor,
                        modifier = Modifier.size(16.dp),
                    )
                }
                Text(
                    text = stringResource(if (isMoving) R.string.moving else R.string.move_here),
                    style = MiuixTheme.textStyles.button,
                    color = buttonContentColor,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun moveSpaceStatusText(
    directory: MediaMoveTargetDirectory,
    spaceCheck: MediaMoveSpaceCheck?,
): String? {
    val storage = directory.storage ?: return null
    val availableBytes = spaceCheck?.availableBytes ?: storage.availableBytes
    val totalBytes = storage.totalBytes
    return when {
        spaceCheck?.hasEnoughSpace == false && availableBytes != null -> stringResource(
            R.string.move_insufficient_space,
            Utils.formatFileSize(spaceCheck.requiredBytes),
            Utils.formatFileSize(availableBytes),
        )
        spaceCheck != null && spaceCheck.requiredBytes > 0L && availableBytes != null -> stringResource(
            R.string.move_required_space,
            Utils.formatFileSize(spaceCheck.requiredBytes),
            Utils.formatFileSize(availableBytes),
        )
        availableBytes != null && totalBytes != null -> stringResource(
            R.string.storage_available_total,
            Utils.formatFileSize(availableBytes),
            Utils.formatFileSize(totalBytes),
        )
        availableBytes != null -> stringResource(
            R.string.storage_available,
            Utils.formatFileSize(availableBytes),
        )
        else -> null
    }
}
