package com.example.util

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

enum class GifEffect {
    ZOOM,
    PULSE,
    SHIMMER,
    SLIDE,
}

/**
 * Pure-Kotlin offline GIF89a animated GIF encoder.
 * Uses a fast 6x6x6 RGB color cube (216 colors) + LZW compression so GIF export
 * completes smoothly in milliseconds with zero network calls or third-party dependencies.
 */
object OfflineGifEncoder {

    fun generateAnimatedGif(
        source: Bitmap,
        effect: GifEffect,
        frameCount: Int = 12,
        frameDelayMs: Int = 90,
        maxDimension: Int = 360,
    ): ByteArray {
        val scale = min(1f, maxDimension.toFloat() / maxOf(source.width, source.height).coerceAtLeast(1))
        val targetW = (source.width * scale).toInt().coerceAtLeast(64)
        val targetH = (source.height * scale).toInt().coerceAtLeast(64)
        val base = if (targetW == source.width && targetH == source.height) {
            source
        } else {
            Bitmap.createScaledBitmap(source, targetW, targetH, true)
        }

        val out = ByteArrayOutputStream()
        writeHeader(out, targetW, targetH)
        writeNetscapeLoopExtension(out)

        val frameBitmap = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(frameBitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val srcRect = Rect()
        val dstRect = RectF(0f, 0f, targetW.toFloat(), targetH.toFloat())
        val delayCentisec = (frameDelayMs / 10).coerceAtLeast(2)

        for (i in 0 until frameCount) {
            val phase = i.toFloat() / frameCount.toFloat()
            val wave = (sin(phase * 2.0 * PI) * 0.5 + 0.5).toFloat()

            canvas.drawColor(Color.BLACK)
            when (effect) {
                GifEffect.ZOOM -> {
                    val cropFactor = 1f - 0.14f * wave
                    val cw = (base.width * cropFactor).toInt().coerceAtLeast(1)
                    val ch = (base.height * cropFactor).toInt().coerceAtLeast(1)
                    val left = (base.width - cw) / 2
                    val top = (base.height - ch) / 2
                    srcRect.set(left, top, left + cw, top + ch)
                    canvas.drawBitmap(base, srcRect, dstRect, paint)
                }
                GifEffect.PULSE -> {
                    val pad = (min(targetW, targetH) * 0.05f * wave)
                    val bgPaint = Paint().apply {
                        shader = LinearGradient(
                            0f, 0f, targetW.toFloat(), targetH.toFloat(),
                            intArrayOf(Color.rgb(13, 142, 255), Color.rgb(16, 216, 166)),
                            null, Shader.TileMode.CLAMP
                        )
                    }
                    canvas.drawRect(0f, 0f, targetW.toFloat(), targetH.toFloat(), bgPaint)
                    srcRect.set(0, 0, base.width, base.height)
                    dstRect.set(pad, pad, targetW - pad, targetH - pad)
                    canvas.drawBitmap(base, srcRect, dstRect, paint)
                    dstRect.set(0f, 0f, targetW.toFloat(), targetH.toFloat())
                }
                GifEffect.SHIMMER -> {
                    srcRect.set(0, 0, base.width, base.height)
                    canvas.drawBitmap(base, srcRect, dstRect, paint)
                    val bandX = -targetW * 0.4f + (targetW * 1.8f) * phase
                    val shimmerPaint = Paint().apply {
                        shader = LinearGradient(
                            bandX, 0f, bandX + targetW * 0.35f, targetH * 0.35f,
                            intArrayOf(
                                Color.argb(0, 255, 255, 255),
                                Color.argb(120, 140, 240, 255),
                                Color.argb(0, 255, 255, 255),
                            ),
                            null,
                            Shader.TileMode.CLAMP,
                        )
                    }
                    canvas.drawRect(0f, 0f, targetW.toFloat(), targetH.toFloat(), shimmerPaint)
                }
                GifEffect.SLIDE -> {
                    val cropW = (base.width * 0.86f).toInt().coerceAtLeast(1)
                    val maxShift = (base.width - cropW).coerceAtLeast(0)
                    val shift = (maxShift * (0.5f + 0.5f * cos(phase * 2.0 * PI))).toInt()
                    srcRect.set(shift, 0, shift + cropW, base.height)
                    canvas.drawBitmap(base, srcRect, dstRect, paint)
                }
            }

            writeGraphicControlExt(out, delayCentisec)
            writeImageDescriptor(out, targetW, targetH)
            writeLzwImageData(out, quantizeToWebSafe(frameBitmap))
        }

        out.write(0x3B) // GIF Trailer
        frameBitmap.recycle()
        if (base !== source) base.recycle()
        return out.toByteArray()
    }

    private fun writeHeader(out: OutputStream, width: Int, height: Int) {
        out.write("GIF89a".toByteArray(Charsets.US_ASCII))
        writeShort(out, width)
        writeShort(out, height)
        // GCT flag = 1, Color resolution = 7 (8 bits), Sort = 0, Size = 7 (256 entries)
        out.write(0xF7)
        out.write(0) // Background color index
        out.write(0) // Pixel aspect ratio
        // Global Color Table: 216 web-safe RGB entries + 40 grayscale/padding entries
        for (r in 0..5) {
            for (g in 0..5) {
                for (b in 0..5) {
                    out.write(r * 51)
                    out.write(g * 51)
                    out.write(b * 51)
                }
            }
        }
        for (i in 216 until 256) {
            val gray = ((i - 216) * 255 / 39).coerceIn(0, 255)
            out.write(gray)
            out.write(gray)
            out.write(gray)
        }
    }

    private fun writeNetscapeLoopExtension(out: OutputStream) {
        out.write(0x21)
        out.write(0xFF)
        out.write(11)
        out.write("NETSCAPE2.0".toByteArray(Charsets.US_ASCII))
        out.write(3)
        out.write(1)
        writeShort(out, 0) // infinite loop
        out.write(0)
    }

    private fun writeGraphicControlExt(out: OutputStream, delayCentisec: Int) {
        out.write(0x21)
        out.write(0xF9)
        out.write(4)
        out.write(0x04) // disposal: do not dispose
        writeShort(out, delayCentisec)
        out.write(0) // transparent index (unused)
        out.write(0)
    }

    private fun writeImageDescriptor(out: OutputStream, width: Int, height: Int) {
        out.write(0x2C)
        writeShort(out, 0)
        writeShort(out, 0)
        writeShort(out, width)
        writeShort(out, height)
        out.write(0) // use global color table
    }

    private fun quantizeToWebSafe(bitmap: Bitmap): ByteArray {
        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        val indexed = ByteArray(pixels.size)
        for (i in pixels.indices) {
            val c = pixels[i]
            val r = (((c ushr 16) and 0xFF) + 25) / 51
            val g = (((c ushr 8) and 0xFF) + 25) / 51
            val b = ((c and 0xFF) + 25) / 51
            val ri = r.coerceIn(0, 5)
            val gi = g.coerceIn(0, 5)
            val bi = b.coerceIn(0, 5)
            indexed[i] = (ri * 36 + gi * 6 + bi).toByte()
        }
        return indexed
    }

    private fun writeLzwImageData(out: OutputStream, pixels: ByteArray) {
        val minCodeSize = 8
        val clearCode = 1 shl minCodeSize
        val eofCode = clearCode + 1
        out.write(minCodeSize)

        val blockBuffer = ByteArray(255)
        var blockLen = 0
        var bitBuf = 0
        var bitCount = 0

        fun flushBlock() {
            if (blockLen > 0) {
                out.write(blockLen)
                out.write(blockBuffer, 0, blockLen)
                blockLen = 0
            }
        }

        fun emitCode(code: Int, codeSize: Int) {
            bitBuf = bitBuf or (code shl bitCount)
            bitCount += codeSize
            while (bitCount >= 8) {
                blockBuffer[blockLen++] = (bitBuf and 0xFF).toByte()
                if (blockLen == 255) flushBlock()
                bitBuf = bitBuf ushr 8
                bitCount -= 8
            }
        }

        // Fast variable-width LZW with hash table
        val tableSize = 5003
        val hTab = IntArray(tableSize) { -1 }
        val codeTab = IntArray(tableSize)

        var codeSize = minCodeSize + 1
        var maxCode = (1 shl codeSize) - 1
        var freeEntry = eofCode + 1

        fun resetTable() {
            hTab.fill(-1)
            freeEntry = eofCode + 1
            codeSize = minCodeSize + 1
            maxCode = (1 shl codeSize) - 1
        }

        emitCode(clearCode, codeSize)

        if (pixels.isNotEmpty()) {
            var ent = pixels[0].toInt() and 0xFF
            for (i in 1 until pixels.size) {
                val c = pixels[i].toInt() and 0xFF
                val fCode = (c shl 12) or ent
                var h = ((c shl 4) xor ent) % tableSize
                if (h < 0) h += tableSize
                var found = false
                while (hTab[h] != -1) {
                    if (hTab[h] == fCode) {
                        ent = codeTab[h]
                        found = true
                        break
                    }
                    h -= 1
                    if (h < 0) h += tableSize
                }
                if (!found) {
                    emitCode(ent, codeSize)
                    ent = c
                    if (freeEntry < 4096) {
                        hTab[h] = fCode
                        codeTab[h] = freeEntry++
                        if (freeEntry > maxCode && codeSize < 12) {
                            codeSize++
                            maxCode = (1 shl codeSize) - 1
                        }
                    } else {
                        emitCode(clearCode, codeSize)
                        resetTable()
                    }
                }
            }
            emitCode(ent, codeSize)
        }

        emitCode(eofCode, codeSize)
        if (bitCount > 0) {
            blockBuffer[blockLen++] = (bitBuf and 0xFF).toByte()
        }
        flushBlock()
        out.write(0) // Block terminator
    }

    private fun writeShort(out: OutputStream, value: Int) {
        out.write(value and 0xFF)
        out.write((value ushr 8) and 0xFF)
    }
}
