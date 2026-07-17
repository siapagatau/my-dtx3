package com.kendang.realpads

import android.content.ContentResolver
import android.net.Uri
import java.nio.ByteBuffer
import java.nio.ByteOrder

data class WavData(val pcm: ShortArray, val channels: Int, val sampleRate: Int)

// Parser WAV PCM 16-bit sederhana. Cukup buat sample drum/kendang pada umumnya.
object WavLoader {
    // Dipakai waktu user milih file lewat SAF (content:// uri)
    fun load(resolver: ContentResolver, uri: Uri): WavData? {
        val bytes = resolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
        return parse(bytes)
    }

    // Dipakai buat decode ulang dari bytes yang udah disimpan di internal storage,
    // atau dari entry zip preset yang baru diimport.
    fun parse(bytes: ByteArray): WavData? {
        if (bytes.size < 44) return null

        val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val riff = String(bytes, 0, 4, Charsets.US_ASCII)
        val wave = String(bytes, 8, 4, Charsets.US_ASCII)
        if (riff != "RIFF" || wave != "WAVE") return null

        var pos = 12
        var channels = 1
        var sampleRate = 44100
        var bitsPerSample = 16
        var dataOffset = -1
        var dataSize = 0

        while (pos + 8 <= bytes.size) {
            val chunkId = String(bytes, pos, 4, Charsets.US_ASCII)
            val chunkSize = bb.getInt(pos + 4)
            val chunkStart = pos + 8
            when (chunkId) {
                "fmt " -> {
                    channels = bb.getShort(chunkStart + 2).toInt()
                    sampleRate = bb.getInt(chunkStart + 4)
                    bitsPerSample = bb.getShort(chunkStart + 14).toInt()
                }
                "data" -> {
                    dataOffset = chunkStart
                    dataSize = chunkSize
                }
            }
            pos = chunkStart + chunkSize + (chunkSize % 2)
        }

        if (dataOffset < 0 || bitsPerSample != 16) return null
        val numSamples = dataSize / 2
        val pcm = ShortArray(numSamples)
        for (i in 0 until numSamples) {
            pcm[i] = bb.getShort(dataOffset + i * 2)
        }
        return WavData(pcm, channels, sampleRate)
    }
}
