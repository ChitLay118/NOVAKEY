package com.novanex.novakey

import android.content.Context
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.widget.EditText
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.novanex.novakey.data.local.PreferencesRepository
import com.novanex.novakey.data.models.KeyboardLanguage
import com.novanex.novakey.data.models.KeyboardSettings
import com.novanex.novakey.data.models.MyanmarInputStyle
import com.novanex.novakey.keyboard.KeyRole
import com.novanex.novakey.keyboard.KeySpec
import com.novanex.novakey.keyboard.KeyboardController
import com.novanex.novakey.keyboard.KeyboardLayer
import com.novanex.novakey.keyboard.KeyboardPanel
import com.novanex.novakey.myanmar.BaganMyanmarInputStrategy
import com.novanex.novakey.myanmar.MyanmarInputEngine
import com.novanex.novakey.ui.settings.SettingsScreen
import com.novanex.novakey.ui.theme.NovaKeyAppTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DualMyanmarInputEngineTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun createEditor(context: Context): Pair<EditText, InputConnection> {
        val editText = EditText(context)
        val editorInfo = EditorInfo()
        val ic = editText.onCreateInputConnection(editorInfo)
        assertNotNull(ic)
        return editText to ic!!
    }

    private fun typeChars(engine: MyanmarInputEngine, ic: InputConnection, vararg tokens: String) {
        tokens.forEach { engine.commitMyanmarText(ic, it) }
    }

    private fun tapKeys(controller: KeyboardController, vararg keys: String) {
        keys.forEach { text ->
            controller.onKeyTap(KeySpec(id = "k_$text", label = text, commitText = text))
        }
    }

    // -------------------------------------------------------------------------
    // 1. Gboard Style Baseline Preservation Tests (Default Mode)
    // -------------------------------------------------------------------------

    @Test
    fun `default settings and engine initialize in Gboard Style`() {
        val defaults = KeyboardSettings()
        assertEquals(MyanmarInputStyle.GBOARD_STYLE, defaults.myanmarInputStyle)

        val engine = MyanmarInputEngine()
        assertEquals(MyanmarInputStyle.GBOARD_STYLE, engine.currentStyle)
        assertFalse(engine.hasPendingPreBase())
    }

    @Test
    fun `gboard style preserves existing automatic reordering and retroactive attachment`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val engine = MyanmarInputEngine(MyanmarInputStyle.GBOARD_STYLE)

        fun runSeq(vararg seq: String): String {
            val (et, ic) = createEditor(context)
            typeChars(engine, ic, *seq)
            engine.finishComposing(ic)
            return et.text.toString()
        }

        // Visual pre-base reorders to canonical logical order
        assertEquals("\u1000\u1031", runSeq("\u1031", "\u1000")) // ေ → က => ကေ
        assertEquals("\u1000\u103C", runSeq("\u103C", "\u1000")) // ြ → က => ကြ

        // Retroactive Gboard behavior preserved: တ → ေ → န => တေန
        assertEquals("\u1010\u1031\u1014", runSeq("\u1010", "\u1031", "\u1014"))
        // တ → ြ → က → ီ → း => တြကီး
        assertEquals("\u1010\u103C\u1000\u102E\u1038", runSeq("\u1010", "\u103C", "\u1000", "\u102E", "\u1038"))
        // က → ြ => ကြ
        assertEquals("\u1000\u103C", runSeq("\u1000", "\u103C"))
        // က → ြ → က => ကြက
        assertEquals("\u1000\u103C\u1000", runSeq("\u1000", "\u103C", "\u1000"))

        // Post-base & combined sequences in Gboard Style
        assertEquals("\u1019\u103B\u102C\u1038", runSeq("\u1019", "\u103B", "\u102C", "\u1038")) // များ
        assertEquals("\u101C\u103D", runSeq("\u101C", "\u103D")) // လွ
        assertEquals("\u1000\u103B\u103D", runSeq("\u1000", "\u103B", "\u103D")) // ကျွ
        assertEquals("\u1000\u103C\u103D", runSeq("\u103C", "\u1000", "\u103D")) // ကြွ
        assertEquals("\u1000\u103C\u103D", runSeq("\u1000", "\u103C", "\u103D")) // ကြွ
        assertEquals("\u1019\u103E", runSeq("\u1019", "\u103E")) // မှ
        assertEquals("\u1019\u103E", runSeq("\u103E", "\u1019")) // ှ → မ => မှ
        assertEquals("\u101B\u103E", runSeq("\u101B", "\u103E")) // ရှ
        assertEquals("\u101B\u103E", runSeq("\u103E", "\u101B")) // ှ → ရ => ရှ
    }

    // -------------------------------------------------------------------------
    // 2. Bagan Style Core Reference Test Suite
    // -------------------------------------------------------------------------

    @Test
    fun `bagan style passes all core vowel E, medial RA, YA, WA, and HA reference rules`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val engine = MyanmarInputEngine(MyanmarInputStyle.BAGAN_STYLE)

        fun runSeq(vararg seq: String): String {
            val (et, ic) = createEditor(context)
            typeChars(engine, ic, *seq)
            engine.finishComposing(ic)
            val result = et.text.toString()
            assertFalse("No temporary anchor must remain in committed text", result.contains(BaganMyanmarInputStrategy.PENDING_ANCHOR))
            return result
        }

        // TEST A: Vowel E (U+1031) is pre-base, does not hijack preceding consonant
        // တ → ေ → န => တနေ (\u1010\u1014\u1031)
        assertEquals("\u1010\u1014\u1031", runSeq("\u1010", "\u1031", "\u1014"))

        // TEST B: Medial RA (U+103C) is pre-base, does not attach backward to completed consonant
        // တ → ြ → က → ီ → း => တကြီး (\u1010\u1000\u103C\u102E\u1038)
        assertEquals("\u1010\u1000\u103C\u102E\u1038", runSeq("\u1010", "\u103C", "\u1000", "\u102E", "\u1038"))

        // TEST C: ြ → က => ကြ (\u1000\u103C)
        assertEquals("\u1000\u103C", runSeq("\u103C", "\u1000"))

        // TEST D: က → ြ leaves က independent and ြ pending (does NOT retroactively merge into ကြ)
        run {
            val (et, ic) = createEditor(context)
            typeChars(engine, ic, "\u1000", "\u103C")
            assertTrue(engine.hasPendingPreBase())
            val liveText = et.text.toString()
            assertNotEquals("\u1000\u103C", liveText)
            assertTrue(liveText.startsWith("\u1000"))
            // Continuing with က forms ကကြ
            engine.commitMyanmarText(ic, "\u1000")
            assertFalse(engine.hasPendingPreBase())
            assertEquals("\u1000\u1000\u103C", et.text.toString())
        }

        // TEST E: Medial YA (U+103B) is strictly post-base
        assertEquals("\u1019\u103B\u102C\u1038", runSeq("\u1019", "\u103B", "\u102C", "\u1038")) // များ

        // TEST F: Medial WA (U+103D) and Medial RA + WA
        assertEquals("\u101C\u103D", runSeq("\u101C", "\u103D")) // လွ
        assertEquals("\u1000\u103B\u103D", runSeq("\u1000", "\u103B", "\u103D")) // ကျွ
        assertEquals("\u1000\u103C\u103D", runSeq("\u103C", "\u1000", "\u103D")) // ြ → က → ွ => ကြွ
        assertEquals("\u1000\u103C\u103D", runSeq("\u1000", "\u103C", "\u103D")) // က → ြ → ွ => ကြွ

        // TEST G: Medial HA (U+103E) is strictly post-base
        assertEquals("\u1019\u103E", runSeq("\u1019", "\u103E")) // မ → ှ => မှ
        assertEquals("\u101B\u103E", runSeq("\u101B", "\u103E")) // ရ → ှ => ရှ

        // Post-base constraint checks: typing ှ or ျ BEFORE a consonant must NOT reorder into post-base cluster
        assertNotEquals("\u1019\u103E", runSeq("\u103E", "\u1019")) // ှ → မ != မှ
        assertNotEquals("\u1000\u103B\u103D", runSeq("\u103B", "\u1000", "\u103D")) // ျ → က → ွ != ကျွ
    }

    // -------------------------------------------------------------------------
    // 3. Bagan Style Complex Syllables, Kinzi, Backspace & Cursor Editing
    // -------------------------------------------------------------------------

    @Test
    fun `bagan style handles combined pre-base marks, stacked consonants, kinzi, and continuous words`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val engine = MyanmarInputEngine(MyanmarInputStyle.BAGAN_STYLE)

        fun runSeq(vararg seq: String): String {
            val (et, ic) = createEditor(context)
            typeChars(engine, ic, *seq)
            engine.finishComposing(ic)
            return et.text.toString()
        }

        // ကြောင်း: ေ → ြ → က → ာ → င → ် → း
        assertEquals(
            "ကြောင်း",
            runSeq("\u1031", "\u103C", "\u1000", "\u102C", "\u1004", "\u103A", "\u1038")
        )
        // မြေ: ြ → ေ → မ
        assertEquals("မြေ", runSeq("\u103C", "\u1031", "\u1019"))
        // မွေး: ေ → မ → ွ → း
        assertEquals("မွေး", runSeq("\u1031", "\u1019", "\u103D", "\u1038"))
        // ရွှေ: ေ → ရ → ွ → ှ
        assertEquals("ရွှေ", runSeq("\u1031", "\u101B", "\u103D", "\u103E"))

        // Kinzi & stacked consonants: မင်္ဂလာ
        assertEquals(
            "မင်္ဂလာ",
            runSeq("\u1019", "\u1004", "\u103A", "\u1039", "\u1002", "\u101C", "\u102C")
        )
        // Kinzi shortcut before consonant when ေ is pending: မ → ေ → င်္ → ဂ => မင်္ဂေ
        assertEquals(
            "\u1019\u1004\u103A\u1039\u1002\u1031",
            runSeq("\u1019", "\u1031", "\u1004\u103A\u1039", "\u1002")
        )
        // Stacked with pre-base vowel E: သ → န → ္ → ေ → ဓ => သန္ဓေ
        assertEquals(
            "သန္ဓေ",
            runSeq("\u101E", "\u1014", "\u1039", "\u1031", "\u1013")
        )

        // Multi-syllable sentence with space and Myanmar punctuation:
        // "နေကောင်းလား။" via Bagan key order: ေ န ေ က ာ င ် း လ ာ း ။
        assertEquals(
            "နေကောင်းလား။",
            runSeq("\u1031", "\u1014", "\u1031", "\u1000", "\u102C", "\u1004", "\u103A", "\u1038", "\u101C", "\u102C", "\u1038", "\u104B")
        )
    }

    @Test
    fun `bagan style backspace cleans pending composing marks and committed syllables properly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val engine = MyanmarInputEngine(MyanmarInputStyle.BAGAN_STYLE)
        val (et, ic) = createEditor(context)

        // Case 1: တ → ေ → Backspace => "တ" (no stray ZWSP)
        typeChars(engine, ic, "\u1010", "\u1031")
        assertTrue(engine.hasPendingPreBase())
        assertTrue(engine.handleBackspace(ic))
        assertFalse(engine.hasPendingPreBase())
        assertEquals("\u1010", et.text.toString())

        // Case 2: က → ြ → Backspace => "က"
        et.setText("")
        typeChars(engine, ic, "\u1000", "\u103C")
        assertTrue(engine.hasPendingPreBase())
        assertTrue(engine.handleBackspace(ic))
        assertFalse(engine.hasPendingPreBase())
        assertEquals("\u1000", et.text.toString())

        // Case 3: ြ → ေ → Backspace => removes ေ first, keeps ြ pending -> Backspace again => ""
        et.setText("")
        typeChars(engine, ic, "\u103C", "\u1031")
        assertTrue(engine.hasPendingPreBase())
        assertTrue(engine.handleBackspace(ic))
        assertTrue(engine.hasPendingPreBase())
        assertTrue(engine.handleBackspace(ic))
        assertFalse(engine.hasPendingPreBase())
        assertEquals("", et.text.toString())

        // Case 4: Full committed word တကြီး step-by-step deletion down to empty
        typeChars(engine, ic, "\u1010", "\u103C", "\u1000", "\u102E", "\u1038")
        assertEquals("\u1010\u1000\u103C\u102E\u1038", et.text.toString())
        repeat(5) { assertTrue(engine.handleBackspace(ic)) }
        assertEquals("", et.text.toString())
    }

    @Test
    fun `bagan style handles cursor movement, mid-word editing, and selection changes safely`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val engine = MyanmarInputEngine(MyanmarInputStyle.BAGAN_STYLE)
        val (et, ic) = createEditor(context)

        // Start with "တပါ", move cursor between တ and ပါ, then insert ြ → က => "တကြပါ"
        et.setText("\u1010\u1015\u102B")
        et.setSelection(1)
        engine.onSelectionChanged(ic)
        typeChars(engine, ic, "\u103C", "\u1000")
        assertEquals("\u1010\u1000\u103C\u1015\u102B", et.text.toString())

        // Pending ေ followed by cursor movement finalizes cleanly and moves cursor safely
        et.setText("")
        typeChars(engine, ic, "\u1010", "\u1031")
        engine.moveCursorLeft(ic)
        assertFalse(engine.hasPendingPreBase())
        assertFalse(et.text.toString().contains(BaganMyanmarInputStrategy.PENDING_ANCHOR))

        // Arrow navigation left/right across committed clusters
        et.setText("တကြီး")
        et.setSelection(et.text.length)
        engine.moveCursorLeft(ic)
        assertTrue(et.selectionStart < et.text.length)
        engine.moveCursorRight(ic)
        assertEquals(et.text.length, et.selectionStart)
    }

    // -------------------------------------------------------------------------
    // 4. KeyboardController End-to-End Integration & Mode Switching Tests
    // -------------------------------------------------------------------------

    @Test
    fun `keyboard controller switches smoothly between Gboard Style and Bagan Style without regressions`() {
        val app = ApplicationProvider.getApplicationContext<NovaKeyApplication>()
        val (et, ic) = createEditor(app)
        val editorInfo = EditorInfo()

        val controller = KeyboardController(
            context = app,
            app = app,
            inputConnectionProvider = { ic },
            editorInfoProvider = { editorInfo },
            onSwitchToNextIme = {},
            onOpenAppSettings = {}
        )

        val baseSettings = KeyboardSettings(
            activeLanguageId = KeyboardLanguage.MYANMAR_STANDARD.id,
            enabledLanguageIds = listOf(
                KeyboardLanguage.MYANMAR_STANDARD.id,
                KeyboardLanguage.ENGLISH_US.id
            ),
            myanmarInputStyle = MyanmarInputStyle.GBOARD_STYLE
        )
        controller.updateSettings(baseSettings)
        controller.onStartInput(editorInfo)

        // 1) Gboard Style active: တ → ေ → န => တေန
        tapKeys(controller, "\u1010", "\u1031", "\u1014")
        assertEquals("\u1010\u1031\u1014", et.text.toString())

        // 2) Switch to Bagan Style via settings update
        et.setText("")
        controller.updateSettings(baseSettings.copy(myanmarInputStyle = MyanmarInputStyle.BAGAN_STYLE))
        tapKeys(controller, "\u1010", "\u1031", "\u1014")
        assertEquals("\u1010\u1014\u1031", et.text.toString()) // တနေ

        // 3) Pending pre-base mark safely finishes if user switches back to Gboard mid-word
        et.setText("")
        tapKeys(controller, "\u1000", "\u103C")
        assertTrue(app.myanmarInputEngine.hasPendingPreBase())
        controller.updateSettings(baseSettings.copy(myanmarInputStyle = MyanmarInputStyle.GBOARD_STYLE))
        assertFalse(app.myanmarInputEngine.hasPendingPreBase())
        assertFalse(et.text.toString().contains(BaganMyanmarInputStrategy.PENDING_ANCHOR))

        // Gboard mode now works immediately again
        et.setText("")
        tapKeys(controller, "\u1010", "\u103C", "\u1000")
        assertEquals("\u1010\u103C\u1000", et.text.toString())

        // 4) Switch back to Bagan Style and test English + Numpad + Space/Enter still work cleanly
        controller.updateSettings(baseSettings.copy(myanmarInputStyle = MyanmarInputStyle.BAGAN_STYLE))
        et.setText("")
        tapKeys(controller, "\u1010", "\u103C", "\u1000", "\u102E", "\u1038")
        controller.onKeyTap(KeySpec("space", "Space", role = KeyRole.SPACE))
        controller.cycleLanguage()
        assertEquals(KeyboardLanguage.ENGLISH_US.id, controller.state.value.activeLanguageId)
        tapKeys(controller, "O", "K")
        assertEquals("\u1010\u1000\u103C\u102E\u1038 OK", et.text.toString())

        // Switch to numpad and back works
        controller.switchToNumpad()
        assertEquals(KeyboardLayer.NUMPAD, controller.state.value.layer)
        controller.togglePanel(KeyboardPanel.CALCULATOR)
        assertEquals(KeyboardPanel.CALCULATOR, controller.state.value.activePanel)
    }

    // -------------------------------------------------------------------------
    // 5. Settings Persistence & Compose Settings UI Tests
    // -------------------------------------------------------------------------

    @Test
    fun `preferences repository persists selected myanmar input style across new instances`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo1 = PreferencesRepository(context)

        // Default is Gboard Style
        val initial = repo1.settingsFlow.first()
        assertEquals(MyanmarInputStyle.GBOARD_STYLE, initial.myanmarInputStyle)

        // Persist Bagan Style along with custom setting value to verify others remain untouched
        repo1.updateSettings {
            it.copy(
                myanmarInputStyle = MyanmarInputStyle.BAGAN_STYLE,
                activeThemeId = "aurora_violet",
                numberRowEnabled = true
            )
        }

        // Simulate fresh repository instance / app restart reading from same DataStore file
        val repo2 = PreferencesRepository(context)
        val reloaded = repo2.settingsFlow.first()
        assertEquals(MyanmarInputStyle.BAGAN_STYLE, reloaded.myanmarInputStyle)
        assertEquals("aurora_violet", reloaded.activeThemeId)
        assertTrue(reloaded.numberRowEnabled)

        // Reset back to default so test execution remains clean
        repo2.updateSettings { it.copy(myanmarInputStyle = MyanmarInputStyle.GBOARD_STYLE) }
        assertEquals(MyanmarInputStyle.GBOARD_STYLE, repo2.settingsFlow.first().myanmarInputStyle)
    }

    @Test
    fun `settings screen displays myanmar input style selector and switches selection cleanly`() {
        var currentSettings = KeyboardSettings()

        composeRule.setContent {
            val state = androidx.compose.runtime.remember {
                androidx.compose.runtime.mutableStateOf(currentSettings)
            }
            NovaKeyAppTheme {
                SettingsScreen(
                    settings = state.value,
                    onUpdateSettings = { transform ->
                        val updated = transform(state.value)
                        state.value = updated
                        currentSettings = updated
                    },
                    onMoveToolbarItem = { _, _ -> },
                    onOpenPrivacy = {},
                    onOpenAbout = {}
                )
            }
        }

        composeRule.onNodeWithTag("myanmar_style_gboard").performScrollTo()
        composeRule.onNodeWithText("Myanmar Input Style").assertExists()
        composeRule.onNodeWithText("Gboard Style").assertExists()
        composeRule.onNodeWithText("Bagan Style").assertExists()
        composeRule.onNodeWithTag("myanmar_style_gboard").assertIsSelected()
        composeRule.onNodeWithTag("myanmar_style_bagan").assertIsNotSelected()

        composeRule.onNodeWithTag("myanmar_style_bagan").performClick()
        composeRule.waitForIdle()

        assertEquals(MyanmarInputStyle.BAGAN_STYLE, currentSettings.myanmarInputStyle)
        composeRule.onNodeWithTag("myanmar_style_bagan").assertIsSelected()
        composeRule.onNodeWithTag("myanmar_style_gboard").assertIsNotSelected()
    }
}
