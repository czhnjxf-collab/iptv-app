package com.iptv.player

import com.iptv.player.data.M3uParser
import com.iptv.player.data.Parsed
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.BufferedReader
import java.io.StringReader

class M3uSampleTest {
    private val sample = """#EXTM3U x-tvg-url="http://epg.example/guide.xml.gz"
#EXTINF:-1 tvg-id="beINSports1.qa" tvg-name="beIN Sports 1 HD" tvg-logo="https://i.imgur.com/abc123.png" group-title="Sports | رياضة",beIN Sports 1 HD
http://srv.example:8080/live/user/pass/1001.ts
#EXTINF:-1 tvg-id="" tvg-name="MBC 1" tvg-logo="http://logo.example/mbc1.png?x=1&amp;y=2" group-title="Arabic",MBC 1
http://srv.example:8080/live/user/pass/1002.m3u8
#EXTINF:-1 tvg-name="Al Jazeera" tvg-logo="//cdn.example/aj.png" group-title="News",
http://srv.example/aj.m3u8
#EXTINF:-1 group-title="Movies" tvg-logo="data:image/png;base64,AAAA",Inception (2010)
http://srv.example/movie/u/p/55.mp4
#EXTINF:-1 tvg-logo="logos/relative.png",No Group, Comma Name
http://srv.example/x.m3u8
"""
    @Test fun realWorldSample() {
        val out = ArrayList<Parsed>()
        runBlocking { M3uParser.parse(BufferedReader(StringReader(sample))) { out.addAll(it) } }
        assertEquals(5, out.size)
        assertEquals("beIN Sports 1 HD", out[0].name)
        assertEquals("https://i.imgur.com/abc123.png", out[0].logo)
        assertEquals("Sports | رياضة", out[0].group)
        assertEquals("http://logo.example/mbc1.png?x=1&y=2", out[1].logo)
        assertEquals("Al Jazeera", out[2].name)            // name falls back to tvg-name
        assertEquals("https://cdn.example/aj.png", out[2].logo)
        assertEquals("News", out[2].group)
        assertNull(out[3].logo)                             // data: URI rejected
        assertEquals(1, out[3].kind)                        // movie
        assertEquals("Inception (2010)", out[3].name)
        assertNull(out[4].logo)
        assertEquals("No Group, Comma Name", out[4].name)
        out.forEachIndexed { i, p -> println("PARSED[$i] name='${p.name}' logo=${p.logo} group='${p.group}' kind=${p.kind}") }
    }
}
