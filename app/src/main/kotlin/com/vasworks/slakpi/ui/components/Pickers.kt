package com.vasworks.slakpi.ui.components

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.vasworks.slakpi.media.Evidence
import kotlinx.coroutines.launch
import java.io.File

/** Returns a function that opens the system camera and delivers a compressed JPEG (or null if cancelled/failed). */
@Composable
fun rememberPhotoCapture(onResult: (File?) -> Unit): () -> Unit {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var pending by rememberSaveable { mutableStateOf<String?>(null) }   // survives process death while the camera app is open
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val f = pending?.let { File(it) }
        pending = null
        if (ok && f != null) scope.launch { onResult(Evidence.compressJpeg(ctx, f)) } else { f?.delete(); onResult(null) }
    }
    return {
        val f = Evidence.newCaptureFile(ctx)
        pending = f.absolutePath
        launcher.launch(Evidence.uriFor(ctx, f))
    }
}

/** Launches the Google code scanner (no camera permission needed). Delivers the raw QR / barcode text. */
@Composable
fun rememberCodeScanner(onCode: (String) -> Unit, onError: (String) -> Unit = {}): () -> Unit {
    val ctx = LocalContext.current
    return {
        val options = GmsBarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_QR_CODE, Barcode.FORMAT_CODE_128, Barcode.FORMAT_CODE_39, Barcode.FORMAT_DATA_MATRIX).build()
        GmsBarcodeScanning.getClient(ctx, options).startScan()
            .addOnSuccessListener { b -> b.rawValue?.trim()?.takeIf { it.isNotEmpty() }?.let(onCode) }
            .addOnFailureListener { e -> onError(e.message ?: "Scanner unavailable") }
    }
}

@Composable
fun rememberLocationPermission(onResult: (Boolean) -> Unit): () -> Unit {
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        onResult(r[Manifest.permission.ACCESS_FINE_LOCATION] == true || r[Manifest.permission.ACCESS_COARSE_LOCATION] == true)
    }
    return { launcher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)) }
}
