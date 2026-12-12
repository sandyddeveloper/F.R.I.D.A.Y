package com.pocketnode.server.ai

import android.system.Os
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.util.zip.GZIPInputStream

object TarGzExtractor {
  fun extract(tgzFile: File, destDir: File) {
    destDir.mkdirs()
    val canonicalDest = destDir.canonicalPath
    GZIPInputStream(BufferedInputStream(FileInputStream(tgzFile), 65536)).use { gzis ->
      val header = ByteArray(512)
      var longName: String? = null
      var longLink: String? = null
      while (true) {
        if (!readFully(gzis, header)) break
        if (header.all { it.toInt() == 0 }) break

        val rawName = readString(header, 0, 100)
        val prefix = readString(header, 345, 155)
        val fullName = longName ?: if (prefix.isNotEmpty()) "$prefix/$rawName" else rawName
        longName = null
        val cleanName = fullName.trimStart('/', '.').trimStart('/')

        val mode = readOctal(header, 100, 8)
        val size = readOctal(header, 124, 12)
        val typeFlag = header[156].toInt().toChar()
        val linkName = longLink ?: readString(header, 157, 100)
        longLink = null

        var consumed = false
        if (typeFlag == 'L' || typeFlag == 'K') {
          val buf = ByteArray(size.toInt().coerceIn(0, 8192))
          if (buf.isNotEmpty()) readFully(gzis, buf)
          val text = String(buf, Charsets.UTF_8).trimEnd('\u0000', '\n')
          if (typeFlag == 'L') longName = text else longLink = text
          if (size > buf.size) skipExact(gzis, size - buf.size)
          consumed = true
        } else if (typeFlag != 'x' && typeFlag != 'g' && cleanName.isNotEmpty()) {
          val outFile = File(destDir, cleanName)
          val canonicalOut = runCatching { outFile.canonicalPath }.getOrNull() ?: ""
          val safe = canonicalOut == canonicalDest || canonicalOut.startsWith("$canonicalDest${File.separator}")
          if (safe) {
            when (typeFlag) {
              '5' -> outFile.mkdirs()
              '2' -> {
                outFile.parentFile?.mkdirs()
                if (outFile.exists()) outFile.delete()
                runCatching { Os.symlink(linkName, outFile.absolutePath) }
              }
              '1' -> {
                outFile.parentFile?.mkdirs()
                val target = File(destDir, linkName.trimStart('/', '.').trimStart('/'))
                if (outFile.exists()) outFile.delete()
                if (target.exists()) {
                  runCatching { Os.link(target.absolutePath, outFile.absolutePath) }
                    .onFailure { target.copyTo(outFile, overwrite = true) }
                }
              }
              '0', '\u0000' -> {
                outFile.parentFile?.mkdirs()
                if (outFile.exists()) outFile.delete()
                FileOutputStream(outFile).use { fos -> copyExact(gzis, fos, size) }
                if ((mode and 73L) != 0L) outFile.setExecutable(true, false)
                consumed = true
              }
            }
          }
        }

        if (!consumed && size > 0) skipExact(gzis, size)
        val pad = (512 - (size % 512)) % 512
        if (pad > 0) skipExact(gzis, pad)
      }
    }
  }

  private fun readFully(inp: InputStream, buf: ByteArray): Boolean {
    var off = 0
    while (off < buf.size) {
      val n = inp.read(buf, off, buf.size - off)
      if (n < 0) return false
      off += n
    }
    return true
  }

  private fun copyExact(inp: InputStream, out: FileOutputStream, len: Long) {
    val buf = ByteArray(16384)
    var rem = len
    while (rem > 0) {
      val n = inp.read(buf, 0, minOf(buf.size.toLong(), rem).toInt())
      if (n <= 0) break
      out.write(buf, 0, n)
      rem -= n
    }
  }

  private fun skipExact(inp: InputStream, len: Long) {
    val buf = ByteArray(8192)
    var rem = len
    while (rem > 0) {
      val n = inp.read(buf, 0, minOf(buf.size.toLong(), rem).toInt())
      if (n <= 0) break
      rem -= n
    }
  }

  private fun readString(buf: ByteArray, off: Int, len: Int): String {
    var end = off
    val max = off + len
    while (end < max && buf[end].toInt() != 0) end++
    return String(buf, off, end - off, Charsets.UTF_8)
  }

  private fun readOctal(buf: ByteArray, off: Int, len: Int): Long {
    val s = readString(buf, off, len).trim()
    return if (s.isEmpty()) 0L else s.toLongOrNull(8) ?: 0L
  }
}
