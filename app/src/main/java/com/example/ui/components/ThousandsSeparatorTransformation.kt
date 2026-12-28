package com.example.ui.components

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation

/**
 * Formats a pure-digit string with dot thousands separators (e.g. "25000" -> "25.000")
 * while keeping accurate bidirectional cursor mapping during typing, deleting, and pasting.
 */
class ThousandsSeparatorTransformation(
    private val separator: Char = '.'
) : VisualTransformation {

    override fun filter(text: AnnotatedString): TransformedText {
        val result = formatWithMapping(text.text, separator)
        return TransformedText(
            text = AnnotatedString(result.formatted),
            offsetMapping = object : OffsetMapping {
                override fun originalToTransformed(offset: Int): Int {
                    val safe = offset.coerceIn(0, result.originalToTransformed.lastIndex)
                    return result.originalToTransformed[safe]
                }

                override fun transformedToOriginal(offset: Int): Int {
                    val safe = offset.coerceIn(0, result.transformedToOriginal.lastIndex)
                    return result.transformedToOriginal[safe]
                }
            }
        )
    }

    internal data class MappedFormat(
        val formatted: String,
        val originalToTransformed: IntArray,
        val transformedToOriginal: IntArray
    )

    companion object {
        internal fun formatWithMapping(rawText: String, separator: Char = '.'): MappedFormat {
            val len = rawText.length
            if (len == 0) {
                return MappedFormat(
                    formatted = "",
                    originalToTransformed = intArrayOf(0),
                    transformedToOriginal = intArrayOf(0)
                )
            }

            val sepCount = (len - 1) / 3
            val totalLen = len + sepCount
            val sb = StringBuilder(totalLen)
            val origToTrans = IntArray(len + 1)
            val transToOrig = IntArray(totalLen + 1)

            for (i in 0 until len) {
                if (i > 0 && (len - i) % 3 == 0) {
                    transToOrig[sb.length] = i
                    sb.append(separator)
                }
                origToTrans[i] = sb.length
                transToOrig[sb.length] = i
                sb.append(rawText[i])
            }
            origToTrans[len] = sb.length
            transToOrig[sb.length] = len

            return MappedFormat(
                formatted = sb.toString(),
                originalToTransformed = origToTrans,
                transformedToOriginal = transToOrig
            )
        }
    }
}
