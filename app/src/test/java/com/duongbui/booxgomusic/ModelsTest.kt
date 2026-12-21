package com.duongbui.booxgomusic

import org.junit.Test
import org.junit.Assert.*

class ModelsTest {
    private val song=Song("1","content://test","Đao Kiếm Như Mộng","Wakin Chau","TVB","Nhạc Hoa","root",223000,"M4A")
    @Test fun accentInsensitiveSearch() {
        assertTrue(matches(song,"dao kiem nhu mong"))
        assertTrue(matches(song,"nhac hoa"))
        assertFalse(matches(song,"nonexistent"))
    }
    @Test fun favoriteTogglesWithoutDuplicates() {
        val a=toggleFavorite(emptySet(),"1")
        assertEquals(setOf("1"),a)
        assertEquals(emptySet<String>(),toggleFavorite(a,"1"))
        assertEquals(setOf("1","2"),toggleFavorite(a,"2"))
    }
    @Test fun durationAndGain() {
        assertEquals("03:43",formatTime(223000))
        assertEquals("1:01:01",formatTime(3661000))
        assertEquals("00:00",formatTime(-1))
        assertEquals(1f,volumeWithPreamp(100,0),0.001f)
        assertEquals(.501f,volumeWithPreamp(100,-6),.002f)
    }
    @Test fun secondAlignedTicks() {
        assertEquals(1000L,nextProgressTick(0L))
        assertEquals(750L,nextProgressTick(1250L))
        assertEquals(50L,nextProgressTick(1999L))
        assertEquals(1000L,nextProgressTick(-1L))
    }
    @Test fun responsiveLayouts() {
        val boox=nowLayout(632f,840f)
        val tablet=nowLayout(768f,1024f)
        val phone=nowLayout(360f,800f)
        val small=nowLayout(320f,480f)
        val landscape=nowLayout(840f,632f)
        assertFalse(boox.twoPane)
        assertFalse(tablet.twoPane)
        assertTrue(tablet.cover<=258f)
        assertFalse(phone.twoPane)
        assertTrue(phone.cover<120)
        assertTrue(small.shortScreen)
        assertTrue(landscape.twoPane)
        assertTrue(landscape.queueWidth>300)
    }
}
