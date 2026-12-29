package one.only.player.core.ui.components

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import one.only.player.core.ui.R
import one.only.player.core.ui.designsystem.AppIcons
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

object OptionsDialogDefaults {
    const val SEARCH_THRESHOLD: Int = 15
}

fun shouldShowOptionsSearch(itemCount: Int): Boolean = itemCount > OptionsDialogDefaults.SEARCH_THRESHOLD

fun matchesOptionSearch(query: String, vararg candidates: String): Boolean {
    val keyword = query.trim()
    if (keyword.isEmpty()) return true
    return candidates.any { it.contains(keyword, ignoreCase = true) }
}

@Composable
fun OptionsDialog(
    title: String,
    onDismissClick: () -> Unit,
    modifier: Modifier = Modifier,
    headerContent: @Composable (() -> Unit)? = null,
    options: LazyListScope.() -> Unit,
) {
    AppDialog(
        modifier = modifier,
        onDismissRequest = onDismissClick,
        title = title,
        content = {
            // 搜索头部与选项列表合并进同一张卡片，避免多层圆角边框堆叠。
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (headerContent != null) {
                        headerContent()
                        HorizontalDivider()
                    }
                    LazyColumn(
                        modifier = Modifier
                            .heightIn(max = AppDialogDefaults.contentMaxHeight)
                            .selectableGroup(),
                        content = options,
                    )
                }
            }
        },
        confirmButton = { DoneButton(onClick = onDismissClick) },
    )
}

@Composable
fun OptionsDialogSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = stringResource(R.string.search_options),
    testTag: String = "input_options_dialog_search",
    clearTestTag: String = "btn_clear_options_dialog_search",
    matchCount: Int? = null,
) {
    val colorScheme = MiuixTheme.colorScheme
    val keyboardController = LocalSoftwareKeyboardController.current
    var isFocused by remember { mutableStateOf(false) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(start = 16.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = AppIcons.Search,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = if (isFocused) colorScheme.primary else colorScheme.onSurfaceVariantSummary,
        )
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (query.isEmpty()) {
                Text(
                    text = placeholder,
                    style = MiuixTheme.textStyles.body1,
                    color = colorScheme.onSurfaceVariantSummary.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { isFocused = it.isFocused }
                    .semantics { contentDescription = placeholder }
                    .testTag(testTag),
                singleLine = true,
                textStyle = MiuixTheme.textStyles.body1.copy(color = colorScheme.onSurface),
                cursorBrush = SolidColor(colorScheme.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { keyboardController?.hide() }),
            )
        }
        if (matchCount != null && query.isNotBlank()) {
            Text(
                text = matchCount.toString(),
                modifier = Modifier.testTag("text_options_dialog_match_count"),
                style = MiuixTheme.textStyles.footnote1.copy(fontFeatureSettings = "tnum"),
                color = colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
            )
        }
        if (query.isNotEmpty()) {
            val clearDescription = stringResource(R.string.clear_search)
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(colorScheme.onBackground.copy(alpha = 0.08f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = LocalIndication.current,
                        role = Role.Button,
                        onClick = { onQueryChange("") },
                    )
                    .semantics { contentDescription = clearDescription }
                    .testTag(clearTestTag),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = AppIcons.Close,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = colorScheme.onSurfaceVariantSummary,
                )
            }
        }
    }
}

@Composable
fun OptionsDialogEmptyState(
    modifier: Modifier = Modifier,
    text: String = stringResource(R.string.no_results_found),
    onClearSearch: (() -> Unit)? = null,
    clearTestTag: String = "btn_clear_options_dialog_empty",
) {
    val colorScheme = MiuixTheme.colorScheme
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(colorScheme.onBackground.copy(alpha = 0.06f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = AppIcons.Search,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = colorScheme.onSurfaceVariantSummary,
            )
        }
        Text(
            modifier = Modifier.testTag("text_options_dialog_empty"),
            text = text,
            style = MiuixTheme.textStyles.body2,
            color = colorScheme.onSurfaceVariantSummary,
            textAlign = TextAlign.Center,
        )
        if (onClearSearch != null) {
            Box(
                modifier = Modifier
                    .padding(top = 2.dp)
                    .clip(CircleShape)
                    .background(colorScheme.primary.copy(alpha = 0.14f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = LocalIndication.current,
                        role = Role.Button,
                        onClick = onClearSearch,
                    )
                    .padding(horizontal = 14.dp, vertical = 6.dp)
                    .testTag(clearTestTag),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.clear_search),
                    style = MiuixTheme.textStyles.footnote1,
                    fontWeight = FontWeight.Medium,
                    color = colorScheme.primary,
                )
            }
        }
    }
}
