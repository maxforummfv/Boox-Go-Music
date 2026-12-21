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
    @Test fun compactPhonePortraitPreservesReaders() {
        for((w,h) in listOf(360f to 760f, 384f to 800f, 412f to 915f, 480f to 960f, 320f to 480f)) {
            val plan=nowLayout(w,h)
            assertTrue("$w x $h should be compact",plan.compactPortrait)
            assertFalse(plan.twoPane)
            assertTrue(plan.cover in 64f..106f)
        }
        for((w,h) in listOf(480f to 640f, 632f to 840f, 768f to 1024f, 840f to 632f, 800f to 360f))
            assertFalse("$w x $h should keep regular layout",nowLayout(w,h).compactPortrait)
        assertEquals(217.44f,nowLayout(632f,840f).cover,.02f)
    }
    @Test fun compactPlayerRespectsMeasuredViewport() {
        for(viewport in listOf(300,480,600,760,800,915,1600)){
            val header=55; val footer=61; val body=viewport-header-footer
            val player=compactPlayerHeightLimit(body,header,footer)
            assertTrue(player>=0)
            assertTrue(player<=body)
            assertTrue((header+player)*5<=viewport*2)
            assertTrue(body-player>=viewport*3/5-footer)
        }
        assertEquals(0,compactPlayerHeightLimit(0,55,61))
    }
    @Test fun eqPresetsAndInterpolation() {
        val pop=soundPresets.first{it.key=="pop"}.curve()
        assertEquals(300,pop.gainAt(60))
        assertEquals(100,pop.gainAt(1500))
        assertEquals(300,pop.gainAt(14000))
        assertTrue(pop.gainAt(230) in 100..300)
        assertEquals(pop,SoundCurve.decode(pop.encode()))
        assertNull(SoundCurve.decode("broken"))
        assertEquals(5,soundPresets.map{it.curve().points}.distinct().size)
    }
    @Test fun basicAndAdvancedUseSameCurve() {
        val flat=soundPresets.first().curve()
        val basic=flat.withBasic(0,5).withBasic(1,2)
        assertEquals(listOf(5,2,0),basic.basicValues())
        val bands=listOf(60,230,910,3600,14000)
        val custom=basic.withBand(bands,910,-300,-1500,1500)
        assertEquals(-300,custom.gainAt(910))
        assertEquals(basic.gainAt(60),custom.gainAt(60))
        assertEquals("custom",custom.name)
        assertEquals(custom,SoundCurve.decode(custom.encode()))
    }
    @Test fun automaticHeadroom() {
        assertEquals(-6,safePreamp(0,listOf(-200,550,200)))
        assertEquals(-8,safePreamp(-8,listOf(500,0)))
        assertEquals(0,safePreamp(0,listOf(-400,0)))
        assertEquals(-15,safePreamp(0,listOf(1500)))
    }
    @Test fun discretePlaybackMotion() {
        assertEquals(0,playbackPhase(999,false))
        assertEquals(1,playbackPhase(1000,false))
        assertEquals(1,playbackPhase(1999,false))
        assertEquals(0,playbackPhase(12000,false))
    }
}
