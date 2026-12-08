package com.frikimusic.ui

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import java.lang.ref.WeakReference

object Haptics {
    private var viewRef: WeakReference<View>? = null

    fun attach(view: View) {
        viewRef = WeakReference(view)
    }

    fun tick() {
        val view = viewRef?.get() ?: return
        view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
    }

    fun confirm() {
        val view = viewRef?.get() ?: return
        val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.CONFIRM
        } else {
            HapticFeedbackConstants.CONTEXT_CLICK
        }
        view.performHapticFeedback(constant)
    }
}
