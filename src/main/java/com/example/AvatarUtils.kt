package com.example.lab_5

import android.content.ActivityNotFoundException
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import java.io.File
import java.io.FileOutputStream

/** Сохранение фото аватара во внутреннюю память приложения (в отдельном потоке). */
object AvatarStorage {
    private const val TAG = "AvatarStorage"
    private const val DIR = "avatars"
    private const val SIZE = 256

    /**
     * Обрезает снимок до квадрата, уменьшает и сохраняет в JPEG.
     * [onDone] вызывается в UI-потоке: путь к файлу или null при ошибке.
     */
    fun saveAsync(context: Context, bitmap: Bitmap, onDone: (String?) -> Unit) {
        val appContext = context.applicationContext
        Thread({
            val path = try {
                val side = minOf(bitmap.width, bitmap.height)
                val square = Bitmap.createBitmap(
                    bitmap, (bitmap.width - side) / 2, (bitmap.height - side) / 2, side, side
                )
                val scaled = Bitmap.createScaledBitmap(square, SIZE, SIZE, true)
                val dir = File(appContext.filesDir, DIR).apply { mkdirs() }
                val file = File(dir, "avatar_${System.currentTimeMillis()}.jpg")
                FileOutputStream(file).use { scaled.compress(Bitmap.CompressFormat.JPEG, 90, it) }
                file.absolutePath
            } catch (e: Exception) {
                Log.e(TAG, "не удалось сохранить аватар", e)
                null
            }
            Handler(Looper.getMainLooper()).post { onDone(path) }
        }, "avatar-thread").start()
    }
}

/**
 * Возвращает функцию «открыть камеру». После съёмки фото сохраняется,
 * и вызывается [onAvatarSaved] с путём к файлу.
 * Используется системное приложение камеры, поэтому разрешение CAMERA не требуется.
 */
@Composable
fun rememberCameraLauncher(onAvatarSaved: (String) -> Unit): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bitmap ->
        if (bitmap != null) {
            AvatarStorage.saveAsync(context, bitmap) { path ->
                if (path != null) onAvatarSaved(path)
                else Toast.makeText(context, "Не удалось сохранить фото", Toast.LENGTH_SHORT).show()
            }
        }
    }
    return {
        try {
            launcher.launch(null)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(context, "На устройстве нет приложения камеры", Toast.LENGTH_LONG).show()
        }
    }
}

/** Аватар пользователя: фото с камеры, если оно есть, иначе картинка из ресурсов. */
@Composable
fun AvatarImage(avatarRes: Int, avatarPath: String?, modifier: Modifier = Modifier) {
    val photo = remember(avatarPath) {
        avatarPath?.let { BitmapFactory.decodeFile(it)?.asImageBitmap() }
    }
    if (photo != null) {
        Image(bitmap = photo, contentDescription = "Аватар", contentScale = ContentScale.Crop, modifier = modifier)
    } else {
        Image(painter = painterResource(id = avatarRes), contentDescription = "Аватар", contentScale = ContentScale.Crop, modifier = modifier)
    }
}
