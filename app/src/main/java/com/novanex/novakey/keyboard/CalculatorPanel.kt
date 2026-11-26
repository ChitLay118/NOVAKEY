package com.novanex.novakey.keyboard

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novanex.novakey.ui.theme.JetBrainsMonoFontFamily
import com.novanex.novakey.NovaKeyApplication
import com.novanex.novakey.themes.KeyboardThemeConfig
import com.novanex.novakey.typing.CalcResult
import com.novanex.novakey.typing.CalculatorEngine

/**
 * Full-featured offline in-keyboard Calculator panel.
 * Allows instant calculation and one-tap insertion of the result or full equation into any app.
 */
@Composable
fun CalculatorPanel(
    theme: KeyboardThemeConfig,
    app: NovaKeyApplication,
    controller: KeyboardController
) {
    var expression by remember { mutableStateOf("") }
    var lastEquation by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val livePreview = remember(expression) { CalculatorEngine.evaluateLive(expression) }
    val activeResult = remember(expression, livePreview) {
        when {
            livePreview != null -> livePreview
            expression.isNotEmpty() -> (CalculatorEngine.evaluateFinal(expression) as? CalcResult.Success)?.rawValue
            else -> null
        }
    }

    fun appendToken(token: String) {
        errorMessage = null
        val ops = setOf("+", "-", "×", "÷")
        if (token in ops) {
            if (expression.isEmpty()) {
                if (token == "-") expression = "-"
                return
            }
            if (expression.last().toString() in ops) {
                expression = expression.dropLast(1) + token
                return
            }
        }
        expression += token
    }

    fun evaluateNow() {
        if (expression.isBlank()) return
        when (val res = CalculatorEngine.evaluateFinal(expression)) {
            is CalcResult.Success -> {
                lastEquation = "$expression = ${res.rawValue}"
                expression = res.rawValue
                errorMessage = null
            }
            is CalcResult.Error -> {
                errorMessage = res.message.ifBlank { "Invalid" }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("calculator_panel"),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // Top display & one-tap insert bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(theme.specialKeyBg())
                .border(0.8.dp, theme.border(), RoundedCornerShape(10.dp))
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { controller.togglePanel(KeyboardPanel.KEYS) },
                modifier = Modifier.size(34.dp).testTag("calc_back_btn")
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back to keys",
                    tint = theme.keyText(),
                    modifier = Modifier.size(18.dp)
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 4.dp),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = expression.ifEmpty { "0" },
                    color = theme.keyText(),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    modifier = Modifier.testTag("calc_display_expr")
                )
                val subtitle = when {
                    errorMessage != null -> errorMessage!!
                    livePreview != null -> "= ${CalculatorEngine.addGroupingCommas(livePreview)}"
                    lastEquation.isNotEmpty() -> lastEquation
                    else -> "NOVAKEY Calculator"
                }
                Text(
                    text = subtitle,
                    color = if (errorMessage != null) Color(0xFFF87171) else theme.accent(),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (activeResult != null) {
                IconButton(
                    onClick = { app.clipboardHistoryManager.copyToSystemClipboard(activeResult) },
                    modifier = Modifier.size(30.dp).testTag("calc_copy_btn")
                ) {
                    Icon(
                        Icons.Default.ContentCopy,
                        contentDescription = "Copy result",
                        tint = theme.specialKeyText(),
                        modifier = Modifier.size(15.dp)
                    )
                }

                if (expression.any { it in charArrayOf('+', '-', '×', '÷', '%') } && livePreview != null) {
                    Surface(
                        color = theme.keyBg(),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .padding(end = 4.dp)
                            .clickable {
                                controller.insertDirectText("$expression = $livePreview")
                            }
                            .testTag("calc_insert_eq_btn")
                    ) {
                        Text(
                            text = "a=b",
                            color = theme.keyText(),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 6.dp)
                        )
                    }
                }

                Surface(
                    color = theme.accent(),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .padding(end = 2.dp)
                        .clickable {
                            controller.insertDirectText(activeResult)
                        }
                        .testTag("calc_insert_btn")
                ) {
                    Text(
                        text = "Insert",
                        color = theme.popupText(),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // 4x5 Calculator Keypad Grid
        val rows = listOf(
            listOf("7", "8", "9", "÷", "⌫"),
            listOf("4", "5", "6", "×", "AC"),
            listOf("1", "2", "3", "-", "()"),
            listOf("0", ".", "%", "+", "=")
        )

        Column(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            rows.forEach { row ->
                Row(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    row.forEach { key ->
                        val isEqual = key == "="
                        val isAction = key in setOf("÷", "×", "-", "+", "⌫", "AC", "()", "%")
                        val bg = when {
                            isEqual -> theme.accent()
                            isAction -> theme.specialKeyBg()
                            else -> theme.keyBg()
                        }
                        val fg = when {
                            isEqual -> theme.popupText()
                            key in setOf("÷", "×", "-", "+") -> theme.accent()
                            key == "AC" -> Color(0xFFF87171)
                            isAction -> theme.specialKeyText()
                            else -> theme.keyText()
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .clip(RoundedCornerShape(8.dp))
                                .background(bg)
                                .border(0.6.dp, theme.border(), RoundedCornerShape(8.dp))
                                .clickable {
                                    when (key) {
                                        "AC" -> {
                                            expression = ""
                                            lastEquation = ""
                                            errorMessage = null
                                        }
                                        "⌫" -> {
                                            errorMessage = null
                                            if (expression.isNotEmpty()) {
                                                expression = expression.dropLast(1)
                                            }
                                        }
                                        "()" -> {
                                            errorMessage = null
                                            expression = CalculatorEngine.smartAppendParenthesis(expression)
                                        }
                                        "=" -> evaluateNow()
                                        else -> appendToken(key)
                                    }
                                }
                                .testTag("calc_key_$key"),
                            contentAlignment = Alignment.Center
                        ) {
                            if (key == "⌫") {
                                Icon(
                                    Icons.AutoMirrored.Filled.Backspace,
                                    contentDescription = "Delete",
                                    tint = fg,
                                    modifier = Modifier.size(18.dp)
                                )
                            } else {
                                Text(
                                    text = key,
                                    color = fg,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = if (key == "AC" || key == "()") 14.sp else 18.sp,
                                    fontWeight = if (isEqual || isAction) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
