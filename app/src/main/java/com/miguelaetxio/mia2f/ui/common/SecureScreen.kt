package com.miguelaetxio.mia2f.ui.common

import android.app.Activity
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext

/**
 * Blocks screenshots and screen recording while it is on screen (S6):
 * for access QRs and the Gemini key QR, which must not be copied.
 * ---
 * Impide capturas y grabación de pantalla mientras está en pantalla
 * (S6): para los QR de acceso y el de la clave de Gemini, que no deben
 * copiarse.
 */
@Composable
fun SecureScreen() {
    val activity = LocalContext.current as? Activity
    DisposableEffect(activity) {
        activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose {
            activity?.window
                ?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }
}
