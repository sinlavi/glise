package com.example.audio

import android.content.Context
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/**
 * Non-blocking PCM 16-bit 44.1kHz stereo WAV recorder writing to app-scoped storage
 * (no microphone or broad storage permissions required).
 */
class WavRecorder(context: Context) {

    companion object {
        private const val CHANNELS = 2
        private const val BITS_PER_SAMPLE = 16
        private const val HEADER_SIZE = 44L
        private const val BYTES_PER_FRAME = CHANNELS * (BITS_PER_SAMPLE / 8)
        private const val BYTES_PER_SEC = SynthEngine.SAMPLE_RATE * BYTES_PER_FRAME
    }

    private val recordingsDir = File(context.filesDir, "recordings").apply { mkdirs() }
    private val recording = AtomicBoolean(false)
    private val bytesWritten = AtomicLong(0L)
    private val queue = LinkedBlockingQueue<ByteArray>(256)
    private var writerThread: Thread? = null
    private var activeFile: File? = null

    val isRecording: Boolean get() = recording.get()

    val elapsedMs: Long
        get() = if (recording.get()) (bytesWritten.get() * 1000L) / BYTES_PER_SEC else 0L

    fun start(): File? {
        if (recording.get()) return activeFile
        if (!recordingsDir.exists()) recordingsDir.mkdirs()

        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val outFile = File(recordingsDir, "GlideSynth_$stamp.wav")
        activeFile = outFile
        bytesWritten.set(0L)
        queue.clear()
        recording.set(true)

        writerThread = Thread({ writeLoop(outFile) }, "GlideSynthWavWriter").apply {
            priority = Thread.NORM_PRIORITY - 1
            start()
        }
        return outFile
    }

    /**
     * Called from the real-time audio thread. Never blocks on disk I/O.
     */
    fun onPcmBlock(samples: ShortArray, count: Int) {
        if (!recording.get()) return
        val bytes = ByteArray(count * 2)
        var bIdx = 0
        for (i in 0 until count) {
            val s = samples[i].toInt()
            bytes[bIdx++] = (s and 0xFF).toByte()
            bytes[bIdx++] = ((s ushr 8) and 0xFF).toByte()
        }
        queue.offer(bytes)
    }

    fun stop(): RecordingInfo? {
        if (!recording.getAndSet(false)) return null
        val thread = writerThread
        writerThread = null
        try {
            thread?.join(2000)
        } catch (_: InterruptedException) {
        }
        val file = activeFile
        activeFile = null
        bytesWritten.set(0L)
        if (file == null || !file.exists()) return null
        val dataBytes = (file.length() - HEADER_SIZE).coerceAtLeast(0L)
        if (dataBytes == 0L) {
            file.delete()
            return null
        }
        return file.toRecordingInfo()
    }

    fun listRecordings(): List<RecordingInfo> {
        val files = recordingsDir.listFiles { f -> f.isFile && f.name.endsWith(".wav", ignoreCase = true) }
            ?: return emptyList()
        return files
            .filter { it.length() > HEADER_SIZE }
            .sortedByDescending { it.lastModified() }
            .map { it.toRecordingInfo() }
    }

    fun deleteRecording(path: String): List<RecordingInfo> {
        val target = File(path)
        if (target.exists() && target.parentFile?.canonicalPath == recordingsDir.canonicalPath) {
            target.delete()
        }
        return listRecordings()
    }

    private fun File.toRecordingInfo(): RecordingInfo {
        val dataBytes = (length() - HEADER_SIZE).coerceAtLeast(0L)
        return RecordingInfo(
            fileName = name,
            path = absolutePath,
            sizeBytes = length(),
            durationMs = (dataBytes * 1000L) / BYTES_PER_SEC,
            timestampMs = lastModified()
        )
    }

    private fun writeLoop(outFile: File) {
        var totalData = 0L
        try {
            BufferedOutputStream(FileOutputStream(outFile), 16384).use { bos ->
                bos.write(buildWavHeader(0L))
                while (recording.get() || queue.isNotEmpty()) {
                    val chunk = queue.poll(50, TimeUnit.MILLISECONDS) ?: continue
                    bos.write(chunk)
                    totalData += chunk.size
                    bytesWritten.set(totalData)
                }
                bos.flush()
            }
            patchWavHeader(outFile, totalData)
        } catch (_: Exception) {
            recording.set(false)
        }
    }

    private fun buildWavHeader(dataSize: Long): ByteArray {
        val totalSize = dataSize + 36L
        val sampleRate = SynthEngine.SAMPLE_RATE
        val byteRate = sampleRate * BYTES_PER_FRAME
        val header = ByteArray(44)
        // RIFF
        header[0] = 'R'.code.toByte()
        header[1] = 'I'.code.toByte()
        header[2] = 'F'.code.toByte()
        header[3] = 'F'.code.toByte()
        writeIntLE(header, 4, totalSize.toInt())
        // WAVE
        header[8] = 'W'.code.toByte()
        header[9] = 'A'.code.toByte()
        header[10] = 'V'.code.toByte()
        header[11] = 'E'.code.toByte()
        // fmt
        header[12] = 'f'.code.toByte()
        header[13] = 'm'.code.toByte()
        header[14] = 't'.code.toByte()
        header[15] = ' '.code.toByte()
        writeIntLE(header, 16, 16) // PCM chunk size
        writeShortLE(header, 20, 1) // PCM format
        writeShortLE(header, 22, CHANNELS)
        writeIntLE(header, 24, sampleRate)
        writeIntLE(header, 28, byteRate)
        writeShortLE(header, 32, BYTES_PER_FRAME)
        writeShortLE(header, 34, BITS_PER_SAMPLE)
        // data
        header[36] = 'd'.code.toByte()
        header[37] = 'a'.code.toByte()
        header[38] = 't'.code.toByte()
        header[39] = 'a'.code.toByte()
        writeIntLE(header, 40, dataSize.toInt())
        return header
    }

    private fun patchWavHeader(file: File, dataSize: Long) {
        RandomAccessFile(file, "rw").use { raf ->
            raf.seek(0)
            raf.write(buildWavHeader(dataSize))
        }
    }

    private fun writeIntLE(buf: ByteArray, offset: Int, value: Int) {
        buf[offset] = (value and 0xFF).toByte()
        buf[offset + 1] = ((value ushr 8) and 0xFF).toByte()
        buf[offset + 2] = ((value ushr 16) and 0xFF).toByte()
        buf[offset + 3] = ((value ushr 24) and 0xFF).toByte()
    }

    private fun writeShortLE(buf: ByteArray, offset: Int, value: Int) {
        buf[offset] = (value and 0xFF).toByte()
        buf[offset + 1] = ((value ushr 8) and 0xFF).toByte()
    }
}
