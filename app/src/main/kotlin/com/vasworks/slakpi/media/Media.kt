package com.vasworks.slakpi.media

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import android.location.Location
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.vasworks.slakpi.core.GeoFix
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

object Evidence {
    private const val MAX_BYTES = 900_000

    fun evidenceDir(ctx: Context) = File(ctx.filesDir, "evidence").apply { mkdirs() }

    /** Scratch file handed to the system camera. */
    fun newCaptureFile(ctx: Context) = File(File(ctx.cacheDir, "capture").apply { mkdirs() }, "cap_${UUID.randomUUID()}.jpg")
    fun uriFor(ctx: Context, f: File): Uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", f)

    /**
     * Phone cameras produce 4–10 MB images; the server accepts ≤1 MB. Downscale to 1280 px on the long edge,
     * honour EXIF rotation, and step quality down until it fits. The raw capture is deleted afterwards.
     */
    suspend fun compressJpeg(ctx: Context, src: File): File? = withContext(Dispatchers.Default) {
        if (!src.exists() || src.length() == 0L) return@withContext null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(src.path, bounds)
        if (bounds.outWidth <= 0) return@withContext null
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 2560) sample *= 2
        val raw = BitmapFactory.decodeFile(src.path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return@withContext null
        val rotation = when (ExifInterface(src.path).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f; ExifInterface.ORIENTATION_ROTATE_180 -> 180f; ExifInterface.ORIENTATION_ROTATE_270 -> 270f; else -> 0f
        }
        val scale = minOf(1f, 1280f / maxOf(raw.width, raw.height))
        val m = Matrix().apply { postRotate(rotation); postScale(scale, scale) }
        val bmp = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, m, true)
        val out = File(evidenceDir(ctx), "img_${UUID.randomUUID()}.jpg")
        var q = 80
        do {
            out.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, q, it) }
            q -= 10
        } while (out.length() > MAX_BYTES && q >= 30)
        if (bmp !== raw) raw.recycle(); bmp.recycle()
        src.delete()
        out
    }

    fun savePng(ctx: Context, bmp: Bitmap): File = File(evidenceDir(ctx), "sig_${UUID.randomUUID()}.png").also { f ->
        f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}

@Singleton
class LocationProvider @Inject constructor(@ApplicationContext private val ctx: Context) {
    fun hasPermission() = ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
        ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    /** A fresh high-accuracy fix, falling back to the last known one; null if unavailable (no permission, GPS off, timeout). */
    @SuppressLint("MissingPermission")
    suspend fun currentFix(timeoutMs: Long = 15_000): GeoFix? {
        if (!hasPermission()) return null
        val client = LocationServices.getFusedLocationProviderClient(ctx)
        val fresh = withTimeoutOrNull(timeoutMs) {
            suspendCancellableCoroutine<Location?> { cont ->
                val cts = CancellationTokenSource()
                cont.invokeOnCancellation { cts.cancel() }
                client.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cts.token)
                    .addOnSuccessListener { cont.resume(it) }.addOnFailureListener { cont.resume(null) }
            }
        }
        val loc = fresh ?: suspendCancellableCoroutine<Location?> { cont ->
            client.lastLocation.addOnSuccessListener { cont.resume(it) }.addOnFailureListener { cont.resume(null) }
        }
        return loc?.let { GeoFix(it.latitude, it.longitude, if (it.hasAccuracy()) it.accuracy else null) }
    }
}
