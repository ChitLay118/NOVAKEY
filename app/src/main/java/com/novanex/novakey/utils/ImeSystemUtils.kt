package com.novanex.novakey.utils

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import com.novanex.novakey.keyboard.NovaKeyInputMethodService

data class ImeStatus(
    val isEnabled: Boolean,
    val isSelectedAsDefault: Boolean
)

object ImeSystemUtils {
    fun getImeStatus(context: Context): ImeStatus {
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            ?: return ImeStatus(isEnabled = false, isSelectedAsDefault = false)

        val expectedComponent = ComponentName(context, NovaKeyInputMethodService::class.java)
        val expectedFlattened = expectedComponent.flattenToShortString()
        val expectedFull = expectedComponent.flattenToString()

        val enabled = imm.enabledInputMethodList.any { info ->
            info.packageName == context.packageName ||
                info.id == expectedFlattened ||
                info.id == expectedFull
        }

        val isDefaultByImm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            runCatching {
                val currentInfo = imm.currentInputMethodInfo
                currentInfo != null && (
                    currentInfo.packageName == context.packageName ||
                        currentInfo.id == expectedFlattened ||
                        currentInfo.id == expectedFull
                    )
            }.getOrDefault(false)
        } else {
            false
        }

        val currentDefault = runCatching {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
        }.getOrNull().orEmpty()

        val isDefaultBySettings = currentDefault.contains(context.packageName) ||
            currentDefault == expectedFlattened ||
            currentDefault == expectedFull

        return ImeStatus(isEnabled = enabled, isSelectedAsDefault = isDefaultByImm || isDefaultBySettings)
    }

    fun openEnableKeyboardSettings(context: Context) {
        val intent = Intent(Settings.ACTION_INPUT_METHOD_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun showKeyboardPicker(context: Context) {
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.showInputMethodPicker()
    }
}
