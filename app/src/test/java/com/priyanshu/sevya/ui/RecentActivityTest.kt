package com.priyanshu.sevya.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RecentActivityTest {
    @Test fun newEntriesShowVerbAndRelativeTime() {
        val line = RecentActivity.encode("Read", "Mass_Transfer.pdf", 1_000_000L)
        val item = RecentActivity.parse(line, 1_000_000L + 2 * 60_000L)!!
        assertEquals("Mass_Transfer.pdf", item.title)
        assertEquals("Read · 2 min ago", item.subtitle)
    }

    @Test fun oldEntriesStillShow() {
        val item = RecentActivity.parse("08 Dec, 09:25 PM · Aap: weather", 0L)!!
        assertEquals("Aap: weather", item.title)
        assertEquals("08 Dec, 09:25 PM", item.subtitle)
    }

    @Test fun blankLinesAreIgnored() {
        assertNull(RecentActivity.parse("  ", 0L))
    }

    @Test fun relativeTimeSteps() {
        assertEquals("just now", RecentActivity.relative(1000L, 30_000L))
        assertEquals("1 min ago", RecentActivity.relative(0L, 60_000L))
        assertEquals("3 h ago", RecentActivity.relative(0L, 3 * 3_600_000L + 5L))
        assertEquals("2 d ago", RecentActivity.relative(0L, 2 * 86_400_000L))
        assertEquals("just now", RecentActivity.relative(10_000L, 5_000L))
    }

    @Test fun titleIsCleanedAndShortened() {
        val line = RecentActivity.encode("Asked", "line one\nline\ttwo " + "x".repeat(200), 1L)
        assertEquals(3, line.split('\t').size)
        assertEquals(false, line.contains('\n'))
        assertEquals(80, RecentActivity.parse(line, 1L)!!.title.length)
    }

    @Test fun listKeepsNewestFirstAndCapsAtTwenty() {
        var saved = ""
        for (i in 1..25) saved = RecentActivity.add(saved, RecentActivity.encode("Asked", "item $i", i.toLong()))
        val lines = saved.lines()
        assertEquals(20, lines.size)
        assertEquals("item 25", RecentActivity.parse(lines.first(), 100L)!!.title)
        assertEquals("item 6", RecentActivity.parse(lines.last(), 100L)!!.title)
    }
}
