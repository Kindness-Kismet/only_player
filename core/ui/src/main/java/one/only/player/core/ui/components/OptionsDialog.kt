package one.only.player.core.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import one.only.player.core.ui.R
import one.only.player.core.ui.designsystem.AppIcons
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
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
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                headerContent?.invoke()
                Card(modifier = Modifier.fillMaxWidth()) {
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
) {
    val colorScheme = MiuixTheme.colorScheme
    TextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier
            .fillMaxWidth()
            .testTag(testTag),
        singleLine = true,
        label = placeholder,
        leadingIcon = {
            Icon(
                imageVector = AppIcons.Search,
                contentDescription = null,
                modifier = Modifier.padding(start = 12.dp, end = 4.dp).size(18.dp),
                tint = colorScheme.onSurfaceVariantSummary,
            )
        },
        trailingIcon = if (query.isNotEmpty()) {
            {
                AppIconButton(
                    modifier = Modifier
                        .padding(end = 6.dp)
                        .size(32.dp)
                        .testTag(clearTestTag),
                    onClick = { onQueryChange("") },
                ) {
                    Icon(
                        imageVector = AppIcons.Close,
                        contentDescription = stringResource(R.string.clear_search),
                        modifier = Modifier.size(18.dp),
                        tint = colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
        } else {
            null
        },
    )
}

@Composable
fun OptionsDialogEmptyState(
    modifier: Modifier = Modifier,
    text: String = stringResource(R.string.no_results_found),
) {
    Text(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 24.dp)
            .testTag("text_options_dialog_empty"),
        text = text,
        style = MiuixTheme.textStyles.body2,
        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        textAlign = TextAlign.Center,
    )
}
