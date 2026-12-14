package one.only.player.feature.videopicker.composables

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button as MaterialButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.itos.coui.button.Button as CouiButton
import com.itos.coui.button.CouiButtonStyle
import one.only.player.core.common.Utils
import one.only.player.core.media.services.MediaMoveSpaceCheck
import one.only.player.core.media.services.MediaMoveTargetDirectory
import one.only.player.core.media.services.MediaMoveTargetDirectoryContent
import one.only.player.core.model.DesignSystem
import one.only.player.core.ui.R
import one.only.player.core.ui.components.CardItemGap
import one.only.player.core.ui.components.CardListItem
import one.only.player.core.ui.components.ListSectionTitle
import one.only.player.core.ui.designsystem.AppIcons
import one.only.player.core.ui.designsystem.LocalDesignSystem
import one.only.player.core.ui.designsystem.components.AppIcon
import one.only.player.core.ui.designsystem.components.AppLinearProgressIndicator
import one.only.player.core.ui.designsystem.components.AppSurface
import one.only.player.core.ui.designsystem.components.AppText
import one.only.player.core.ui.designsystem.components.AppTextRole
import one.only.player.core.ui.designsystem.components.appListSpacing
import one.only.player.core.ui.designsystem.components.appPageHorizontalPadding
import one.only.player.core.ui.designsystem.components.rememberAppColors
import top.yukonga.miuix.kmp.basic.Button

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

    Column(modifier = Modifier.fillMaxSize()) {
        currentDirectory?.let { directory ->
            CurrentMoveDirectory(
                directory = directory,
                spaceCheck = spaceCheck,
            )
        }

        Box(modifier = Modifier.weight(1f)) {
            if (currentDirectory != null && content.directories.isEmpty()) {
                MediaMessageState(
                    icon = AppIcons.Folder,
                    title = stringResource(R.string.empty_directory),
                    contentPadding = PaddingValues(bottom = 8.dp),
                )
            } else {
                MoveTargetDirectoryList(
                    directories = content.directories,
                    isStorageRoot = currentDirectory == null,
                    bottomPadding = if (currentDirectory == null) contentPadding.calculateBottomPadding() else 8.dp,
                    onDirectoryClick = onDirectoryClick,
                )
            }
        }

        if (currentDirectory != null) {
            MoveTargetActionBar(
                isEnabled = canMoveHere,
                isMoving = isMoving,
                bottomPadding = contentPadding.calculateBottomPadding(),
                onMoveHere = onMoveHere,
            )
        }
    }
}

@Composable
private fun CurrentMoveDirectory(
    directory: MediaMoveTargetDirectory,
    spaceCheck: MediaMoveSpaceCheck?,
) {
    val statusText = moveSpaceStatusText(directory = directory, spaceCheck = spaceCheck)
    val isInsufficient = spaceCheck?.hasEnoughSpace == false

    AppSurface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("move_space_status"),
        color = rememberAppColors().surfaceContainer,
        shape = RoundedCornerShape(24.dp),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MoveTargetIcon(
                iconSize = 26.dp,
                containerSize = 46.dp,
                isInsufficient = isInsufficient,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                AppText(
                    text = directory.name,
                    role = AppTextRole.TITLE4,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                AppText(
                    text = directory.path,
                    role = AppTextRole.BODY2,
                    color = rememberAppColors().onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                statusText?.let { text ->
                    AppText(
                        text = text,
                        role = AppTextRole.BODY2,
                        color = if (isInsufficient) {
                            rememberAppColors().error
                        } else {
                            rememberAppColors().primary
                        },
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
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
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = appPageHorizontalPadding(stock = 12.dp),
            top = 4.dp,
            end = appPageHorizontalPadding(stock = 12.dp),
            bottom = bottomPadding,
        ),
        verticalArrangement = Arrangement.spacedBy(appListSpacing(CardItemGap)),
    ) {
        item {
            ListSectionTitle(
                text = stringResource(if (isStorageRoot) R.string.storage_locations else R.string.folders),
                contentPadding = PaddingValues(
                    start = 4.dp,
                    top = 4.dp,
                    bottom = 0.dp,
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
    val usedFraction = availablePercent?.let { percent -> 1f - percent / 100f }

    CardListItem(
        modifier = Modifier.testTag("item_move_target_${directory.path}"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        onClick = onClick,
        leadingContent = {
            MoveTargetIcon(
                iconSize = 28.dp,
                containerSize = 48.dp,
            )
        },
        content = {
            AppText(
                text = storage.name,
                role = AppTextRole.TITLE4,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        supportingContent = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                AppText(
                    text = directory.path,
                    role = AppTextRole.BODY2,
                    color = rememberAppColors().onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                usedFraction?.let { progress ->
                    AppLinearProgressIndicator(
                        progress = progress,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (availableBytes != null && availablePercent != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        AppText(
                            text = stringResource(
                                R.string.storage_available_percent,
                                Utils.formatFileSize(availableBytes),
                                availablePercent,
                            ),
                            role = AppTextRole.BODY2,
                            color = rememberAppColors().onSurfaceVariant,
                        )
                        totalBytes?.let { bytes ->
                            AppText(
                                text = stringResource(R.string.storage_total, Utils.formatFileSize(bytes)),
                                role = AppTextRole.BODY2,
                                color = rememberAppColors().onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        },
    )
}

@Composable
private fun FolderTargetItem(
    directory: MediaMoveTargetDirectory,
    onClick: () -> Unit,
) {
    CardListItem(
        modifier = Modifier.testTag("item_move_target_${directory.path}"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        onClick = onClick,
        leadingContent = {
            AppIcon(
                imageVector = AppIcons.Folder,
                contentDescription = null,
                tint = rememberAppColors().primary,
                modifier = Modifier.size(28.dp),
            )
        },
        content = {
            AppText(
                text = directory.name,
                role = AppTextRole.TITLE4,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        },
    )
}

@Composable
private fun MoveTargetIcon(
    iconSize: androidx.compose.ui.unit.Dp,
    containerSize: androidx.compose.ui.unit.Dp,
    isInsufficient: Boolean = false,
) {
    AppSurface(
        modifier = Modifier.size(containerSize),
        color = rememberAppColors().surfaceContainerHigh,
        shape = RoundedCornerShape(8.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            AppIcon(
                imageVector = if (isInsufficient) AppIcons.Priority else AppIcons.DriveFileMove,
                contentDescription = null,
                tint = if (isInsufficient) rememberAppColors().error else rememberAppColors().primary,
                modifier = Modifier.size(iconSize),
            )
        }
    }
}

@Composable
private fun MoveTargetActionBar(
    isEnabled: Boolean,
    isMoving: Boolean,
    bottomPadding: Dp,
    onMoveHere: () -> Unit,
) {
    AppSurface(
        color = rememberAppColors().surface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        if (LocalDesignSystem.current == DesignSystem.COUI) {
            CouiButton(
                text = stringResource(if (isMoving) R.string.moving else R.string.move_here),
                onClick = onMoveHere,
                enabled = isEnabled && !isMoving,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = bottomPadding)
                    .height(50.dp)
                    .testTag("btn_move_here"),
                style = CouiButtonStyle.Primary,
            )
            return@AppSurface
        }
        if (LocalDesignSystem.current == DesignSystem.MATERIAL3) {
            MaterialButton(
                onClick = onMoveHere,
                enabled = isEnabled && !isMoving,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = bottomPadding)
                    .height(50.dp)
                    .testTag("btn_move_here"),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppIcon(
                        imageVector = AppIcons.DriveFileMove,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                    AppText(
                        text = stringResource(if (isMoving) R.string.moving else R.string.move_here),
                        role = AppTextRole.BUTTON,
                    )
                }
            }
            return@AppSurface
        }
        Button(
            onClick = onMoveHere,
            enabled = isEnabled && !isMoving,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = bottomPadding)
                .height(50.dp)
                .testTag("btn_move_here"),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppIcon(
                    imageVector = AppIcons.DriveFileMove,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                AppText(
                    text = stringResource(if (isMoving) R.string.moving else R.string.move_here),
                    role = AppTextRole.BUTTON,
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
