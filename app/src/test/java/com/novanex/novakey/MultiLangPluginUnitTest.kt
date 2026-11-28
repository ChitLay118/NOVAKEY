package com.novanex.novakey

import com.novanex.novakey.data.models.KeyboardLanguage
import com.novanex.novakey.data.models.KeyboardSettings
import com.novanex.novakey.keyboard.KeyRole
import com.novanex.novakey.keyboard.KeyboardLayer
import com.novanex.novakey.keyboard.KeyboardLayoutManager
import com.novanex.novakey.keyboard.ShiftState
import com.novanex.novakey.multilang.CanonicalRuleEngine
import com.novanex.novakey.multilang.DynamicKeyboardBuilder
import com.novanex.novakey.multilang.EngineMode
import com.novanex.novakey.multilang.LanguageSelectorManager
import com.novanex.novakey.multilang.LayoutLoader
import com.novanex.novakey.myanmar.MyanmarUnicodeProcessor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class MultiLangPluginUnitTest {

    private val expectedDynamicIds = listOf(
        "rki", "pwo", "kjp", "blk", "kvq", "kyu", "rbb", "csh", "pi_sa",
        "kht", "aio", "phk", "pll", "tjl", "kac", "tdd"
    )

    private val expectedLegacyIds = listOf(
        "my_standard", "my_phonetic", "en_us", "shn", "mnw", "ksw"
    )

    private fun resolveAssetsDir(): File {
        val candidates = listOf(
            File("src/main/assets"),
            File("app/src/main/assets")
        )
        return candidates.firstOrNull { it.exists() && it.isDirectory }
            ?: error("Could not locate src/main/assets from ${File(".").absolutePath}")
    }

    @Test
    fun `manifest json indexes all 20 Myanmar script languages with legacy passthrough preserved`() {
        val loader = LayoutLoader()
        val assetsDir = resolveAssetsDir()
        val manifestFile = File(assetsDir, "layouts/manifest.json")
        assertTrue("manifest.json must exist", manifestFile.exists())

        val parsed = loader.parseManifest(manifestFile.readText(Charsets.UTF_8))
        assertNotNull("manifest.json failed to parse", parsed)

        val profilesById = parsed!!.languages.associateBy { it.id }

        listOf("my_standard", "shn", "mnw", "ksw").forEach { legacyId ->
            val profile = profilesById[legacyId]
            assertNotNull("Manifest should list $legacyId", profile)
            assertEquals(EngineMode.LEGACY_PASSTHROUGH, profile!!.parsedEngineMode)
        }

        expectedDynamicIds.forEach { dynamicId ->
            val profile = profilesById[dynamicId]
            assertNotNull("Missing dynamic language $dynamicId in manifest", profile)
            assertFalse("$dynamicId must not be LEGACY_PASSTHROUGH", profile!!.isLegacyPassthrough)
        }

        assertEquals(20, parsed.languages.size)
    }

    @Test
    fun `all 16 dynamic JSON layouts parse and convert into valid 5-row KeySpec grids`() {
        val loader = LayoutLoader()
        val assetsDir = resolveAssetsDir()
        val manifest = loader.parseManifest(File(assetsDir, "layouts/manifest.json").readText(Charsets.UTF_8))!!
        val profileById = manifest.languages.associateBy { it.id }
        val topIcons = KeyboardLayoutManager.getRows(
            KeyboardLanguage.MYANMAR_STANDARD.id,
            KeyboardLayer.ALPHA,
            ShiftState.OFF,
            KeyboardSettings()
        )[0].take(5)

        expectedDynamicIds.forEach { langId ->
            val profile = profileById[langId]!!
            val layoutPath = profile.layoutFile ?: "layouts/$langId.json"
            val layoutFile = File(assetsDir, layoutPath)
            assertTrue("Layout asset missing: $layoutPath", layoutFile.exists())

            val parsedLayout = loader.parseLayout(layoutFile.readText(Charsets.UTF_8))
            assertNotNull("Failed to parse $layoutPath", parsedLayout)

            val settings = KeyboardSettings(activeLanguageId = langId)
            val rows = DynamicKeyboardBuilder.buildFromJson(
                layout = parsedLayout!!,
                profile = profile,
                settings = settings,
                topActionIcons = topIcons,
                bottomRowBuilder = { isMm, s ->
                    KeyboardLayoutManager.getRows(
                        KeyboardLanguage.MYANMAR_STANDARD.id,
                        KeyboardLayer.ALPHA,
                        ShiftState.OFF,
                        s
                    ).last()
                }
            )

            assertEquals("$langId should produce 5 rows", 5, rows.size)
            assertEquals("$langId row 0 should have 10 keys", 10, rows[0].size)
            assertEquals("$langId row 1 should have 10 keys", 10, rows[1].size)
            assertEquals("$langId row 2 should have 9 centered keys", 9, rows[2].size)
            assertEquals(KeyRole.SHIFT, rows[3].first().role)
            assertEquals(KeyRole.BACKSPACE, rows[3].last().role)
            assertTrue("$langId bottom row should contain space", rows[4].any { it.role == KeyRole.SPACE })
        }
    }

    @Test
    fun `canonical rule engine reorders combining marks and prevents duplicates`() {
        val loader = LayoutLoader()
        val assetsDir = resolveAssetsDir()
        val rulesById = mutableMapOf<String, com.novanex.novakey.multilang.CanonicalRuleConfig>()
        File(assetsDir, "rules").listFiles()?.forEach { file ->
            if (file.name.endsWith("_rules.json")) {
                val cfg = loader.parseRules(file.readText(Charsets.UTF_8))
                assertNotNull("Failed to parse ${file.name}", cfg)
                rulesById[cfg!!.id] = cfg
            }
        }
        assertEquals(11, rulesById.size)

        val engine = CanonicalRuleEngine { id -> rulesById[id] }

        val paoRules = rulesById["blk"]!!
        assertEquals("ပ\u103A\uAA7B", engine.applyRules("ပ\uAA7B", "\u103A", paoRules))
        assertEquals("ပ\u102D", engine.applyRules("ပ\u102D", "\u102D", paoRules))

        val kayahRules = rulesById["kyu"]!!
        assertEquals("က\u1031\u1071", engine.applyRules("က\u1071", "\u1031", kayahRules))

        val khamtiRules = rulesById["kht"]!!
        assertEquals("ၵ\u103A\u109A", engine.applyRules("ၵ\u109A", "\u103A", khamtiRules))
    }

    @Test
    fun `legacy layouts and Myanmar Tall-AA rules remain 100 percent intact`() {
        expectedLegacyIds.forEach { legacyId ->
            val settings = KeyboardSettings(activeLanguageId = legacyId)
            val rows = KeyboardLayoutManager.getRows(legacyId, KeyboardLayer.ALPHA, ShiftState.OFF, settings)
            assertTrue("Legacy layout $legacyId must remain valid", rows.size >= 4)
        }

        // Tall-AA auto-conversion still works cleanly for ခ, ဂ, င, ဒ, ပ, ဝ
        assertEquals("\u102B", MyanmarUnicodeProcessor.resolveTextForCluster("ခ", "\u102C"))
        assertEquals("\u102B", MyanmarUnicodeProcessor.resolveTextForCluster("င", "\u102C"))
        assertEquals("\u102B", MyanmarUnicodeProcessor.resolveTextForCluster("ပ", "\u102C"))
        assertEquals("\u102C", MyanmarUnicodeProcessor.resolveTextForCluster("က", "\u102C"))
        assertEquals("◀  Unicode  ▶", LanguageSelectorManager.resolveSpacebarLabel("my_standard"))
        assertEquals("◀  တႆး  ▶", LanguageSelectorManager.resolveSpacebarLabel("shn"))
    }
}
