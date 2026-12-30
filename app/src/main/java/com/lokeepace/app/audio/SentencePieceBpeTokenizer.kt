package com.lokeepace.app.audio

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Чистый Kotlin-токенизатор SentencePiece BPE для `tokenizer.model` (T5Gemma / Stable Audio 3).
 * Не требует C++/NDK/JNI: разбирает бинарный protobuf ModelProto напрямую и выполняет BPE merge + byte fallback.
 */
class SentencePieceBpeTokenizer private constructor(
    private val pieceToId: HashMap<String, Int>,
    private val pieceScores: FloatArray,
    private val byteTokens: IntArray,
    private val padId: Int,
    private val eosId: Int,
    private val unkId: Int
) {
    fun encode(text: String, maxLength: Int = 256): Pair<IntArray, IntArray> {
        val ids = IntArray(maxLength) { padId }
        val mask = IntArray(maxLength) { 0 }

        val clean = text.trim()
        if (clean.isEmpty()) {
            ids[0] = eosId
            mask[0] = 1
            return ids to mask
        }

        // T5Gemma SentencePiece BPE: добавляем ведущий '▁' (U+2581) и заменяем пробелы на '▁'
        val escaped = "\u2581" + clean.replace(' ', '\u2581')
        val symbols = ArrayList<String>(escaped.length)
        var i = 0
        while (i < escaped.length) {
            val cp = escaped.codePointAt(i)
            val charLen = Character.charCount(cp)
            symbols.add(escaped.substring(i, i + charLen))
            i += charLen
        }

        // Жадное BPE-слияние соседних пар с максимальным score из словаря
        while (symbols.size > 1) {
            var bestIdx = -1
            var bestScore = Float.NEGATIVE_INFINITY
            var bestMerged: String? = null

            for (j in 0 until symbols.size - 1) {
                val merged = symbols[j] + symbols[j + 1]
                val id = pieceToId[merged]
                if (id != null) {
                    val sc = pieceScores[id]
                    if (sc > bestScore) {
                        bestScore = sc
                        bestIdx = j
                        bestMerged = merged
                    }
                }
            }
            if (bestIdx < 0 || bestMerged == null) break
            symbols[bestIdx] = bestMerged
            symbols.removeAt(bestIdx + 1)
        }

        // Преобразование символов в token IDs с byte_fallback (<0xXX>)
        var outPos = 0
        val limit = maxLength - 1 // резервируем последний слот под <eos>
        for (sym in symbols) {
            if (outPos >= limit) break
            val direct = pieceToId[sym]
            if (direct != null) {
                ids[outPos] = direct
                mask[outPos] = 1
                outPos++
            } else {
                val utf8 = sym.toByteArray(Charsets.UTF_8)
                for (b in utf8) {
                    if (outPos >= limit) break
                    val bt = byteTokens[b.toInt() and 0xFF]
                    ids[outPos] = if (bt >= 0) bt else unkId
                    mask[outPos] = 1
                    outPos++
                }
            }
        }

        ids[outPos] = eosId
        mask[outPos] = 1
        return ids to mask
    }

    companion object {
        private const val HEX = "0123456789ABCDEF"

        fun load(file: File): SentencePieceBpeTokenizer {
            val data = file.readBytes()
            val scores = ArrayList<Float>(256_000)
            val pieceToId = HashMap<String, Int>(350_000)
            val byteTokens = IntArray(256) { -1 }

            var nextId = 0
            var pos = 0
            val len = data.size
            while (pos < len) {
                val tag = readVarint(data, pos)
                val fieldNum = (tag.value ushr 3).toInt()
                val wireType = (tag.value and 0x7L).toInt()
                pos = tag.nextPos

                if (fieldNum == 1 && wireType == 2) {
                    val msgLen = readVarint(data, pos)
                    val msgBytes = msgLen.value.toInt().coerceAtLeast(0)
                    val end = (msgLen.nextPos + msgBytes).coerceAtMost(len)
                    val parsed = parseSentencePiece(data, msgLen.nextPos, end)
                    val id = nextId++
                    scores.add(parsed.score)
                    if (parsed.piece.isNotEmpty() && !pieceToId.containsKey(parsed.piece)) {
                        pieceToId[parsed.piece] = id
                    }
                    if (parsed.piece.length == 6 && parsed.piece.startsWith("<0x") && parsed.piece.endsWith(">")) {
                        val hi = HEX.indexOf(parsed.piece[3].uppercaseChar())
                        val lo = HEX.indexOf(parsed.piece[4].uppercaseChar())
                        if (hi >= 0 && lo >= 0) {
                            byteTokens[(hi shl 4) or lo] = id
                        }
                    }
                    pos = end
                } else {
                    pos = skipField(data, pos, wireType, len)
                }
            }

            val scoreArray = FloatArray(scores.size) { scores[it] }
            val padId = pieceToId["<pad>"] ?: 0
            val eosId = pieceToId["<eos>"] ?: 1
            val unkId = pieceToId["<unk>"] ?: 3
            return SentencePieceBpeTokenizer(
                pieceToId = pieceToId,
                pieceScores = scoreArray,
                byteTokens = byteTokens,
                padId = padId,
                eosId = eosId,
                unkId = unkId
            )
        }

        private data class VarintRes(val value: Long, val nextPos: Int)
        private data class ParsedPiece(val piece: String, val score: Float)

        private fun parseSentencePiece(data: ByteArray, start: Int, end: Int): ParsedPiece {
            var pos = start
            var piece = ""
            var score = 0f
            while (pos < end) {
                val tag = readVarint(data, pos)
                val fieldNum = (tag.value ushr 3).toInt()
                val wireType = (tag.value and 0x7L).toInt()
                pos = tag.nextPos
                when {
                    fieldNum == 1 && wireType == 2 -> {
                        val strLen = readVarint(data, pos)
                        val strStart = strLen.nextPos
                        val strEnd = (strStart + strLen.value.toInt().coerceAtLeast(0)).coerceAtMost(end)
                        if (strEnd > strStart) {
                            piece = String(data, strStart, strEnd - strStart, Charsets.UTF_8)
                        }
                        pos = strEnd
                    }
                    fieldNum == 2 && wireType == 5 -> {
                        if (pos + 4 <= end) {
                            score = ByteBuffer.wrap(data, pos, 4).order(ByteOrder.LITTLE_ENDIAN).float
                        }
                        pos = (pos + 4).coerceAtMost(end)
                    }
                    else -> pos = skipField(data, pos, wireType, end)
                }
            }
            return ParsedPiece(piece, score)
        }

        private fun readVarint(data: ByteArray, start: Int): VarintRes {
            var result = 0L
            var shift = 0
            var pos = start
            while (pos < data.size && shift < 64) {
                val b = data[pos++].toInt() and 0xFF
                result = result or ((b and 0x7F).toLong() shl shift)
                if ((b and 0x80) == 0) break
                shift += 7
            }
            return VarintRes(result, pos)
        }

        private fun skipField(data: ByteArray, pos: Int, wireType: Int, limit: Int): Int {
            return when (wireType) {
                0 -> readVarint(data, pos).nextPos.coerceAtMost(limit)
                1 -> (pos + 8).coerceAtMost(limit)
                2 -> {
                    val l = readVarint(data, pos)
                    (l.nextPos + l.value.toInt().coerceAtLeast(0)).coerceAtMost(limit)
                }
                5 -> (pos + 4).coerceAtMost(limit)
                else -> limit
            }
        }
    }
}
