package com.lotta.android.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JellyfinModelsTest {
    @Test fun parsesTrackMetadataAndDuration() {
        val item = JellyfinItem.fromJson(JSONObject("""
            {
              "Id":"track-1","Name":"White Ferrari","Type":"Audio",
              "Album":"Blonde","AlbumId":"album-1","Artists":["Frank Ocean"],
              "RunTimeTicks":2400000000,"IndexNumber":5,
              "ImageTags":{"Primary":"cover-tag"},
              "Genres":["R&B"],"UserData":{"IsFavorite":true}
            }
        """.trimIndent()))
        assertEquals("track-1", item.id)
        assertTrue(item.isTrack)
        assertEquals("Frank Ocean", item.artistLine)
        assertEquals(240.0, item.durationSeconds, 0.001)
        assertTrue(item.isFavorite)
        assertEquals("album-1", item.albumId)
    }

    @Test fun lyricCursorUsesLastStartedLine() {
        val lyrics = JellyfinLyrics(listOf(
            JellyfinLyricLine("First", 0.0),
            JellyfinLyricLine("Second", 4.5),
            JellyfinLyricLine("Third", 9.0)
        ))
        assertEquals(0, lyrics.currentLine(2.0))
        assertEquals(1, lyrics.currentLine(5.0))
        assertEquals(2, lyrics.currentLine(9.2))
        assertTrue(lyrics.isSynchronized)
    }

    @Test fun parsesLrcMultipleTimestampsAndFractions() {
        val parsed = LRCLibClient().parseLrc("""
            [ar:Artist]
            [00:01.20][00:02.5]Repeated lyric
            [01:03,250]Next lyric
        """.trimIndent())
        assertEquals(3, parsed.size)
        assertEquals("Repeated lyric", parsed[0].text)
        assertEquals(1.2, parsed[0].startSeconds!!, 0.001)
        assertEquals(2.5, parsed[1].startSeconds!!, 0.001)
        assertEquals(63.25, parsed[2].startSeconds!!, 0.001)
    }

    @Test fun unsynchronizedLyricsHaveNoActiveLine() {
        val lyrics = JellyfinLyrics(listOf(JellyfinLyricLine("Verse", null)))
        assertFalse(lyrics.isSynchronized)
        assertNull(lyrics.currentLine(10.0))
    }
}
