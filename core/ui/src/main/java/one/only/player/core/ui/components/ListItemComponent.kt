package one.only.player.core.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface as MaterialSurface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.itos.coui.layout.CouiPageDefaults
import com.itos.coui.layout.Group
import com.itos.coui.text.CouiTextKind
import com.itos.coui.text.Text as CouiText
import one.only.player.core.ui.designsystem.LocalAppComponents
import one.only.player.core.ui.designsystem.components.AppText
import one.only.player.core.ui.designsystem.components.AppTextRole
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.theme.MiuixTheme

val CardItemGap = 8.dp
val SettingsGroupGap = 12.dp
val PageContentTopPadding = 18.dp

// 列表条目契约
interface AppListComponents {
    @Composable
    fun CardListItem(
        modifier: Modifier,
        isSelected: Boolean,
        isEnabled: Boolean,
        contentPadding: PaddingValues,
        containerColor: Color,
        selectedContainerColor: Color,
        colors: Any?,
        shapes: Any?,
        leadingContent: @Composable (() -> Unit)?,
        trailingContent: @Composable RowScope.() -> Unit,
        overlineContent: @Composable (() -> Unit)?,
        supportingContent: @Composable (() -> Unit)?,
        content: @Composable () -> Unit,
        onClick: () -> Unit,
        onLongClick: (() -> Unit)?,
        interactionSource: MutableInteractionSource?,
        isGridItem: Boolean,
    )

    @Composable
    fun ListSectionTitle(
        modifier: Modifier,
        text: String,
        contentPadding: PaddingValues,
        color: Color,
    )
}

internal object MiuixListComponents : AppListComponents {
    @OptIn(ExperimentalFoundationApi::class)
    @Composable
    override fun CardListItem(
        modifier: Modifier,
        isSelected: Boolean,
        isEnabled: Boolean,
        contentPadding: PaddingValues,
        containerColor: Color,
        selectedContainerColor: Color,
        colors: Any?,
        shapes: Any?,
        leadingContent: @Composable (() -> Unit)?,
        trailingContent: @Composable RowScope.() -> Unit,
        overlineContent: @Composable (() -> Unit)?,
        supportingContent: @Composable (() -> Unit)?,
        content: @Composable () -> Unit,
        onClick: () -> Unit,
        onLongClick: (() -> Unit)?,
        interactionSource: MutableInteractionSource?,
        isGridItem: Boolean,
    ) {
        @Suppress("UNUSED_VARIABLE")
        val ignoredMaterialCompatibility = colors to shapes
        val itemInteractionSource = interactionSource ?: remember { MutableInteractionSource() }
        val itemShape = preferenceCardShape()
        val clickableModifier = if (isEnabled) {
            Modifier
                .clip(itemShape)
                .combinedClickable(
                    interactionSource = itemInteractionSource,
                    indication = LocalIndication.current,
                    onClick = onClick,
                    onLongClick = onLongClick,
                )
        } else {
            Modifier
        }

        Surface(
            shape = itemShape,
            color = if (isSelected) {
                selectedContainerColor.takeOrElse { MiuixTheme.colorScheme.primaryContainer }
            } else {
                containerColor.takeOrElse { MiuixTheme.colorScheme.surfaceContainer }
            },
            modifier = modifier.then(clickableModifier),
        ) {
            BasicComponent(
                startAction = leadingContent,
                endActions = trailingContent,
                insideMargin = contentPadding,
                enabled = isEnabled,
            ) {
                overlineContent?.invoke()
                content()
                supportingContent?.let {
                    Spacer(modifier = Modifier.height(4.dp))
                    it()
                }
            }
        }
    }

    @Composable
    override fun ListSectionTitle(
        modifier: Modifier,
        text: String,
        contentPadding: PaddingValues,
        color: Color,
    ) {
        // Section title, left aligned.
        top.yukonga.miuix.kmp.basic.Text(
            text = text,
            modifier = modifier
                .fillMaxWidth()
                .padding(contentPadding),
            color = color.takeOrElse { MiuixTheme.colorScheme.primary },
            style = MiuixTheme.textStyles.subtitle,
            textAlign = TextAlign.Start,
        )
    }
}

internal object CouiListComponents : AppListComponents {
    @Composable
    override fun CardListItem(
        modifier: Modifier,
        isSelected: Boolean,
        isEnabled: Boolean,
        contentPadding: PaddingValues,
        containerColor: Color,
        selectedContainerColor: Color,
        colors: Any?,
        shapes: Any?,
        leadingContent: @Composable (() -> Unit)?,
        trailingContent: @Composable RowScope.() -> Unit,
        overlineContent: @Composable (() -> Unit)?,
        supportingContent: @Composable (() -> Unit)?,
        content: @Composable () -> Unit,
        onClick: () -> Unit,
        onLongClick: (() -> Unit)?,
        interactionSource: MutableInteractionSource?,
        isGridItem: Boolean,
    ) {
        if (isGridItem) {
            CouiGridCardListItem(
                modifier = modifier,
                isEnabled = isEnabled,
                leadingContent = leadingContent,
                trailingContent = trailingContent,
                overlineContent = overlineContent,
                supportingContent = supportingContent,
                content = content,
                onClick = onClick,
                onLongClick = onLongClick,
                interactionSource = interactionSource,
            )
            return
        }
        CouiCardListItem(
            modifier = modifier,
            isSelected = isSelected,
            isEnabled = isEnabled,
            selectedContainerColor = selectedContainerColor,
            leadingContent = leadingContent,
            trailingContent = trailingContent,
            overlineContent = overlineContent,
            supportingContent = supportingContent,
            content = content,
            onClick = onClick,
            onLongClick = onLongClick,
            interactionSource = interactionSource,
        )
    }

    @Composable
    override fun ListSectionTitle(
        modifier: Modifier,
        text: String,
        contentPadding: PaddingValues,
        color: Color,
    ) {
        CouiText(
            text = text,
            kind = CouiTextKind.GroupTitle,
            color = color,
            textAlign = TextAlign.Start,
            modifier = modifier
                .fillMaxWidth()
                .padding(contentPadding),
        )
    }
}

internal object Material3ListComponents : AppListComponents {
    @OptIn(ExperimentalFoundationApi::class)
    @Composable
    override fun CardListItem(
        modifier: Modifier,
        isSelected: Boolean,
        isEnabled: Boolean,
        contentPadding: PaddingValues,
        containerColor: Color,
        selectedContainerColor: Color,
        colors: Any?,
        shapes: Any?,
        leadingContent: @Composable (() -> Unit)?,
        trailingContent: @Composable RowScope.() -> Unit,
        overlineContent: @Composable (() -> Unit)?,
        supportingContent: @Composable (() -> Unit)?,
        content: @Composable () -> Unit,
        onClick: () -> Unit,
        onLongClick: (() -> Unit)?,
        interactionSource: MutableInteractionSource?,
        isGridItem: Boolean,
    ) {
        @Suppress("UNUSED_VARIABLE")
        val ignoredMaterialCompatibility = colors to shapes
        val itemInteractionSource = interactionSource ?: remember { MutableInteractionSource() }
        val itemShape = preferenceCardShape()
        val clickableModifier = if (isEnabled) {
            Modifier
                .clip(itemShape)
                .combinedClickable(
                    interactionSource = itemInteractionSource,
                    indication = LocalIndication.current,
                    onClick = onClick,
                    onLongClick = onLongClick,
                )
        } else {
            Modifier
        }
        val container = if (isSelected) {
            selectedContainerColor.takeOrElse { MaterialTheme.colorScheme.secondaryContainer }
        } else {
            containerColor.takeOrElse { MaterialTheme.colorScheme.surfaceContainerLow }
        }
        MaterialSurface(
            shape = itemShape,
            color = container,
            modifier = modifier.then(clickableModifier),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(contentPadding),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                leadingContent?.invoke()
                // 封面与名称之间留出间距，避免紧贴
                if (leadingContent != null) {
                    Spacer(modifier = Modifier.width(12.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    overlineContent?.invoke()
                    content()
                    supportingContent?.let {
                        Spacer(modifier = Modifier.height(4.dp))
                        it()
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    content = trailingContent,
                )
            }
        }
    }

    @Composable
    override fun ListSectionTitle(
        modifier: Modifier,
        text: String,
        contentPadding: PaddingValues,
        color: Color,
    ) {
        AppText(
            text = text,
            role = AppTextRole.SUBTITLE,
            color = color.takeOrElse { MaterialTheme.colorScheme.primary },
            modifier = modifier.padding(contentPadding),
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CardListItem(
    modifier: Modifier = Modifier,
    isSelected: Boolean = false,
    isEnabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    containerColor: Color = Color.Unspecified,
    selectedContainerColor: Color = Color.Unspecified,
    colors: Any? = null,
    shapes: Any? = null,
    leadingContent: @Composable (() -> Unit)? = null,
    trailingContent: @Composable RowScope.() -> Unit = {},
    overlineContent: @Composable (() -> Unit)? = null,
    supportingContent: @Composable (() -> Unit)? = null,
    content: @Composable () -> Unit,
    onClick: () -> Unit = {},
    onLongClick: (() -> Unit)? = null,
    interactionSource: MutableInteractionSource? = null,
    isGridItem: Boolean = false,
) {
    LocalAppComponents.current.list.CardListItem(
        modifier = modifier,
        isSelected = isSelected,
        isEnabled = isEnabled,
        contentPadding = contentPadding,
        containerColor = containerColor,
        selectedContainerColor = selectedContainerColor,
        colors = colors,
        shapes = shapes,
        leadingContent = leadingContent,
        trailingContent = trailingContent,
        overlineContent = overlineContent,
        supportingContent = supportingContent,
        content = content,
        onClick = onClick,
        onLongClick = onLongClick,
        interactionSource = interactionSource,
        isGridItem = isGridItem,
    )
}

@Composable
fun ListSectionTitle(
    modifier: Modifier = Modifier,
    text: String,
    contentPadding: PaddingValues = PaddingValues(
        top = 4.dp,
        bottom = 4.dp,
    ),
    color: Color = Color.Unspecified,
) {
    LocalAppComponents.current.list.ListSectionTitle(
        modifier = modifier,
        text = text,
        contentPadding = contentPadding,
        color = color,
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CouiGridCardListItem(
    modifier: Modifier,
    isEnabled: Boolean,
    leadingContent: @Composable (() -> Unit)?,
    trailingContent: @Composable RowScope.() -> Unit,
    overlineContent: @Composable (() -> Unit)?,
    supportingContent: @Composable (() -> Unit)?,
    content: @Composable () -> Unit,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    interactionSource: MutableInteractionSource?,
) {
    // 网格单元不套 Group，避免每个格子再叠加卡片边距
    val itemInteractionSource = interactionSource ?: remember { MutableInteractionSource() }
    val clickableModifier = if (isEnabled) {
        Modifier.combinedClickable(
            interactionSource = itemInteractionSource,
            indication = LocalIndication.current,
            onClick = onClick,
            onLongClick = onLongClick,
        )
    } else {
        Modifier
    }
    Box(modifier = modifier.then(clickableModifier)) {
        Column(modifier = Modifier.fillMaxWidth()) {
            leadingContent?.invoke()
            overlineContent?.invoke()
            content()
            supportingContent?.let {
                Spacer(modifier = Modifier.height(4.dp))
                it()
            }
        }
        Row(modifier = Modifier.align(Alignment.TopEnd), content = trailingContent)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CouiCardListItem(
    modifier: Modifier,
    isSelected: Boolean,
    isEnabled: Boolean,
    selectedContainerColor: Color,
    leadingContent: @Composable (() -> Unit)?,
    trailingContent: @Composable RowScope.() -> Unit,
    overlineContent: @Composable (() -> Unit)?,
    supportingContent: @Composable (() -> Unit)?,
    content: @Composable () -> Unit,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    interactionSource: MutableInteractionSource?,
) {
    val itemInteractionSource = interactionSource ?: remember { MutableInteractionSource() }
    val clickableModifier = if (isEnabled) {
        Modifier.combinedClickable(
            interactionSource = itemInteractionSource,
            indication = LocalIndication.current,
            onClick = onClick,
            onLongClick = onLongClick,
        )
    } else {
        Modifier
    }
    val pageColors = CouiPageDefaults.themeColors()
    val groupColors = if (isSelected) pageColors.copy(card = selectedContainerColor.takeOrElse { pageColors.card }) else pageColors
    // 不走 Item 的固定 24dp 图标槽（文件夹底板与视频预览会被挤压消失），自绘行保留 Group 容器与 COUI 行内边距
    Group(modifier = modifier, colors = groupColors) {
        Row(
            modifier = clickableModifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = CouiPageDefaults.rowMinHeight)
                .padding(
                    horizontal = CouiPageDefaults.rowPadding,
                    vertical = CouiPageDefaults.contentPadding,
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            leadingContent?.let {
                Box(modifier = Modifier.padding(end = CouiPageDefaults.iconSpacing)) { it() }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(CouiPageDefaults.summarySpacing),
            ) {
                overlineContent?.invoke()
                content()
                supportingContent?.let {
                    Spacer(modifier = Modifier.height(4.dp))
                    it()
                }
            }
            Row(content = trailingContent)
        }
    }
}
