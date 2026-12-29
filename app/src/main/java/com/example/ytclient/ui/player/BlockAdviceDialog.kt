package com.example.ytclient.ui.player

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import com.example.ytclient.core.identity.BlockAdvice

/** Shown when YouTube seems to be refusing this client. See [BlockAdvice] and BlockDetector. */
@Composable
internal fun BlockAdviceDialog(advice: BlockAdvice, onReset: () -> Unit, onDismiss: () -> Unit) {
    when (advice) {
        BlockAdvice.RESET_IDENTITY -> AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("YouTube may be blocking Vidi") },
            text = {
                Text(
                    "YouTube keeps refusing to play this. Resetting Vidi's anonymous identity may " +
                        "help: YouTube then sees a new visitor, and the video reloads where you " +
                        "were. Your subscriptions, history and playlists are kept.",
                )
            },
            confirmButton = { TextButton(onClick = onReset) { Text("Reset identity") } },
            dismissButton = { TextButton(onClick = onDismiss) { Text("Not now") } },
        )
        BlockAdvice.CHANGE_NETWORK -> AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("Still blocked after a reset") },
            text = {
                Text(
                    "YouTube is probably blocking your IP address, which Vidi can't change. Try " +
                        "switching between Wi-Fi and mobile data, turning a VPN on or off, or " +
                        "waiting a while.",
                )
            },
            confirmButton = { TextButton(onClick = onDismiss) { Text("OK") } },
        )
    }
}
