package com.pebble.player.ui

import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Shown immediately after a crash (or on next launch): displays the error report with no buttons and exits on remote OK. */
@Composable
fun CrashScreen(report: String, onExit: () -> Unit) {
    val ctx = LocalContext.current
    val tv = isAndroidTv(ctx)
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    val focusReq = remember { FocusRequester() }
    var readyForExit by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        runCatching { focusReq.requestFocus() }
        // Ignore a held OK key from the moment the crash occurred.
        delay(350)
        readyForExit = true
        runCatching { focusReq.requestFocus() }
    }

    BackHandler(enabled = readyForExit) { onExit() }

    MaterialTheme {
        Surface(
            Modifier
                .fillMaxSize()
                .focusRequester(focusReq)
                .focusable()
                .onPreviewKeyEvent { ev ->
                    val native = ev.nativeKeyEvent
                    if (native.action != KeyEvent.ACTION_DOWN) return@onPreviewKeyEvent false
                    when (native.keyCode) {
                        KeyEvent.KEYCODE_DPAD_CENTER,
                        KeyEvent.KEYCODE_ENTER -> {
                            if (readyForExit && native.repeatCount == 0) {
                                onExit()
                            }
                            true
                        }
                        KeyEvent.KEYCODE_DPAD_DOWN -> {
                            scope.launch { scroll.animateScrollTo((scroll.value + 160).coerceAtMost(scroll.maxValue)) }
                            true
                        }
                        KeyEvent.KEYCODE_DPAD_UP -> {
                            scope.launch { scroll.animateScrollTo((scroll.value - 160).coerceAtLeast(0)) }
                            true
                        }
                        else -> false
                    }
                },
        ) {
            Column(
                Modifier
                    .safeDrawingPadding()
                    .padding(horizontal = if (tv) 32.dp else 16.dp, vertical = if (tv) 20.dp else 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Pebble closed unexpectedly", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                SelectionContainer(Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll)) {
                    Text(report.take(12_000), fontFamily = FontFamily.Monospace, fontSize = 11.sp, lineHeight = 14.sp)
                }
            }
        }
    }
}
