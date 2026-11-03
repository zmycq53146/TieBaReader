package com.tiebareader.app.core.model

object TiebaEmoticon {
    private const val CLIENT_BASE = "https://tb2.bdstatic.com/tb/editor/images/client/"
    private const val FACE_BASE = "https://tb2.bdstatic.com/tb/editor/images/face/"
    private const val PACK_BASE = "https://tb2.bdstatic.com/tb/editor/images/"

    private data class Pack(val prefix: String, val directory: String, val extension: String)

    private val packs = listOf(
        Pack("bearchildren_", "bearchildren", "gif"),
        Pack("tiexing_", "tiexing", "gif"),
        Pack("ali_", "ali", "gif"),
        Pack("llb_", "luoluobu", "gif"),
        Pack("xyj_", "xyj", "gif"),
        Pack("ltn_", "lt", "gif"),
        Pack("bfmn_", "bfmn", "gif"),
        Pack("pczxh_", "zxh", "gif"),
        Pack("t_", "tsj", "gif"),
        Pack("wdj_", "wdj", "png"),
        Pack("lxs_", "lxs", "gif"),
        Pack("B_", "bobo", "gif"),
        Pack("yz_", "shadow", "gif"),
        Pack("w_", "ldw", "gif"),
        Pack("10th_", "10th", "gif"),
        Pack("sdxl_", "jd", "gif"),
        Pack("j_", "jd", "gif"),
    ).sortedByDescending { it.prefix.length }

    private val nameToIndex = linkedMapOf(
        "呵呵" to 1,
        "哈哈" to 2,
        "吐舌" to 3,
        "啊" to 4,
        "酷" to 5,
        "怒" to 6,
        "开心" to 7,
        "汗" to 8,
        "泪" to 9,
        "黑线" to 10,
        "鄙视" to 11,
        "不高兴" to 12,
        "真棒" to 13,
        "钱" to 14,
        "疑问" to 15,
        "阴险" to 16,
        "吐" to 17,
        "咦" to 18,
        "委屈" to 19,
        "花心" to 20,
        "呼~" to 21,
        "笑眼" to 22,
        "冷" to 23,
        "太开心" to 24,
        "滑稽" to 25,
        "勉强" to 26,
        "狂汗" to 27,
        "乖" to 28,
        "睡觉" to 29,
        "惊哭" to 30,
        "升起" to 31,
        "生气" to 31,
        "惊讶" to 32,
        "喷" to 33,
        "爱心" to 34,
        "心碎" to 35,
        "玫瑰" to 36,
        "礼物" to 37,
        "彩虹" to 38,
        "星星月亮" to 39,
        "太阳" to 40,
        "钱币" to 41,
        "灯泡" to 42,
        "茶杯" to 43,
        "蛋糕" to 44,
        "音乐" to 45,
        "haha" to 46,
        "胜利" to 47,
        "大拇指" to 48,
        "弱" to 49,
        "OK" to 50,
        "吃瓜" to 86,
    )

    data class PickerItem(val name: String, val imageUrl: String)

    val pickerItems: List<PickerItem> by lazy {
        nameToIndex.entries
            .filterNot { (name, _) -> name == "升起" }
            .mapNotNull { (name, index) ->
                classicUrl(index)?.let { PickerItem(name, it) }
            }
    }

    fun insertionText(name: String): String = "#(${normalize(name)})"

    private val namesByIndex: Map<Int, String> = nameToIndex.entries
        .groupBy({ it.value }, { it.key })
        .mapValues { it.value.first() }

    private val classicIndexPattern = Regex("""(?:image_emoticon|i_f)[_ ]?(\d+)""", RegexOption.IGNORE_CASE)
    private val bubblePackPattern = Regex("""^b_?\d+$""", RegexOption.IGNORE_CASE)
    private val inlinePattern = Regex("""\[([^\[\]]{1,8})\]|#\(([^()]{1,8})\)""")

    fun expandText(text: String): List<ContentBlock> {
        if (text.isEmpty()) return emptyList()
        val result = mutableListOf<ContentBlock>()
        var last = 0
        for (match in inlinePattern.findAll(text)) {
            val name = match.groupValues[1].ifEmpty { match.groupValues[2] }
            if (!isKnown(name)) continue
            if (match.range.first > last) result += ContentBlock.Text(text.substring(last, match.range.first))
            result += ContentBlock.Emoticon(code = name, name = name)
            last = match.range.last + 1
        }
        if (last == 0) return listOf(ContentBlock.Text(text))
        if (last < text.length) result += ContentBlock.Text(text.substring(last))
        return result
    }

    private fun isKnown(name: String): Boolean {
        val value = normalize(name)
        return value.isNotEmpty() && (nameToIndex.containsKey(value) || classicIndex(value) != null)
    }

    fun imageUrl(emoticon: ContentBlock.Emoticon): String? {
        val explicit = emoticon.imageUrl?.trim().orEmpty()
        if (explicit.startsWith("http://", true) || explicit.startsWith("https://", true) || explicit.startsWith("//")) {
            return explicit
        }
        val code = normalize(emoticon.code)
        val name = normalize(emoticon.name.orEmpty())
        resolve(code)?.let { return it }
        if (name.isNotEmpty()) resolve(name)?.let { return it }
        return null
    }

    fun label(emoticon: ContentBlock.Emoticon): String {
        val name = normalize(emoticon.name.orEmpty()).takeIf { it.isNotEmpty() }
        val code = normalize(emoticon.code)
        val display = name
            ?: classicIndex(code)?.let { namesByIndex[it] }
            ?: if (code.isEmpty()) "" else code
        if (display.isEmpty()) return ""
        if (name == null && (packUrl(code) != null || display.startsWith("http", true))) return "[表情]"
        return "[$display]"
    }

    private fun resolve(raw: String): String? {
        if (raw.startsWith("http://", true) || raw.startsWith("https://", true) || raw.startsWith("//")) {
            return raw
        }
        if (raw.startsWith("i_f", true)) {
            val number = raw.drop(3).toIntOrNull()
            if (number != null) return "$FACE_BASE${raw.lowercase()}.png"
        }
        classicIndex(raw)?.let { classicUrl(it)?.let { url -> return url } }
        packUrl(raw)?.let { return it }
        nameToIndex[raw]?.let { classicUrl(it)?.let { url -> return url } }
        return null
    }

    private fun classicIndex(value: String): Int? {
        if (value.equals("image_emoticon", true)) return 1
        if (value.isNotEmpty() && value.all(Char::isDigit)) return value.toIntOrNull()
        return classicIndexPattern.find(value)?.groupValues?.get(1)?.toIntOrNull()
    }

    private fun classicUrl(index: Int): String? = when (index) {
        1 -> "${CLIENT_BASE}image_emoticon.png"
        in 2..50 -> "${CLIENT_BASE}image_emoticon$index.png"
        in 51..61 -> "${FACE_BASE}i_f$index.gif"
        in 62..124 -> "${CLIENT_BASE}image_emoticon$index.png"
        else -> null
    }

    private fun packUrl(code: String): String? {
        if (bubblePackPattern.matches(code)) return "${PACK_BASE}qpx_n/$code.gif"
        val pack = packs.firstOrNull { code.startsWith(it.prefix) } ?: return null
        return "${PACK_BASE}${pack.directory}/$code.${pack.extension}"
    }

    private fun normalize(raw: String): String {
        var value = raw.trim()
        if (value.startsWith("#(") && value.endsWith(")")) {
            value = value.substring(2, value.length - 1).trim()
        }
        while (value.length > 2 && value.startsWith("[") && value.endsWith("]")) {
            value = value.substring(1, value.length - 1).trim()
        }
        return value
    }
}
