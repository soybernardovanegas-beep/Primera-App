package com.primeraapp.vaistudio.audio

import java.io.OutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

object Wav {
    /** Cabecera WAV PCM 16-bit. [dataBytes] se puede corregir después con [patchSizes]. */
    fun header(sampleRate: Int, channels: Int, dataBytes: Long): ByteArray {
        val b = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        b.put("RIFF".toByteArray()); b.putInt((36 + dataBytes).toInt())
        b.put("WAVE".toByteArray()); b.put("fmt ".toByteArray())
        b.putInt(16); b.putShort(1); b.putShort(channels.toShort())
        b.putInt(sampleRate); b.putInt(sampleRate * channels * 2)
        b.putShort((channels * 2).toShort()); b.putShort(16)
        b.put("data".toByteArray()); b.putInt(dataBytes.toInt())
        return b.array()
    }

    fun write(out: OutputStream, sampleRate: Int, channels: Int, pcm: ShortArray) {
        out.write(header(sampleRate, channels, pcm.size * 2L))
        val bb = ByteBuffer.allocate(pcm.size * 2).order(ByteOrder.LITTLE_ENDIAN)
        pcm.forEach { bb.putShort(it) }
        out.write(bb.array())
    }

    fun patchSizes(file: RandomAccessFile, dataBytes: Long) {
        file.seek(4); file.write(le32((36 + dataBytes).toInt()))
        file.seek(40); file.write(le32(dataBytes.toInt()))
    }

    private fun le32(v: Int) = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(v).array()
}
