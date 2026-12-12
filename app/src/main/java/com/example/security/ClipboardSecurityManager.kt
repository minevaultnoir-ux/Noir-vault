package com.example.security

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.PersistableBundle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ClipboardCountdownState(
    val active: Boolean = false,
    val label: String = "",
    val remainingSeconds: Int = 0
)

class ClipboardSecurityManager(private val context: Context) {
    private val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var clearJob: Job? = null

    private val _state = MutableStateFlow(ClipboardCountdownState())
    val state: StateFlow<ClipboardCountdownState> = _state.asStateFlow()

    fun copySensitive(label: String, value: String, clearAfterSeconds: Int) {
        val clip = ClipData.newPlainText(label, value).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                description.extras = PersistableBundle().apply {
                    putBoolean(
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            ClipDescription.EXTRA_IS_SENSITIVE
                        } else {
                            "android.content.extra.IS_SENSITIVE"
                        },
                        true
                    )
                }
            }
        }
        clipboard.setPrimaryClip(clip)
        clearJob?.cancel()
        if (clearAfterSeconds <= 0) {
            _state.value = ClipboardCountdownState(active = true, label = label, remainingSeconds = 0)
            return
        }
        clearJob = scope.launch {
            for (remaining in clearAfterSeconds downTo 1) {
                _state.value = ClipboardCountdownState(active = true, label = label, remainingSeconds = remaining)
                delay(1000L)
            }
            clearClipboardNow()
        }
    }

    fun copyRegular(label: String, value: String) {
        clipboard.setPrimaryClip(ClipData.newPlainText(label, value))
    }

    fun clearClipboardNow() {
        clearJob?.cancel()
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                clipboard.clearPrimaryClip()
            } else {
                clipboard.setPrimaryClip(ClipData.newPlainText("", ""))
            }
        } catch (_: Exception) {
        }
        _state.value = ClipboardCountdownState()
    }
}
