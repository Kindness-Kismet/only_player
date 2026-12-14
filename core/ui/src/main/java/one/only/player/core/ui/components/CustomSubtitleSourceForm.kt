package one.only.player.core.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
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
import one.only.player.core.ui.designsystem.components.AppText
import one.only.player.core.ui.designsystem.components.AppTextButton
import one.only.player.core.ui.designsystem.components.AppTextField
import one.only.player.core.ui.designsystem.components.AppTextRole

@Composable
internal fun CustomSubtitleSourceForm(onAdd: (CustomSubtitleSource) -> Unit) {
    val name = rememberTextFieldState()
    val endpoint = rememberTextFieldState()
    val items = rememberTextFieldState("data")
    val title = rememberTextFieldState("name")
    val url = rememberTextFieldState("url")
    val language = rememberTextFieldState("language")
    val format = rememberTextFieldState("ext")
    var hasError by rememberSaveable { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SourceField("name", R.string.subtitle_source_name, name)
        SourceField("endpoint", R.string.subtitle_source_endpoint, endpoint)
        AppText(stringResource(R.string.subtitle_source_hint), role = AppTextRole.FOOTNOTE1)
        SourceField("items", R.string.subtitle_source_items, items)
        SourceField("title", R.string.subtitle_source_title, title)
        SourceField("url", R.string.subtitle_source_url, url)
        SourceField("language", R.string.subtitle_source_language, language)
        SourceField("format", R.string.subtitle_source_format, format)
        if (hasError) AppText(stringResource(R.string.subtitle_source_invalid))
        AppTextButton(
            modifier = Modifier.fillMaxWidth().testTag("btn_confirm_add_subtitle_source"),
            text = stringResource(R.string.subtitle_add_source),
            onClick = {
                val source = CustomSubtitleSource(UUID.randomUUID().toString(), name.text.toString().trim(), endpoint.text.toString().trim(), items.text.toString().trim(), title.text.toString().trim(), url.text.toString().trim(), language.text.toString().trim(), format.text.toString().trim())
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
    state: TextFieldState,
) {
    AppTextField(
        modifier = Modifier.fillMaxWidth().testTag("input_subtitle_source_$id"),
        state = state,
        label = stringResource(label),
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = if (id == "endpoint") KeyboardType.Uri else KeyboardType.Ascii, autoCorrectEnabled = false),
    )
}
