package com.example.utils

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.MultiFormatWriter
import java.util.Locale
import kotlin.random.Random

object BarcodeUtils {
    fun generateUniqueCode(): String {
        val ts = (System.currentTimeMillis() % 1_000_000_000L).toString().padStart(9, '0')
        val rand = Random.nextInt(100, 999)
        return "896$ts$rand"
    }

    fun createBarcodeBitmap(content: String, width: Int = 600, height: Int = 180): Bitmap? {
        if (content.isBlank()) return null
        return try {
            val bitMatrix = MultiFormatWriter().encode(
                content.trim(),
                BarcodeFormat.CODE_128,
                width,
                height
            )
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.RGB_565)
            for (x in 0 until width) {
                for (y in 0 until height) {
                    bitmap.setPixel(x, y, if (bitMatrix[x, y]) Color.BLACK else Color.WHITE)
                }
            }
            bitmap
        } catch (_: Exception) {
            null
        }
    }

    fun sanitizeSku(name: String): String {
        val letters = name.uppercase(Locale.US).replace(Regex("[^A-Z0-9]"), "").take(4).padEnd(3, 'X')
        return "$letters-${Random.nextInt(1000, 9999)}"
    }
}
