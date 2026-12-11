package com.mafia.game.ui.profile

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.ImageView
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max

object AvatarStorage {

    private const val FILE_NAME = "user_avatar.jpg"

    fun avatarFile(context: Context): File = File(context.filesDir, FILE_NAME)

    fun saveFromUri(context: Context, uri: Uri): Boolean {
        return try {
            val input = context.contentResolver.openInputStream(uri) ?: return false
            val original = input.use { BitmapFactory.decodeStream(it) } ?: return false

            val scaled = downscaleIfNeeded(original, maxSide = 720)
            val targetFile = avatarFile(context)

            FileOutputStream(targetFile).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 88, out)
                out.flush()
            }

            if (scaled !== original) {
                original.recycle()
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    fun applyTo(imageView: ImageView, fallbackResId: Int) {
        val file = avatarFile(imageView.context)
        if (file.exists() && file.length() > 0L) {
            val bitmap = BitmapFactory.decodeFile(file.absolutePath)
            if (bitmap != null) {
                imageView.setImageBitmap(bitmap)
                return
            }
        }
        imageView.setImageResource(fallbackResId)
    }

    private fun downscaleIfNeeded(bitmap: Bitmap, maxSide: Int): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        val largest = max(width, height)
        if (largest <= maxSide) return bitmap

        val ratio = maxSide.toFloat() / largest.toFloat()
        val newW = (width * ratio).toInt().coerceAtLeast(1)
        val newH = (height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }
}