package one.only.player.settings.screens.about

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mikepenz.aboutlibraries.Libs
import com.mikepenz.aboutlibraries.entity.Library
import one.only.player.core.common.Logger
import one.only.player.core.ui.R
import one.only.player.core.ui.components.AppIconButton
import one.only.player.core.ui.components.AppScaffold
import one.only.player.core.ui.components.AppTopAppBar
import one.only.player.core.ui.components.PageContentTopPadding
import one.only.player.core.ui.designsystem.AppIcons
import one.only.player.core.ui.designsystem.components.AppChip
import one.only.player.core.ui.designsystem.components.AppClickableRow
import one.only.player.core.ui.designsystem.components.AppIcon
import one.only.player.core.ui.designsystem.components.AppPreferenceCard
import one.only.player.core.ui.designsystem.components.AppText
import one.only.player.core.ui.designsystem.components.AppTextRole
import one.only.player.core.ui.designsystem.components.appPageHorizontalPadding
import one.only.player.core.ui.designsystem.components.rememberAppColors
import one.only.player.core.ui.designsystem.components.rememberAppScrollBehavior
import one.only.player.core.ui.extensions.plus
import one.only.player.core.ui.extensions.withBottomFallback
import one.only.player.feature.settings.R as SettingsR

@Composable
fun LibrariesScreen(
    onNavigateUp: () -> Unit,
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val libs = remember(context) { loadLibraries(context) }

    val scrollBehavior = rememberAppScrollBehavior()
    val horizontalPadding = appPageHorizontalPadding()

    AppScaffold(
        topBar = {
            AppTopAppBar(
                title = stringResource(id = R.string.libraries),
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    AppIconButton(
                        onClick = onNavigateUp,
                        modifier = Modifier
                            .padding(start = 12.dp)
                            .testTag("button_libraries_back"),
                    ) {
                        AppIcon(
                            imageVector = AppIcons.ArrowBack,
                            contentDescription = stringResource(id = R.string.navigate_up),
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        if (libs == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding.withBottomFallback())
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                AppText(
                    text = stringResource(id = R.string.unknown_error),
                    role = AppTextRole.BODY1,
                )
            }

            return@AppScaffold
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            contentPadding = innerPadding.withBottomFallback() +
                PaddingValues(top = PageContentTopPadding) +
                PaddingValues(horizontal = horizontalPadding),
        ) {
            item(key = "libraries_card") {
                AppPreferenceCard(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = PaddingValues(0.dp),
                ) {
                    libs.libraries.forEachIndexed { index, library ->
                        LibraryItem(
                            library = library,
                            modifier = Modifier.testTag("item_library_$index"),
                            onClick = {
                                library.website?.takeIf { it.isNotBlank() }?.let {
                                    uriHandler.openUriOrShowToast(uri = it, context = context)
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryItem(
    library: Library,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colors = rememberAppColors()
    AppClickableRow(
        modifier = modifier,
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AppText(
                text = library.name,
                role = AppTextRole.TITLE3,
                fontSize = 17.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            library.artifactVersion?.let {
                AppText(
                    text = it,
                    color = colors.onSurfaceVariant,
                    role = AppTextRole.BODY2,
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            AppText(
                text = library.developers.takeIf { it.isNotEmpty() }
                    ?.mapNotNull { it.name }
                    ?.joinToString(", ")
                    ?: library.organization?.name ?: "",
                color = colors.onSurfaceVariant,
                role = AppTextRole.BODY2,
            )
            FlowRow(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                library.licenses.forEach {
                    AppChip(text = it.name)
                }
            }
        }
    }
}

private fun loadLibraries(context: Context): Libs? = try {
    val librariesJson = context.resources.openRawResource(SettingsR.raw.aboutlibraries)
        .bufferedReader()
        .use { it.readText() }

    Libs.Builder()
        .withJson(librariesJson)
        .build()
} catch (throwable: Throwable) {
    Logger.error(TAG, "Failed to load libraries metadata", throwable)
    null
}

private const val TAG = "LibrariesScreen"
