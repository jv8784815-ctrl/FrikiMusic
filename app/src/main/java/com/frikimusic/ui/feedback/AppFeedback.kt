/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ui.feedback

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SnackbarVisuals
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.collectLatest

 
data class FeedbackMessage(
    val text: String,
    val actionLabel: String? = null,
    val onAction: (() -> Unit)? = null,
    val isError: Boolean = false,
)

 







object AppFeedback {
    private val _messages = MutableSharedFlow<FeedbackMessage>(
        extraBufferCapacity = 8,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    val messages: SharedFlow<FeedbackMessage> = _messages.asSharedFlow()

    fun show(
        text: String,
        actionLabel: String? = null,
        isError: Boolean = false,
        onAction: (() -> Unit)? = null,
    ) {
        _messages.tryEmit(FeedbackMessage(text, actionLabel, onAction, isError))
    }

    fun error(text: String, actionLabel: String? = null, onAction: (() -> Unit)? = null) =
        show(text, actionLabel, isError = true, onAction = onAction)
}

private class AppSnackbarVisuals(
    override val message: String,
    override val actionLabel: String?,
    override val duration: SnackbarDuration,
    val isError: Boolean,
) : SnackbarVisuals {
    override val withDismissAction: Boolean = false
}

 




@Composable
fun AppSnackbarHost(modifier: Modifier = Modifier) {
    val hostState = remember { SnackbarHostState() }
    LaunchedEffect(hostState) {
        AppFeedback.messages.collectLatest { message ->
            val result = hostState.showSnackbar(
                AppSnackbarVisuals(
                    message = message.text,
                    actionLabel = message.actionLabel,
                    duration = if (message.actionLabel != null) SnackbarDuration.Long else SnackbarDuration.Short,
                    isError = message.isError,
                )
            )
            if (result == SnackbarResult.ActionPerformed) message.onAction?.invoke()
        }
    }
    SnackbarHost(hostState = hostState, modifier = modifier.padding(horizontal = 16.dp)) { data ->
        val isError = (data.visuals as? AppSnackbarVisuals)?.isError == true
        val scheme = MaterialTheme.colorScheme
        Snackbar(
            snackbarData = data,
            shape = MaterialTheme.shapes.large,
            containerColor = if (isError) scheme.errorContainer else scheme.inverseSurface,
            contentColor = if (isError) scheme.onErrorContainer else scheme.inverseOnSurface,
            actionColor = if (isError) scheme.error else scheme.inversePrimary,
        )
    }
}
