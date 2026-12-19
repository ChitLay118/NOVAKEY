package com.novanex.novakey

import android.content.Context
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import androidx.core.view.inputmethod.EditorInfoCompat
import androidx.test.core.app.ApplicationProvider
import com.novanex.novakey.data.models.KeyboardLanguage
import com.novanex.novakey.data.models.KeyboardSettings
import com.novanex.novakey.data.models.ToolbarItem
import com.novanex.novakey.emotes.RichContentHelper
import com.novanex.novakey.keyboard.KeyRole
import com.novanex.novakey.keyboard.KeySpec
import com.novanex.novakey.keyboard.KeyboardController
import com.novanex.novakey.keyboard.KeyboardLayer
import com.novanex.novakey.keyboard.KeyboardLayoutManager
import com.novanex.novakey.keyboard.KeyboardPanel
import com.novanex.novakey.keyboard.ShiftState
import com.novanex.novakey.keyboard.TopStripMode
import com.novanex.novakey.themes.BuiltInThemes
import com.novanex.novakey.themes.KeyboardThemeConfig
import com.novanex.novakey.typing.CalcResult
import com.novanex.novakey.typing.CalculatorEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `app name, 5-row Alpha, 4-row Numpad, and Symbols layouts initialize properly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("NOVAKEY", context.getString(R.string.app_name))
        assertEquals("com.novanex.novakey", context.packageName)

        val settings = KeyboardSettings()
        assertFalse(settings.numberRowEnabled)
        assertTrue(ToolbarItem.entries.any { it == ToolbarItem.CALCULATOR })

        val myRows = KeyboardLayoutManager.getRows(
            KeyboardLanguage.MYANMAR_STANDARD.id,
            KeyboardLayer.ALPHA,
            ShiftState.OFF,
            settings
        )
        val enRows = KeyboardLayoutManager.getRows(
            KeyboardLanguage.ENGLISH_US.id,
            KeyboardLayer.ALPHA,
            ShiftState.OFF,
            settings
        )
        assertEquals(5, myRows.size)
        assertEquals(10, myRows[0].size)
        assertEquals(KeyRole.SWITCH_NUMPAD, myRows[0][4].role)
        assertEquals(10, myRows[1].size)
        assertEquals(9, myRows[2].size)
        assertEquals(10, myRows[3].size)
        assertEquals("\u25CC\u1031", myRows[2][0].label)
        assertEquals("\u1031", myRows[2][0].commitText)

        assertEquals(5, enRows.size)
        assertEquals(10, enRows[0].size)
        assertEquals("!", enRows[0][5].shiftLabel)
        assertEquals(9, enRows[2].size)

        // Dedicated 4-row Numpad screen verification
        val numpadRows = KeyboardLayoutManager.getRows(
            KeyboardLanguage.MYANMAR_STANDARD.id,
            KeyboardLayer.NUMPAD,
            ShiftState.OFF,
            settings
        )
        assertEquals(4, numpadRows.size)
        assertEquals(listOf("(", ")", "1", "2", "3", "123"), numpadRows[0].map { it.label })
        assertEquals("{[", numpadRows[0][0].hint)
        assertEquals("}]", numpadRows[0][1].hint)
        assertEquals(KeyRole.SWITCH_ALPHA, numpadRows[0][5].role)
        assertEquals(KeyRole.SPACER, numpadRows[1][5].role)
        assertEquals("\\", numpadRows[2][0].hint)
        assertEquals(KeyRole.BACKSPACE, numpadRows[2][5].role)
        assertEquals(listOf("...", "*", "0", ".", "↵"), numpadRows[3].map { it.label })
        assertEquals(",", numpadRows[3][3].hint)

        val sym1Rows = KeyboardLayoutManager.getRows(
            KeyboardLanguage.ENGLISH_US.id,
            KeyboardLayer.SYMBOLS_1,
            ShiftState.OFF,
            settings
        )
        val sym2Rows = KeyboardLayoutManager.getRows(
            KeyboardLanguage.ENGLISH_US.id,
            KeyboardLayer.SYMBOLS_2,
            ShiftState.OFF,
            settings
        )
        assertEquals(4, sym1Rows.size)
        assertEquals(4, sym2Rows.size)
        assertEquals("ESC", sym2Rows[0][0].label)
        assertEquals(KeyRole.ARROW_LEFT, sym2Rows[1][6].role)
        assertEquals(10, KeyboardLayoutManager.getNumberStripKeys(KeyboardLanguage.ENGLISH_US.id).size)
        assertEquals(12, BuiltInThemes.all.size)
    }

    @Test
    fun `keyboard controller manages collapsible feature and number bars, numpad switching, and calculator panel`() {
        val app = ApplicationProvider.getApplicationContext<NovaKeyApplication>()
        val editText = EditText(app)
        val editorInfo = EditorInfo()
        val ic = editText.onCreateInputConnection(editorInfo)
        assertNotNull(ic)

        val controller = KeyboardController(
            context = app,
            app = app,
            inputConnectionProvider = { ic },
            editorInfoProvider = { editorInfo },
            onSwitchToNextIme = {},
            onOpenAppSettings = {}
        )
        val settings = KeyboardSettings(
            activeLanguageId = KeyboardLanguage.MYANMAR_STANDARD.id,
            enabledLanguageIds = listOf(
                KeyboardLanguage.MYANMAR_STANDARD.id,
                KeyboardLanguage.ENGLISH_US.id
            )
        )
        controller.updateSettings(settings)
        controller.onStartInput(editorInfo)

        // Top strip starts on QUICK_SYMBOLS and switches atomically between FEATURES and NUMBERS
        assertEquals(TopStripMode.QUICK_SYMBOLS, controller.state.value.topStripMode)

        controller.toggleFeatureBar()
        assertEquals(TopStripMode.FEATURES, controller.state.value.topStripMode)
        controller.toggleNumberRow()
        assertEquals(TopStripMode.NUMBERS, controller.state.value.topStripMode)
        controller.toggleFeatureBar()
        assertEquals(TopStripMode.FEATURES, controller.state.value.topStripMode)
        controller.toggleFeatureBar()
        assertEquals(TopStripMode.QUICK_SYMBOLS, controller.state.value.topStripMode)

        controller.toggleNumberRow()
        assertEquals(TopStripMode.NUMBERS, controller.state.value.topStripMode)
        controller.toggleNumberRow()
        assertEquals(TopStripMode.QUICK_SYMBOLS, controller.state.value.topStripMode)

        // Calculator panel toggle and result insertion
        controller.togglePanel(KeyboardPanel.CALCULATOR)
        assertEquals(KeyboardPanel.CALCULATOR, controller.state.value.activePanel)
        controller.insertDirectText("6000")
        assertEquals("6000", editText.text.toString())
        editText.setText("")

        // Tap dotted-circle ◌ေ key and က key from real layout -> commits "ကေ" with NO U+25CC
        val myRows = KeyboardLayoutManager.getRows(
            KeyboardLanguage.MYANMAR_STANDARD.id,
            KeyboardLayer.ALPHA,
            ShiftState.OFF,
            settings
        )
        val vowelEKey = myRows[2][0] // label = ◌ေ, commitText = \u1031
        val consonantKaKey = myRows[1][6] // က
        controller.onKeyTap(vowelEKey)
        controller.onKeyTap(consonantKaKey)
        val textAfterType = editText.text.toString()
        assertFalse(textAfterType.contains('\u25CC'))
        assertEquals("ကေ", textAfterType)

        // Backspace removes ေ first, leaving က
        controller.onKeyTap(KeySpec("bs", "⌫", role = KeyRole.BACKSPACE))
        assertEquals("က", editText.text.toString())

        // Switch to Numpad -> Symbols 1 -> Symbols 2 -> back to Alpha
        controller.onKeyTap(KeySpec("qa_numpad", "123", role = KeyRole.SWITCH_NUMPAD))
        assertEquals(KeyboardLayer.NUMPAD, controller.state.value.layer)
        controller.onKeyTap(KeySpec("num_123_back", "123", role = KeyRole.SWITCH_ALPHA))
        assertEquals(KeyboardLayer.ALPHA, controller.state.value.layer)

        // Numeric field automatically opens Numpad
        val numInfo = EditorInfo().apply { inputType = EditorInfo.TYPE_CLASS_NUMBER }
        controller.onStartInput(numInfo)
        assertEquals(KeyboardLayer.NUMPAD, controller.state.value.layer)

        // Spacebar swipe delta cycles language
        controller.cycleLanguageByDelta(1)
        assertEquals(KeyboardLanguage.ENGLISH_US.id, controller.state.value.activeLanguageId)

        // Symbols 1 -> Symbols 2 toggle
        controller.onKeyTap(KeySpec("sym", "#12", role = KeyRole.SWITCH_SYMBOLS))
        assertEquals(KeyboardLayer.SYMBOLS_1, controller.state.value.layer)
        controller.onKeyTap(KeySpec("sym2", "{}_", role = KeyRole.SWITCH_SYMBOLS_2))
        assertEquals(KeyboardLayer.SYMBOLS_2, controller.state.value.layer)

        // Password field privacy check
        val pwdInfo = EditorInfo().apply {
            inputType = EditorInfo.TYPE_CLASS_TEXT or EditorInfo.TYPE_TEXT_VARIATION_PASSWORD
        }
        controller.onStartInput(pwdInfo)
        assertTrue(controller.state.value.isPasswordField)
        assertTrue(app.clipboardHistoryManager.isSensitiveContext)
    }

    @Test
    fun `calculator engine evaluates arithmetic, parentheses, percentages, and errors accurately`() {
        assertEquals(CalcResult.Success("6000", "6,000"), CalculatorEngine.evaluateFinal("1000+2500×2"))
        assertEquals(CalcResult.Success("5", "5"), CalculatorEngine.evaluateFinal("(12+8)÷4"))
        assertEquals(CalcResult.Success("14", "14"), CalculatorEngine.evaluateFinal("2(3+4)"))
        assertEquals(CalcResult.Success("0.3", "0.3"), CalculatorEngine.evaluateFinal("0.1+0.2"))
        assertEquals(CalcResult.Success("20", "20"), CalculatorEngine.evaluateFinal("200×10%"))
        assertTrue(CalculatorEngine.evaluateFinal("5÷0") is CalcResult.Error)
        assertEquals("175", CalculatorEngine.evaluateLive("125+50+"))
        assertEquals("(12+3)", CalculatorEngine.smartAppendParenthesis("(12+3"))
    }

    @Test
    fun `rich content helper verifies editor MIME support before commitContent`() {
        val supportedInfo = EditorInfo().apply {
            EditorInfoCompat.setContentMimeTypes(this, arrayOf("image/png", "image/webp"))
        }
        val plainInfo = EditorInfo()

        assertTrue(RichContentHelper.isMimeSupported(supportedInfo, "image/png"))
        assertTrue(RichContentHelper.isMimeSupported(supportedInfo, "image/webp"))
        assertFalse(RichContentHelper.isMimeSupported(plainInfo, "image/png"))
    }

    @Test
    fun `theme JSON roundtrip preserves theme colors and properties`() {
        val myanmarTraditional = BuiltInThemes.findById("myanmar_traditional")
        val json = myanmarTraditional.toJson()
        val parsed = KeyboardThemeConfig.fromJson(json)
        assertNotNull(parsed)
        assertEquals(myanmarTraditional.name, parsed?.name)
        assertEquals(myanmarTraditional.accentColor, parsed?.accentColor)
        assertEquals(myanmarTraditional.keyBgColor, parsed?.keyBgColor)
    }
}
