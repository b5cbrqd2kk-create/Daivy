package ru.brodsky.daivy.data.local

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

/** Хранит аватар пользователя во внутренней памяти приложения. */
class AvatarStore(private val context: Context) {
    // Номер версии меняется при каждом сохранении, чтобы экран перерисовал картинку
    private val _version = MutableStateFlow(0)
    val version: StateFlow<Int> = _version.asStateFlow()

    private fun file(login: String) = File(context.filesDir, "avatar_$login.jpg")

    fun load(login: String): Bitmap? = file(login).takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path) }

    /** Фото из галереи: уменьшаем и сохраняем. */
    fun saveFromUri(login: String, uri: Uri) {
        val bitmap = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) } ?: return
        saveBitmap(login, bitmap)
    }

    /** Фото с камеры. */
    fun saveBitmap(login: String, bitmap: Bitmap) {
        val scaled = scaleDown(bitmap, 512)
        file(login).outputStream().use { scaled.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        _version.value++
    }

    fun remove(login: String) {
        file(login).delete()
        _version.value++
    }

    private fun scaleDown(bitmap: Bitmap, maxSide: Int): Bitmap {
        val side = maxOf(bitmap.width, bitmap.height)
        if (side <= maxSide) return bitmap
        val k = maxSide.toFloat() / side
        return Bitmap.createScaledBitmap(bitmap, (bitmap.width * k).toInt(), (bitmap.height * k).toInt(), true)
    }
}
