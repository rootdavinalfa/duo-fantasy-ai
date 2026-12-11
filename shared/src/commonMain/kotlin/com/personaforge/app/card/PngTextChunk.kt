package com.personaforge.app.card

/**
 * Reads and writes the single PNG `tEXt` chunk the card format uses.
 * Every other chunk is preserved byte for byte.
 */
internal object PngTextChunk {
    private val signature = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)

    private val crcTable = IntArray(256) { value ->
        var current = value
        repeat(8) {
            current = if (current and 1 != 0) (current ushr 1) xor 0xEDB88320.toInt() else current ushr 1
        }
        current
    }

    fun read(png: ByteArray, keyword: String): String? {
        if (!png.hasSignature()) return null
        var offset = signature.size
        while (offset + 12 <= png.size) {
            val length = readInt(png, offset)
            if (length < 0 || offset.toLong() + 12L + length.toLong() > png.size.toLong()) return null
            val type = png.decodeToString(offset + 4, offset + 8)
            if (type == "tEXt") {
                val data = png.copyOfRange(offset + 8, offset + 8 + length)
                val separator = data.indexOf(0)
                if (separator > 0 && data.decodeToString(0, separator) == keyword) {
                    return data.decodeToString(separator + 1, data.size)
                }
            }
            if (type == "IEND") return null
            offset += 12 + length
        }
        return null
    }

    fun insert(png: ByteArray, keyword: String, text: String): ByteArray {
        require(png.hasSignature()) { "Not a PNG file." }
        val headerLength = readInt(png, signature.size)
        require(headerLength == 13 && png.decodeToString(12, 16) == "IHDR") {
            "PNG must start with an IHDR chunk."
        }
        val insertAt = signature.size + 12 + headerLength
        val type = "tEXt".encodeToByteArray()
        val data = keyword.encodeToByteArray() + byteArrayOf(0) + text.encodeToByteArray()
        val chunk = ByteArray(4 + type.size + data.size + 4)
        writeInt(chunk, 0, data.size)
        type.copyInto(chunk, 4)
        data.copyInto(chunk, 4 + type.size)
        writeInt(chunk, chunk.size - 4, crc32(type, data))
        return png.copyOfRange(0, insertAt) + chunk + png.copyOfRange(insertAt, png.size)
    }

    private fun ByteArray.hasSignature(): Boolean =
        size >= signature.size && signature.indices.all { this[it] == signature[it] }

    private fun readInt(bytes: ByteArray, offset: Int): Int =
        (bytes[offset].toInt() and 0xFF shl 24) or
            (bytes[offset + 1].toInt() and 0xFF shl 16) or
            (bytes[offset + 2].toInt() and 0xFF shl 8) or
            (bytes[offset + 3].toInt() and 0xFF)

    private fun writeInt(bytes: ByteArray, offset: Int, value: Int) {
        bytes[offset] = (value ushr 24).toByte()
        bytes[offset + 1] = (value ushr 16).toByte()
        bytes[offset + 2] = (value ushr 8).toByte()
        bytes[offset + 3] = value.toByte()
    }

    private fun crc32(vararg parts: ByteArray): Int {
        var crc = -1
        for (part in parts) {
            for (byte in part) {
                crc = crcTable[(crc xor byte.toInt()) and 0xFF] xor (crc ushr 8)
            }
        }
        return crc.inv()
    }
}
