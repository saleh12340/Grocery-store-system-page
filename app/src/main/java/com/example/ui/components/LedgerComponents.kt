package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.BorderSlate
import com.example.ui.theme.LedgerLine
import com.example.ui.theme.LedgerLineSubtle
import com.example.ui.theme.NumericFontFamily
import com.example.ui.theme.PaperBackground
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.TableHeaderBg
import com.example.ui.theme.TableHeaderFg
import com.example.ui.theme.TextMain
import com.example.ui.theme.TextMuted
import com.example.util.Formatters

/** Applies the subtle ruled-notebook horizontal lines across the scrollable content region. */
fun Modifier.ruledPaperBackground(): Modifier = this
    .background(PaperBackground)
    .drawBehind {
        val spacingPx = 28.dp.toPx()
        var y = spacingPx
        while (y < size.height) {
            drawLine(
                color = LedgerLineSubtle,
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 1.dp.toPx()
            )
            y += spacingPx
        }
    }

/** Displays numbers in strict LTR English tabular font (Inter) regardless of RTL app direction. */
@Composable
fun NumText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = TextMain,
    fontSize: TextUnit = 13.sp,
    fontWeight: FontWeight = FontWeight.Normal,
    textAlign: TextAlign = TextAlign.Start,
    maxLines: Int = 1
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Text(
            text = Formatters.toEnDigits(text),
            modifier = modifier,
            color = color,
            fontSize = fontSize,
            fontWeight = fontWeight,
            fontFamily = NumericFontFamily,
            textAlign = textAlign,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
            style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum")
        )
    }
}

/** Compact ledger-styled text input (always >= 48dp touch height for accessible fast entry on mobile). */
@Composable
fun LedgerField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String = "",
    modifier: Modifier = Modifier,
    isNumeric: Boolean = false,
    singleLine: Boolean = true,
    maxLines: Int = if (singleLine) 1 else 4,
    textColor: Color = TextMain,
    fontWeight: FontWeight = FontWeight.Normal,
    textAlign: TextAlign = if (isNumeric) TextAlign.Center else TextAlign.Start,
    keyboardOptions: KeyboardOptions = if (isNumeric) {
        KeyboardOptions(keyboardType = KeyboardType.Decimal)
    } else KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    minHeightDp: Int = 40
) {
    val layoutDir = if (isNumeric) LayoutDirection.Ltr else LayoutDirection.Rtl
    CompositionLocalProvider(LocalLayoutDirection provides layoutDir) {
        BasicTextField(
            value = value,
            onValueChange = { raw ->
                onValueChange(if (isNumeric) Formatters.toEnDigits(raw) else raw)
            },
            modifier = modifier
                .fillMaxWidth()
                .heightIn(min = minHeightDp.dp)
                .background(SurfaceWhite, RoundedCornerShape(5.dp))
                .border(1.dp, BorderSlate, RoundedCornerShape(5.dp))
                .padding(horizontal = 8.dp, vertical = 7.dp),
            singleLine = singleLine,
            maxLines = maxLines,
            textStyle = LocalTextStyle.current.copy(
                fontFamily = if (isNumeric) NumericFontFamily else AmiriFontFamily,
                fontSize = 13.5.sp,
                color = textColor,
                fontWeight = fontWeight,
                textAlign = textAlign,
                fontFeatureSettings = if (isNumeric) "tnum" else null
            ),
            cursorBrush = SolidColor(PrimaryBlue),
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            decorationBox = { inner ->
                Box(
                    contentAlignment = if (isNumeric && textAlign == TextAlign.Center) {
                        Alignment.Center
                    } else Alignment.CenterStart
                ) {
                    if (value.isEmpty() && placeholder.isNotEmpty()) {
                        Text(
                            text = placeholder,
                            color = TextMuted,
                            fontSize = 12.5.sp,
                            fontFamily = AmiriFontFamily,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    inner()
                }
            }
        )
    }
}

/** Compact ledger table header bar. */
@Composable
fun LedgerHeaderRow(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(TableHeaderBg)
            .border(1.dp, LedgerLine)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        content = content
    )
}

@Composable
fun LedgerHeaderCell(
    text: String,
    modifier: Modifier = Modifier,
    textAlign: TextAlign = TextAlign.Start
) {
    Text(
        text = text,
        modifier = modifier,
        color = TableHeaderFg,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        fontFamily = AmiriFontFamily,
        textAlign = textAlign,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
fun PosActionButton(
    text: String,
    containerColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentColor: Color = Color.White,
    icon: (@Composable () -> Unit)? = null
) {
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        enabled = enabled,
        shape = RoundedCornerShape(6.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContainerColor = containerColor.copy(alpha = 0.45f),
            disabledContentColor = contentColor.copy(alpha = 0.7f)
        ),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp)
    ) {
        if (icon != null) {
            icon()
            androidx.compose.foundation.layout.Spacer(Modifier.padding(horizontal = 2.dp))
        }
        Text(
            text = text,
            fontFamily = AmiriFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun PosOutlineButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    textColor: Color = TextMain,
    borderColor: Color = BorderSlate,
    icon: (@Composable () -> Unit)? = null
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        enabled = enabled,
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, borderColor),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = SurfaceWhite,
            contentColor = textColor
        ),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
    ) {
        if (icon != null) {
            icon()
            androidx.compose.foundation.layout.Spacer(Modifier.padding(horizontal = 2.dp))
        }
        Text(
            text = text,
            fontFamily = AmiriFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
