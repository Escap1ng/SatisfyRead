package com.satisfyread.app.core.text

import java.nio.ByteBuffer
import java.nio.CharBuffer
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction

/**
 * 读取前 4KB 采样做严格 UTF-8 校验，失败回退 GB18030（覆盖 GBK/GB2312 常见中文 TXT）。
 */
object TextEncoding {

    private const val SAMPLE_SIZE = 4096
    private const val GB18030 = "GB18030"

    data class Decoded(val text: String, val charsetName: String)

    fun decode(bytes: ByteArray): Decoded {
        if (bytes.isEmpty()) return Decoded("", "UTF-8")
        val hasUtf8Bom = bytes.size >= 3 &&
            bytes[0] == 0xEF.toByte() &&
            bytes[1] == 0xBB.toByte() &&
            bytes[2] == 0xBF.toByte()
        val payload = if (hasUtf8Bom) bytes.copyOfRange(3, bytes.size) else bytes
        if (payload.isEmpty()) return Decoded("", "UTF-8")
        val sample = payload.copyOf(minOf(payload.size, SAMPLE_SIZE))
        val isUtf8 = hasUtf8Bom || isValidUtf8Sample(sample)
        return if (isUtf8) {
            Decoded(String(payload, Charsets.UTF_8), "UTF-8")
        } else {
            Decoded(String(payload, Charset.forName(GB18030)), GB18030)
        }
    }

    private fun isValidUtf8Sample(sample: ByteArray): Boolean {
        val decoder = Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
        // 3 参 decode 不抛异常：畸形序列由返回值 CoderResult 报告；
        // endOfInput=false 允许样本恰好截断在多字节字符中间（UNDERFLOW 不算错误）。
        val result = decoder.decode(ByteBuffer.wrap(sample), CharBuffer.allocate(sample.size + 4), false)
        return !result.isError
    }
}
