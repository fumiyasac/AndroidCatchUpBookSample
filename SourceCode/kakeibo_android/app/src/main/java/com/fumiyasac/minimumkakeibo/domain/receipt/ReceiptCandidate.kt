package com.fumiyasac.minimumkakeibo.domain.receipt

import com.fumiyasac.minimumkakeibo.domain.ledger.YearMonthDay

/**
 * OCR で読み取った行から組み立てる「レシートの候補」。
 * 判定できない欄は null のまま返し、View 側で手入力に戻せるようにする。
 */
data class ReceiptCandidate(
    val shopName: String?,
    val date: YearMonthDay?,
    /** 税込合計（円）。小計・お預り・お釣りは除外。 */
    val amount: Long?
)

/**
 * OCR 結果の文字列行 → ReceiptCandidate。純粋関数。
 * OS 側の OCR（Vision / ML Kit）はこの関数の上流にあり、本関数は画像にも端末 API にも依存しない。
 * iOS 側 ReceiptCandidateExtractor と同じ結果を返すよう、同じ正規表現・同じ優先順位で実装。
 */
object ReceiptCandidateExtractor {

    /** 合計金額の候補から除外するキーワード。ledger-test-cases.json の excludedKeywords と一致。 */
    val excludedKeywords: List<String> = listOf("お預り", "お釣り", "小計")

    private val totalKeywords: List<String> = listOf("税込合計", "合計", "計")

    private val datePatternJa = Regex("""(\d{4})年\s*(\d{1,2})月\s*(\d{1,2})日""")
    private val datePatternSlashOrDash = Regex("""(\d{4})[/.\-](\d{1,2})[/.\-](\d{1,2})""")
    private val dateLikePattern = Regex("""\d{4}(年|[/.\-])\d{1,2}""")
    // `1,200円` `¥1,200` に対応。日付の "2027" などを誤検出しないよう、¥/￥ prefix か 円 suffix を必須にする。
    private val yenPattern = Regex("""(?:[¥￥]\s*([\d,]+)|([\d,]+)\s*円)""")

    fun extract(lines: List<String>): ReceiptCandidate {
        val trimmed = lines.map { it.trim() }.filter { it.isNotEmpty() }
        val date = findDate(trimmed)
        val amount = findAmount(trimmed)
        val dateIndex = trimmed.indexOfFirst { dateLikePattern.containsMatchIn(it) }
        val shop = findShopName(trimmed, dateIndex)
        return ReceiptCandidate(shop, date, amount)
    }

    private fun findDate(lines: List<String>): YearMonthDay? {
        for (line in lines) {
            val ja = datePatternJa.find(line)
            if (ja != null) return parseGroups(ja)
            val slash = datePatternSlashOrDash.find(line)
            if (slash != null) return parseGroups(slash)
        }
        return null
    }

    private fun parseGroups(match: MatchResult): YearMonthDay? {
        val y = match.groupValues.getOrNull(1)?.toIntOrNull() ?: return null
        val m = match.groupValues.getOrNull(2)?.toIntOrNull() ?: return null
        val d = match.groupValues.getOrNull(3)?.toIntOrNull() ?: return null
        return YearMonthDay(y, m, d)
    }

    private fun findAmount(lines: List<String>): Long? {
        val candidates = lines.filter { line ->
            excludedKeywords.none { line.contains(it) }
        }
        for (keyword in totalKeywords) {
            for (line in candidates) {
                if (line.contains(keyword)) {
                    parseYen(line)?.let { return it }
                }
            }
        }
        for (line in candidates) {
            parseYen(line)?.let { return it }
        }
        return null
    }

    private fun parseYen(line: String): Long? {
        for (match in yenPattern.findAll(line)) {
            // どちらかのキャプチャ (¥前置 or 円後置) が一致する
            val raw = match.groupValues.getOrNull(1)?.takeIf { it.isNotEmpty() }
                ?: match.groupValues.getOrNull(2)?.takeIf { it.isNotEmpty() }
                ?: continue
            val digits = raw.filter { it.isDigit() }
            val value = digits.toLongOrNull() ?: continue
            if (value > 0) return value
        }
        return null
    }

    private fun findShopName(lines: List<String>, dateIndex: Int): String? {
        lines.forEachIndexed { i, line ->
            if (i == dateIndex) return@forEachIndexed
            if (dateLikePattern.containsMatchIn(line)) return@forEachIndexed
            if (parseYen(line) != null) return@forEachIndexed
            if (excludedKeywords.any { line.contains(it) }) return@forEachIndexed
            if (line.length > 20) return@forEachIndexed
            return line
        }
        return null
    }
}
