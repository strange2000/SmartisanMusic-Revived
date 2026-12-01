package com.smartisan.music.ui.settings

import android.content.res.Configuration
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.runtime.CompositionLocalProvider
import com.smartisan.music.R
import com.smartisan.music.data.settings.SplashStyle
import com.smartisan.music.ui.components.collectSmartisanPressedAsState
import com.smartisan.music.ui.components.SmartisanTitleBar
import com.smartisan.music.ui.components.SmartisanTitleBarAction
import com.smartisan.music.ui.components.rememberSmartisanDrawablePainter
import com.smartisan.music.ui.components.smartisanClick
import com.smartisan.music.ui.components.smartisanPainterBackground
import com.smartisan.music.ui.components.smartisanShadowBackground
import com.smartisan.music.ui.components.smartisanStateColor
import com.smartisan.music.ui.components.smartisanTextSize

@Composable
internal fun SplashSettingsPage(
    active: Boolean,
    selectedStyle: SplashStyle,
    customConfigured: Boolean,
    onClose: () -> Unit,
    onStyleSelected: (SplashStyle) -> Unit,
    onCustomImagePicked: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scrollState = rememberScrollState()
    Column(modifier = modifier.fillMaxSize().background(colorResource(R.color.page_background))) {
        if (active) {
            SmartisanTitleBar(
                title = stringResource(R.string.splash_settings),
                modifier = Modifier.fillMaxWidth(),
                navigationIcon =
                    SmartisanTitleBarAction(
                        iconRes = R.drawable.standard_icon_back_selector,
                        contentDescription = stringResource(R.string.back),
                        onClick = onClose,
                    ),
            )
            SplashSettingsContent(
                selectedStyle = selectedStyle,
                customConfigured = customConfigured,
                scrollState = scrollState,
                onStyleSelected = onStyleSelected,
                onCustomImagePicked = onCustomImagePicked,
                modifier = Modifier.fillMaxWidth().weight(1f),
            )
        }
    }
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

@Composable
private fun SplashSettingsContent(
    selectedStyle: SplashStyle,
    customConfigured: Boolean,
    scrollState: ScrollState,
    onStyleSelected: (SplashStyle) -> Unit,
    onCustomImagePicked: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val horizontalMargin = dimensionResource(R.dimen.list_item_left_right_margin)
    val verticalGap = dimensionResource(R.dimen.list_item_vertical_gap)
    val tipsStyle =
        TextStyle(
            color = colorResource(R.color.setting_item_summary_text_color),
            fontSize = smartisanTextSize(R.dimen.settings_item_tips_text_size),
            fontFamily = FontFamily.SansSerif,
            platformStyle = PlatformTextStyle(includeFontPadding = true),
        )
    val styles = SplashStyle.entries
    Column(
        modifier =
            modifier
                .smartisanPainterBackground(
                    painter = rememberSmartisanDrawablePainter(R.drawable.account_background)
                )
                .verticalScroll(scrollState)
    ) {
        Spacer(Modifier.height(verticalGap))
        BasicText(
            text = stringResource(R.string.splash_choose),
            style = tipsStyle.copy(fontWeight = FontWeight.Bold),
            modifier =
                Modifier.fillMaxWidth()
                    .padding(
                        horizontal = horizontalMargin + SplashSettingsMetrics.TipsHorizontalPadding
                    )
                    .padding(bottom = SplashSettingsMetrics.SectionTitleBottomPadding),
        )
        Column(
            modifier =
                Modifier.fillMaxWidth().padding(horizontal = horizontalMargin).selectableGroup()
        ) {
            styles.forEachIndexed { index, style ->
                SplashStyleRow(
                    style = style,
                    selected = style == selectedStyle,
                    shape =
                        when (index) {
                            0 -> SplashRowShape.Top
                            styles.lastIndex -> SplashRowShape.Bottom
                            else -> SplashRowShape.Middle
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
        BasicText(
            text = stringResource(R.string.splash_custom_summary),
            style = tipsStyle,
            modifier =
                Modifier.fillMaxWidth()
                    .padding(
                        horizontal = horizontalMargin + SplashSettingsMetrics.TipsHorizontalPadding
                    )
                    .padding(top = SplashSettingsMetrics.HintTopPadding),
        )
        Spacer(Modifier.height(verticalGap))
    }
}

@Composable
private fun SplashStyleRow(
    style: SplashStyle,
    selected: Boolean,
    shape: SplashRowShape,
    customConfigured: Boolean,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectSmartisanPressedAsState()
    val focused by interactionSource.collectIsFocusedAsState()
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
                        interactionSource = interactionSource,
                        indication = null,
                        role = Role.RadioButton,
                        onClick = smartisanClick(onClick),
                    )
                    .semantics { contentDescription = description }
                    .padding(
                        start = SplashSettingsMetrics.PreviewStartMargin,
                        end = SplashSettingsMetrics.SelectedEndMargin,
                    ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                painter = painterResource(style.previewRes()),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(SplashSettingsMetrics.PreviewSize),
            )
            Column(
                modifier =
                    Modifier.weight(1f)
                        .padding(
                            start = SplashSettingsMetrics.TextStartMargin,
                            end = SplashSettingsMetrics.TextEndMargin,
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
            Box(modifier = Modifier.size(SplashSettingsMetrics.SelectedSize)) {
                if (selected) {
                    Image(
                        painter =
                            rememberSmartisanDrawablePainter(
                                R.drawable.selector_radio_choice,
                                pressed = pressed,
                            ),
                        contentDescription = null,
                        contentScale = ContentScale.Inside,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }
}

private object SplashSettingsMetrics {
    val TipsHorizontalPadding = 18.dp
    val SectionTitleBottomPadding = 7.dp
    val HintTopPadding = 10.dp
    val PreviewSize = 40.dp
    val PreviewStartMargin = 12.dp
    val SelectedSize = 28.dp
    val SelectedEndMargin = 14.dp
    val TextStartMargin = 12.dp
    val TextEndMargin = 8.dp
}

private enum class SplashRowShape(
    @DrawableRes val backgroundRes: Int,
    @DrawableRes val shadowRes: Int,
) {
    Top(R.drawable.group_list_item_bg_top, R.drawable.list_content_item_top_shadow),
    Middle(R.drawable.group_list_item_bg_mid, R.drawable.list_content_item_middle_shadow),
    Bottom(R.drawable.group_list_item_bg_bottom, R.drawable.list_content_item_bottom_shadow),
}

@Preview(name = "Splash / light", widthDp = 390, heightDp = 640, locale = "zh")
@Composable
private fun SplashSettingsPagePreview() {
    SplashSettingsPage(
        active = true,
        selectedStyle = SplashStyle.Classic,
        customConfigured = false,
        onClose = {},
        onStyleSelected = {},
        onCustomImagePicked = {},
    )
}
