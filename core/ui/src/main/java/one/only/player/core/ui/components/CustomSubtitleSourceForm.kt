package one.only.player.core.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.util.UUID
import one.only.player.core.model.CustomSubtitleSource
import one.only.player.core.ui.R
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.basic.TextButton as MiuixTextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun CustomSubtitleSourceForm(onAdd: (CustomSubtitleSource) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var endpoint by rememberSaveable { mutableStateOf("") }
    var items by rememberSaveable { mutableStateOf("data") }
    var title by rememberSaveable { mutableStateOf("name") }
    var url by rememberSaveable { mutableStateOf("url") }
    var language by rememberSaveable { mutableStateOf("language") }
    var format by rememberSaveable { mutableStateOf("ext") }
    var hasError by rememberSaveable { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SourceField("name", R.string.subtitle_source_name, name) { name = it }
        SourceField("endpoint", R.string.subtitle_source_endpoint, endpoint) { endpoint = it }
        MiuixText(stringResource(R.string.subtitle_source_hint), style = MiuixTheme.textStyles.footnote1)
        SourceField("items", R.string.subtitle_source_items, items) { items = it }
        SourceField("title", R.string.subtitle_source_title, title) { title = it }
        SourceField("url", R.string.subtitle_source_url, url) { url = it }
        SourceField("language", R.string.subtitle_source_language, language) { language = it }
        SourceField("format", R.string.subtitle_source_format, format) { format = it }
        if (hasError) MiuixText(stringResource(R.string.subtitle_source_invalid))
        MiuixTextButton(
            modifier = Modifier.fillMaxWidth().testTag("btn_confirm_add_subtitle_source"),
            text = stringResource(R.string.subtitle_add_source),
            onClick = {
                val source = CustomSubtitleSource(UUID.randomUUID().toString(), name.trim(), endpoint.trim(), items.trim(), title.trim(), url.trim(), language.trim(), format.trim())
                hasError = !source.isValid()
                if (!hasError) onAdd(source)
            },
        )
    }
}

@Composable
private fun SourceField(
    id: String,
    label: Int,
    value: String,
    onChange: (String) -> Unit,
) {
    TextField(
        modifier = Modifier.fillMaxWidth().testTag("input_subtitle_source_$id"),
        value = value,
        onValueChange = onChange,
        label = stringResource(label),
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = if (id == "endpoint") KeyboardType.Uri else KeyboardType.Ascii, autoCorrectEnabled = false),
    )
}
