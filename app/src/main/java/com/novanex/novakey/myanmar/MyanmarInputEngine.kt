package com.novanex.novakey.myanmar

import android.view.inputmethod.InputConnection
import com.novanex.novakey.data.models.MyanmarInputStyle

/**
 * Mode-selecting Myanmar Unicode input engine facade for NOVAKEY.
 * Routes key processing cleanly between:
 * - [MyanmarInputStyle.GBOARD_STYLE] (default, preserved existing NOVAKEY behavior)
 * - [MyanmarInputStyle.BAGAN_STYLE] (Bagan-inspired state-based pre-base & post-base behavior)
 */
class MyanmarInputEngine(
    initialStyle: MyanmarInputStyle = MyanmarInputStyle.GBOARD_STYLE
) {
    private val gboardStrategy = GboardMyanmarInputStrategy()
    private val baganStrategy = BaganMyanmarInputStrategy()

    @Volatile
    var currentStyle: MyanmarInputStyle = initialStyle
        private set

    private val activeStrategy: MyanmarInputStrategy
        get() = when (currentStyle) {
            MyanmarInputStyle.GBOARD_STYLE -> gboardStrategy
            MyanmarInputStyle.BAGAN_STYLE -> baganStrategy
        }

    fun setInputStyle(style: MyanmarInputStyle, ic: InputConnection? = null) {
        if (currentStyle != style) {
            activeStrategy.finishComposing(ic)
            currentStyle = style
        }
    }

    fun commitMyanmarText(ic: InputConnection, textToInsert: String) {
        activeStrategy.commitMyanmarText(ic, textToInsert)
    }

    fun handleBackspace(ic: InputConnection): Boolean {
        return activeStrategy.handleBackspace(ic)
    }

    fun moveCursorLeft(ic: InputConnection) {
        activeStrategy.moveCursorLeft(ic)
    }

    fun moveCursorRight(ic: InputConnection) {
        activeStrategy.moveCursorRight(ic)
    }

    fun finishComposing(ic: InputConnection?) {
        activeStrategy.finishComposing(ic)
    }

    fun onSelectionChanged(ic: InputConnection?) {
        activeStrategy.onSelectionChanged(ic)
    }

    fun hasPendingPreBase(): Boolean =
        currentStyle == MyanmarInputStyle.BAGAN_STYLE && baganStrategy.hasPendingPreBase()
}
