package one.only.player.core.ui.designsystem.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text as MaterialText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import com.itos.coui.text.CouiTextKind
import com.itos.coui.text.Text as CouiText
import one.only.player.core.ui.designsystem.LocalAppComponents
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.theme.MiuixTheme

// 迁移期的排版刻度，与 Miuix TextStyles 一一对应
enum class AppTextRole {
    MAIN,
    PARAGRAPH,
    BODY1,
    BODY2,
    BUTTON,
    FOOTNOTE1,
    FOOTNOTE2,
    HEADLINE1,
    HEADLINE2,
    SUBTITLE,
    TITLE1,
    TITLE2,
    TITLE3,
    TITLE4,
}

// 文字控件契约：每套设计系统实现一份
interface AppTextComponents {
    @Composable
    fun Text(
        text: String,
        modifier: Modifier,
        role: AppTextRole,
        color: Color,
        maxLines: Int,
        overflow: TextOverflow,
        textAlign: TextAlign?,
        fontFamily: FontFamily?,
        fontWeight: FontWeight?,
        fontSize: TextUnit?,
        lineHeight: TextUnit?,
        softWrap: Boolean,
        style: TextStyle?,
    )

    @Composable
    fun fontSize(role: AppTextRole): TextUnit
}

internal object MiuixTextComponents : AppTextComponents {
    @Composable
    override fun Text(
        text: String,
        modifier: Modifier,
        role: AppTextRole,
        color: Color,
        maxLines: Int,
        overflow: TextOverflow,
        textAlign: TextAlign?,
        fontFamily: FontFamily?,
        fontWeight: FontWeight?,
        fontSize: TextUnit?,
        lineHeight: TextUnit?,
        softWrap: Boolean,
        style: TextStyle?,
    ) {
        MiuixText(
            text = text,
            modifier = modifier,
            color = color,
            textAlign = textAlign,
            overflow = overflow,
            softWrap = softWrap,
            maxLines = maxLines,
            fontFamily = fontFamily,
            fontWeight = fontWeight,
            fontSize = fontSize ?: TextUnit.Unspecified,
            lineHeight = lineHeight ?: TextUnit.Unspecified,
            style = style ?: role.miuixStyle(),
        )
    }

    @Composable
    override fun fontSize(role: AppTextRole): TextUnit = role.miuixStyle().fontSize
}

internal object Material3TextComponents : AppTextComponents {
    @Composable
    override fun Text(
        text: String,
        modifier: Modifier,
        role: AppTextRole,
        color: Color,
        maxLines: Int,
        overflow: TextOverflow,
        textAlign: TextAlign?,
        fontFamily: FontFamily?,
        fontWeight: FontWeight?,
        fontSize: TextUnit?,
        lineHeight: TextUnit?,
        softWrap: Boolean,
        style: TextStyle?,
    ) {
        val baseStyle = style ?: role.materialStyle()
        MaterialText(
            text = text,
            modifier = modifier,
            color = color,
            maxLines = maxLines,
            overflow = overflow,
            softWrap = softWrap,
            textAlign = textAlign,
            style = baseStyle.copy(
                fontFamily = fontFamily ?: baseStyle.fontFamily,
                fontWeight = fontWeight ?: baseStyle.fontWeight,
                fontSize = fontSize ?: baseStyle.fontSize,
                lineHeight = lineHeight ?: baseStyle.lineHeight,
            ),
        )
    }

    @Composable
    override fun fontSize(role: AppTextRole): TextUnit = role.materialStyle().fontSize
}

internal object CouiTextComponents : AppTextComponents {
    @Composable
    override fun Text(
        text: String,
        modifier: Modifier,
        role: AppTextRole,
        color: Color,
        maxLines: Int,
        overflow: TextOverflow,
        textAlign: TextAlign?,
        fontFamily: FontFamily?,
        fontWeight: FontWeight?,
        fontSize: TextUnit?,
        lineHeight: TextUnit?,
        softWrap: Boolean,
        style: TextStyle?,
    ) {
        val hasStyleOverride = fontFamily != null ||
            fontWeight != null ||
            fontSize != null ||
            lineHeight != null ||
            style != null
        val couiKind = role.couiKind()
        if (couiKind != null && !hasStyleOverride && softWrap) {
            CouiText(
                modifier = modifier,
                text = text,
                kind = couiKind,
                color = color,
                textAlign = textAlign,
                maxLines = maxLines,
                overflow = overflow,
            )
            return
        }
        MaterialText(
            text = text,
            modifier = modifier,
            color = color,
            maxLines = maxLines,
            overflow = overflow,
            softWrap = softWrap,
            textAlign = textAlign,
            style = style ?: role.materialStyle().copy(
                fontFamily = fontFamily ?: role.materialStyle().fontFamily,
                fontWeight = fontWeight ?: role.materialStyle().fontWeight,
                fontSize = fontSize ?: role.materialStyle().fontSize,
                lineHeight = lineHeight ?: role.materialStyle().lineHeight,
            ),
        )
    }

    @Composable
    override fun fontSize(role: AppTextRole): TextUnit = role.materialStyle().fontSize
}

// 文字门面，具体实现由当前设计系统提供
@Composable
fun AppText(
    text: String,
    modifier: Modifier = Modifier,
    role: AppTextRole = AppTextRole.MAIN,
    color: Color = Color.Unspecified,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
    textAlign: TextAlign? = null,
    fontFamily: FontFamily? = null,
    fontWeight: FontWeight? = null,
    fontSize: TextUnit? = null,
    lineHeight: TextUnit? = null,
    softWrap: Boolean = true,
    style: TextStyle? = null,
) {
    LocalAppComponents.current.text.Text(
        text = text,
        modifier = modifier,
        role = role,
        color = color,
        maxLines = maxLines,
        overflow = overflow,
        textAlign = textAlign,
        fontFamily = fontFamily,
        fontWeight = fontWeight,
        fontSize = fontSize,
        lineHeight = lineHeight,
        softWrap = softWrap,
        style = style,
    )
}

// 需要按角色取字号时使用，避免页面直接读 Miuix 样式
@Composable
fun AppTextRole.fontSize(): TextUnit = LocalAppComponents.current.text.fontSize(this)

@Composable
private fun AppTextRole.miuixStyle() = when (this) {
    AppTextRole.MAIN -> MiuixTheme.textStyles.main
    AppTextRole.PARAGRAPH -> MiuixTheme.textStyles.paragraph
    AppTextRole.BODY1 -> MiuixTheme.textStyles.body1
    AppTextRole.BODY2 -> MiuixTheme.textStyles.body2
    AppTextRole.BUTTON -> MiuixTheme.textStyles.button
    AppTextRole.FOOTNOTE1 -> MiuixTheme.textStyles.footnote1
    AppTextRole.FOOTNOTE2 -> MiuixTheme.textStyles.footnote2
    AppTextRole.HEADLINE1 -> MiuixTheme.textStyles.headline1
    AppTextRole.HEADLINE2 -> MiuixTheme.textStyles.headline2
    AppTextRole.SUBTITLE -> MiuixTheme.textStyles.subtitle
    AppTextRole.TITLE1 -> MiuixTheme.textStyles.title1
    AppTextRole.TITLE2 -> MiuixTheme.textStyles.title2
    AppTextRole.TITLE3 -> MiuixTheme.textStyles.title3
    AppTextRole.TITLE4 -> MiuixTheme.textStyles.title4
}

private fun AppTextRole.couiKind(): CouiTextKind? = when (this) {
    AppTextRole.BODY1 -> CouiTextKind.ItemTitle
    AppTextRole.FOOTNOTE1 -> CouiTextKind.ItemSummary
    AppTextRole.FOOTNOTE2 -> CouiTextKind.GroupFooter
    AppTextRole.SUBTITLE -> CouiTextKind.GroupTitle
    AppTextRole.TITLE2 -> CouiTextKind.TopBar
    AppTextRole.TITLE3 -> CouiTextKind.TopBar
    AppTextRole.TITLE4 -> CouiTextKind.GroupTitle
    AppTextRole.HEADLINE1 -> CouiTextKind.HomeTitle
    AppTextRole.PARAGRAPH,
    AppTextRole.MAIN,
    AppTextRole.BODY2,
    AppTextRole.BUTTON,
    AppTextRole.HEADLINE2,
    AppTextRole.TITLE1,
    -> null
}

@Composable
private fun AppTextRole.materialStyle() = when (this) {
    AppTextRole.PARAGRAPH -> MaterialTheme.typography.bodyLarge
    AppTextRole.BUTTON -> MaterialTheme.typography.labelLarge
    AppTextRole.FOOTNOTE1,
    AppTextRole.FOOTNOTE2,
    -> MaterialTheme.typography.bodySmall
    AppTextRole.HEADLINE1 -> MaterialTheme.typography.headlineLarge
    AppTextRole.HEADLINE2 -> MaterialTheme.typography.headlineSmall
    AppTextRole.SUBTITLE,
    AppTextRole.TITLE4,
    -> MaterialTheme.typography.titleSmall
    AppTextRole.TITLE1 -> MaterialTheme.typography.headlineMedium
    AppTextRole.TITLE2 -> MaterialTheme.typography.titleLarge
    AppTextRole.TITLE3 -> MaterialTheme.typography.titleMedium
    AppTextRole.MAIN -> MaterialTheme.typography.bodyMedium
    AppTextRole.BODY1 -> MaterialTheme.typography.bodyLarge
    AppTextRole.BODY2 -> MaterialTheme.typography.bodyMedium
}
