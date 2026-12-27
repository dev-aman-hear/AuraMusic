package com.aman.auramusic.online.lyrics.parser

import com.aman.auramusic.online.lyrics.model.*
import org.xml.sax.Attributes
import org.xml.sax.InputSource
import org.xml.sax.helpers.DefaultHandler
import java.io.StringReader
import javax.xml.parsers.SAXParserFactory

internal object DuetTtml {
    private fun millis(raw: String?): Long? {
        val value = raw?.trim() ?: return null
        if (value.endsWith("ms")) return value.dropLast(2).toDoubleOrNull()?.toLong()
        var total = 0.0
        for (part in value.removeSuffix("s").split(':')) total = total * 60 + (part.toDoubleOrNull() ?: return null)
        return if (total.isFinite() && total >= 0) kotlin.math.round(total * 1000).toLong() else null
    }

    private fun Attributes.attr(key: String) = (0 until length)
        .firstOrNull { getQName(it).substringAfterLast(':') == key || getLocalName(it) == key }
        ?.let { getValue(it) }

    fun parse(raw: String, title: String, artist: String, duration: Long): SongLyrics? {
        if (raw.length > 1_000_000 || raw.contains("<!DOCTYPE", true) || raw.contains("<!ENTITY", true)) return null
        val rows = mutableListOf<LyricsLine>()
        val agents = mutableMapOf<String, String>()
        val handler = object : DefaultHandler() {
            var start: Long? = null
            var end: Long? = null
            var voice: String? = null
            var inLine = false
            var depth = 0
            var wordDepth = -1
            var wordStart = 0L
            var wordEnd = 0L
            var wordOffset = 0
            val text = StringBuilder()
            val words = mutableListOf<LyricsWord>()

            override fun startElement(uri: String, local: String, qName: String, a: Attributes) {
                depth++
                require(depth < 96)
                val agent = a.attr("agent")
                when (qName.substringAfterLast(':')) {
                    "agent" -> a.attr("id")?.let { id ->
                        agents[id] = when (a.attr("type")) {
                            "group" -> "v1000"
                            "other" -> "v2000"
                            else -> if (id.matches(Regex("v[0-9]+"))) id else "v" + (agents.size + 1)
                        }
                    }
                    "p" -> {
                        text.clear()
                        words.clear()
                        start = millis(a.attr("begin"))
                        end = millis(a.attr("end"))
                        voice = agent
                        inLine = true
                    }
                    "br" -> if (inLine) text.append(' ')
                    "span" -> if (inLine && wordDepth == -1) {
                        if (voice == null) voice = agent
                        val begin = millis(a.attr("begin")) ?: return
                        wordStart = begin
                        wordEnd = millis(a.attr("end")) ?: begin + 350
                        wordOffset = text.length
                        wordDepth = depth
                    }
                }
            }

            override fun characters(ch: CharArray, offset: Int, length: Int) {
                if (inLine) text.append(ch, offset, length)
            }

            override fun endElement(uri: String, local: String, qName: String) {
                if (depth == wordDepth) {
                    val part = text.substring(wordOffset).trim()
                    if (part.isNotEmpty()) words.add(LyricsWord(part, wordStart, wordEnd))
                    wordDepth = -1
                }
                if (qName.substringAfterLast(':') == "p") {
                    inLine = false
                    val body = text.toString().trim().replace(Regex("\\s+"), " ")
                    val begin = start ?: words.firstOrNull()?.startMs
                    val id = voice?.let { agents[it] ?: it.trim().replace(Regex("\\s+"), "+") }
                    if (body.isNotEmpty() && begin != null) {
                        rows.add(LyricsLine(body, begin, end ?: words.lastOrNull()?.endMs ?: 0L,
                            words.toList(), id?.let { "[$it]" }))
                    }
                }
                depth--
            }
        }
        return runCatching {
            SAXParserFactory.newInstance().newSAXParser().parse(InputSource(StringReader(raw)), handler)
            if (rows.isEmpty()) null else SongLyrics(title, artist, duration, rows.sortedBy { it.startMs },
                isSynced = true, isWordSynced = rows.any { it.words.isNotEmpty() })
        }.getOrNull()
    }
}
