package com.smartisan.music.ui.settings

import android.content.res.Configuration
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.smartisan.music.R
import com.smartisan.music.data.settings.SplashStyle
import com.smartisan.music.launcher.AppIcon
import com.smartisan.music.ui.components.collectSmartisanPressedAsState
import com.smartisan.music.ui.components.SmartisanTitleBar
import com.smartisan.music.ui.components.SmartisanTitleBarAction
import com.smartisan.music.ui.components.rememberSmartisanDrawablePainter
import com.smartisan.music.ui.components.smartisanClick
import com.smartisan.music.ui.components.smartisanPainterBackground
import com.smartisan.music.ui.components.smartisanShadowBackground
import com.smartisan.music.ui.components.smartisanStateColor
import com.smartisan.music.ui.components.smartisanTextSize

internal fun AppIcon.labelRes(): Int =
    when (this) {
        AppIcon.Original -> R.string.app_icon_original
        AppIcon.Modern -> R.string.app_icon_modern
    }

private fun AppIcon.summaryRes(): Int =
    when (this) {
        AppIcon.Original -> R.string.app_icon_original_summary
        AppIcon.Modern -> R.string.app_icon_modern_summary
    }

@DrawableRes
private fun AppIcon.previewRes(): Int =
    when (this) {
        AppIcon.Original -> R.mipmap.ic_launcher
        AppIcon.Modern -> R.mipmap.ic_launcher_modern
    }

private fun SplashStyle.summaryRes(): Int =
    when (this) {
        SplashStyle.Classic -> R.string.splash_classic_summary
        SplashStyle.Vinyl -> R.string.splash_vinyl_summary
        SplashStyle.Anime -> R.string.splash_anime_summary
        SplashStyle.Custom -> R.string.splash_custom_summary
    }

@DrawableRes
private fun SplashStyle.previewRes(): Int =
    when (this) {
        SplashStyle.Classic -> R.mipmap.ic_launcher
        SplashStyle.Vinyl -> R.drawable.startup_vinyl_art
        SplashStyle.Anime -> R.drawable.startup_anime
        SplashStyle.Custom -> R.mipmap.ic_launcher
    }

/** 合并后的「图标与启动页」设置页。 */
@Composable
internal fun AppIconAndSplashSettingsPage(
    active: Boolean,
    selectedIcon: AppIcon,
    selectedStyle: SplashStyle,
    customConfigured: Boolean,
    onClose: () -> Unit,
    onIconSelected: (AppIcon) -> Unit,
    onStyleSelected: (SplashStyle) -> Unit,
    onCustomImagePicked: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scrollState = rememberScrollState()
    Column(modifier = modifier.fillMaxSize().background(colorResource(R.color.page_background))) {
        if (active) {
            SmartisanTitleBar(
                title = stringResource(R.string.app_icon_and_splash),
                modifier = Modifier.fillMaxWidth(),
                navigationIcon =
                    SmartisanTitleBarAction(
                        iconRes = R.drawable.standard_icon_back_selector,
                        contentDescription = stringResource(R.string.back),
                        onClick = onClose,
                    ),
            )
            Column(
                modifier =
                    Modifier.fillMaxWidth()
                        .weight(1f)
                        .smartisanPainterBackground(
                            painter = rememberSmartisanDrawablePainter(R.drawable.account_background)
                        )
                        .verticalScroll(scrollState)
            ) {
                val margin = dimensionResource(R.dimen.list_item_left_right_margin)
                val tips =
                    TextStyle(
                        color = colorResource(R.color.setting_item_summary_text_color),
                        fontSize = smartisanTextSize(R.dimen.settings_item_tips_text_size),
                        fontFamily = FontFamily.SansSerif,
                        platformStyle = PlatformTextStyle(includeFontPadding = true),
                    )

                SectionLabel(stringResource(R.string.app_icon_choose), tips, margin)
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = margin).selectableGroup()
                ) {
                    AppIcon.entries.forEachIndexed { index, icon ->
                        IconRow(
                            icon = icon,
                            selected = icon == selectedIcon,
                            shape =
                                when (index) {
                                    0 -> CardShape.Top
                                    AppIcon.entries.lastIndex -> CardShape.Bottom
                                    else -> CardShape.Middle
                                },
                            onClick = { if (icon != selectedIcon) onIconSelected(icon) },
                        )
                    }
                }
                HintText(stringResource(R.string.app_icon_refresh_hint), tips, margin)

                Spacer(Modifier.height(22.dp))
                SectionLabel(stringResource(R.string.splash_choose), tips, margin)
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = margin).selectableGroup()
                ) {
                    SplashStyle.entries.forEachIndexed { index, style ->
                        SplashRow(
                            style = style,
                            selected = style == selectedStyle,
                            shape =
                                when (index) {
                                    0 -> CardShape.Top
                                    SplashStyle.entries.lastIndex -> CardShape.Bottom
                                    else -> CardShape.Middle
                                },
                            customConfigured = customConfigured,
                            onClick = {
                                if (style == SplashStyle.Custom && !customConfigured) {
                                    onCustomImagePicked()
                                } else if (style != selectedStyle) {
                                    onStyleSelected(style)
                                }
                            },
                        )
                    }
                }
                HintText(stringResource(R.string.splash_custom_summary), tips, margin)
                Spacer(Modifier.height(dimensionResource(R.dimen.list_item_vertical_gap)))
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String, style: TextStyle, margin: androidx.compose.ui.unit.Dp) {
    BasicText(
        text = text,
        style = style.copy(fontWeight = FontWeight.Bold),
        modifier =
            Modifier.fillMaxWidth()
                .padding(horizontal = margin + OptionMetrics.TipsHorizontalPadding)
                .padding(bottom = OptionMetrics.SectionTitleBottomPadding),
    )
}

@Composable
private fun HintText(text: String, style: TextStyle, margin: androidx.compose.ui.unit.Dp) {
    BasicText(
        text = text,
        style = style,
        modifier =
            Modifier.fillMaxWidth()
                .padding(horizontal = margin + OptionMetrics.TipsHorizontalPadding)
                .padding(top = OptionMetrics.HintTopPadding),
    )
}

@Composable
private fun IconRow(
    icon: AppIcon,
    selected: Boolean,
    shape: CardShape,
    onClick: () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectSmartisanPressedAsState()
    val focused by source.collectIsFocusedAsState()
    val title = stringResource(icon.labelRes())
    val summary = stringResource(icon.summaryRes())
    val description = stringResource(R.string.app_icon_option_description, title, summary)
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(
            modifier =
                Modifier.fillMaxWidth()
                    .height(dimensionResource(R.dimen.list_item_min_height))
                    .smartisanShadowBackground(
                        backgroundRes = shape.backgroundRes,
                        shadowRes = shape.shadowRes,
                        pressed = pressed,
                        selected = selected,
                        focused = focused,
                    )
                    .selectable(
                        selected = selected,
                        interactionSource = source,
                        indication = null,
                        role = Role.RadioButton,
                        onClick = smartisanClick(onClick),
                    )
                    .semantics { contentDescription = description }
                    .padding(
                        start = OptionMetrics.PreviewStartMargin,
                        end = OptionMetrics.SelectedEndMargin,
                    ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                painter = rememberSmartisanDrawablePainter(icon.previewRes()),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(OptionMetrics.IconPreviewSize),
            )
            OptionText(title, summary, pressed, selected, focused, isRtl)
            SelectionMark(selected, pressed)
        }
    }
}

@Composable
private fun SplashRow(
    style: SplashStyle,
    selected: Boolean,
    shape: CardShape,
    customConfigured: Boolean,
    onClick: () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectSmartisanPressedAsState()
    val focused by source.collectIsFocusedAsState()
    val title = stringResource(style.labelRes)
    val summary =
        if (style == SplashStyle.Custom && !customConfigured) {
            stringResource(R.string.splash_custom_not_set)
        } else {
            stringResource(style.summaryRes())
        }
    val description = stringResource(R.string.splash_option_description, title, summary)
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(
            modifier =
                Modifier.fillMaxWidth()
                    .heightIn(min = dimensionResource(R.dimen.list_item_min_height))
                    .smartisanShadowBackground(
                        backgroundRes = shape.backgroundRes,
                        shadowRes = shape.shadowRes,
                        pressed = pressed,
                        selected = selected,
                        focused = focused,
                    )
                    .selectable(
                        selected = selected,
                        interactionSource = source,
                        indication = null,
                        role = Role.RadioButton,
                        onClick = smartisanClick(onClick),
                    )
                    .semantics { contentDescription = description }
                    .padding(
                        start = OptionMetrics.PreviewStartMargin,
                        end = OptionMetrics.SelectedEndMargin,
                        top = 8.dp,
                        bottom = 8.dp,
                    ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (style == SplashStyle.Custom && !customConfigured) {
                PlusPreview(onClick = onClick)
            } else {
                Image(
                    painter = rememberSmartisanDrawablePainter(style.previewRes()),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier =
                        Modifier.size(
                            width = OptionMetrics.SplashPreviewWidth,
                            height = OptionMetrics.SplashPreviewHeight,
                        ).clip(RoundedCornerShape(4.dp)),
                )
            }
            OptionText(title, summary, pressed, selected, focused, isRtl)
            SelectionMark(selected, pressed)
        }
    }
}

@Composable
private fun PlusPreview(onClick: () -> Unit) {
    Box(
        modifier =
            Modifier.size(
                width = OptionMetrics.SplashPreviewWidth,
                height = OptionMetrics.SplashPreviewHeight,
            )
                .clip(RoundedCornerShape(4.dp))
                .background(colorResource(R.color.surface_raised))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    role = Role.Button,
                    onClick = smartisanClick(onClick),
                ),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            text = "+",
            style =
                TextStyle(
                    color = colorResource(R.color.panel_action_text),
                    fontSize = smartisanTextSize(R.dimen.primary_text_size),
                    fontFamily = FontFamily.SansSerif,
                    platformStyle = PlatformTextStyle(includeFontPadding = true),
                ),
        )
    }
}

@Composable
private fun RowScope.OptionText(
    title: String,
    summary: String,
    pressed: Boolean,
    selected: Boolean,
    focused: Boolean,
    isRtl: Boolean,
) {
    Column(
        modifier =
            Modifier.weight(1f)
                .padding(
                    start = OptionMetrics.TextStartMargin,
                    end = OptionMetrics.TextEndMargin,
                )
                .clearAndSetSemantics {}
    ) {
        BasicText(
            text = title,
            modifier = Modifier.fillMaxWidth(),
            maxLines = 1,
            softWrap = false,
            style =
                TextStyle(
                    color =
                        smartisanStateColor(
                            R.color.setting_item_text_colorlist,
                            pressed = pressed,
                            selected = selected,
                            focused = focused,
                        ),
                    fontSize = smartisanTextSize(R.dimen.primary_text_size),
                    fontFamily = FontFamily.SansSerif,
                    platformStyle = PlatformTextStyle(includeFontPadding = true),
                    textDirection =
                        if (isRtl) TextDirection.ContentOrRtl else TextDirection.ContentOrLtr,
                    textAlign = if (isRtl) TextAlign.Right else TextAlign.Left,
                ),
        )
        BasicText(
            text = summary,
            modifier = Modifier.fillMaxWidth(),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            style =
                TextStyle(
                    color =
                        smartisanStateColor(
                            R.color.setting_item_summary_text_colorlist,
                            pressed = pressed,
                            selected = selected,
                            focused = focused,
                        ),
                    fontSize = smartisanTextSize(R.dimen.settings_item_tips_text_size),
                    fontFamily = FontFamily.SansSerif,
                    platformStyle = PlatformTextStyle(includeFontPadding = true),
                    textDirection =
                        if (isRtl) TextDirection.ContentOrRtl else TextDirection.ContentOrLtr,
                    textAlign = if (isRtl) TextAlign.Right else TextAlign.Left,
                ),
        )
    }
}

@Composable
private fun SelectionMark(selected: Boolean, pressed: Boolean) {
    Box(modifier = Modifier.size(OptionMetrics.SelectedSize)) {
        if (selected) {
            Image(
                painter =
                    rememberSmartisanDrawablePainter(R.drawable.selector_radio_choice, pressed = pressed),
                contentDescription = null,
                contentScale = ContentScale.Inside,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

private object OptionMetrics {
    val TipsHorizontalPadding = 18.dp
    val SectionTitleBottomPadding = 7.dp
    val HintTopPadding = 10.dp
    val IconPreviewSize = 40.dp
    val SplashPreviewWidth = 46.dp
    val SplashPreviewHeight = 64.dp
    val PreviewStartMargin = 12.dp
    val SelectedSize = 28.dp
    val SelectedEndMargin = 14.dp
    val TextStartMargin = 12.dp
    val TextEndMargin = 8.dp
}

private enum class CardShape(
    @DrawableRes val backgroundRes: Int,
    @DrawableRes val shadowRes: Int,
) {
    Top(R.drawable.group_list_item_bg_top, R.drawable.list_content_item_top_shadow),
    Middle(R.drawable.group_list_item_bg_mid, R.drawable.list_content_item_middle_shadow),
    Bottom(R.drawable.group_list_item_bg_bottom, R.drawable.list_content_item_bottom_shadow),
}

@Preview(name = "Icon & Splash · Light", widthDp = 390, heightDp = 640, locale = "zh")
@Preview(
    name = "Icon & Splash · Dark",
    widthDp = 390,
    heightDp = 640,
    locale = "zh",
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun AppIconAndSplashSettingsPagePreview() {
    AppIconAndSplashSettingsPage(
        active = true,
        selectedIcon = AppIcon.Original,
        selectedStyle = SplashStyle.Classic,
        customConfigured = false,
        onClose = {},
        onIconSelected = {},
        onStyleSelected = {},
        onCustomImagePicked = {},
    )
}
