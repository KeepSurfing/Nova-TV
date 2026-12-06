package dev.plume

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.KeyEvent
import android.view.View
import java.time.Duration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 0.12.0: the Quality Lab says where every figure comes from, claims nothing it cannot show and exports nothing private. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-w960dp-h540dp-land-television-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NovaLabTest {
    @Test fun percentilesAreTakenFromTheSortedFrameTimes() {
        val times=FloatArray(100) {(it+1).toFloat()}
        val s=FrameStats.of(times,100,16.7f)
        assertEquals(100,s.frames);assertEquals(84,s.slow)
        assertEquals(50f,s.p50,1f);assertEquals(90f,s.p90,1f);assertEquals(95f,s.p95,1f);assertEquals(99f,s.p99,1f);assertEquals(100f,s.worst,0f)
        assertEquals(.84f,s.jank,.001f)
        val none=FrameStats.of(FloatArray(4),0,16.7f)
        assertEquals(0,none.frames);assertEquals(0f,none.jank,0f);assertTrue(none.describe().startsWith("0 images"))
    }

    @Test fun anExportCarriesNoAddressNoMailNoKeyAndNoTitle() {
        val dirty="Image https://image.tmdb.org/t/p/original/abcdef.jpg et jean@example.org et jeton eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9abcdef1234567890 ok"
        val clean=LabExport.sanitize(dirty)
        assertFalse(clean.contains("tmdb.org"));assertFalse(clean.contains("example.org"));assertFalse(clean.contains("eyJhbGci"))
        assertTrue(clean.contains("[adresse]") && clean.contains("[courriel]") && clean.contains("[secret]"))
        assertTrue("short words and numbers stay",LabExport.sanitize("3840 × 2160 · 60 Hz · MediaCodec").contains("3840 × 2160 · 60 Hz"))
        val report=LabExport.report("9.9",listOf(LabSection.SCREEN to listOf(LabRow("A","https://x.example/y",Provenance.ANDROID_API))),true)
        assertTrue(report.contains("[API Android]"));assertFalse(report.contains("x.example"))
    }

    @Test fun theGridPatternAlternatesEveryPixelAndTheRampRunsFromBlackToWhite() {
        fun render(kind:String):Bitmap {
            val b=Bitmap.createBitmap(64,32,Bitmap.Config.ARGB_8888);LabPatterns.draw(kind,Canvas(b),64,32);return b
        }
        val grid=render("grid")
        assertEquals(android.graphics.Color.WHITE,grid.getPixel(0,0));assertEquals(android.graphics.Color.BLACK,grid.getPixel(1,0))
        assertEquals(android.graphics.Color.BLACK,grid.getPixel(0,1));assertEquals(android.graphics.Color.WHITE,grid.getPixel(1,1))
        val ramp=render("ramp")
        assertTrue(android.graphics.Color.red(ramp.getPixel(1,2))<20 && android.graphics.Color.red(ramp.getPixel(62,2))>235)
        assertEquals(3840,LabPatterns.width);assertEquals(2160,LabPatterns.height)
        assertEquals(4,LabPatterns.names.size)
    }

    private fun lab(block:(NovaHomeActivity)->Unit) {
        val ctrl=Robolectric.buildActivity(NovaHomeActivity::class.java).setup()
        try {
            val a=ctrl.get()
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(500))
            block(a)
        } finally {ctrl.pause().stop().destroy()}
    }

    @Test fun everySectionAnswersWithASourceForEachRowAndNothingPrivate() = lab {a->
        val examples=NovaDemo.feed(a,"cinema",emptySet()).items
        a.feed=NovaFeed(examples.take(4),ListingStatus.READY)
        val titles=examples.map {it.title}.filter {it.length>4}
        for(section in LabSection.entries) {
            val rows=NovaLab.rows(a,section)
            assertTrue("${section.name} has rows",rows.isNotEmpty())
            for(r in rows) {
                assertTrue("${section.name}/${r.name} is empty",r.name.isNotBlank() && r.value.isNotBlank())
                val text=r.name+" "+r.value
                assertFalse("${r.name}: an address",Regex("https?://").containsMatchIn(text))
                for(title in titles) assertFalse("${r.name} shows a title",text.contains(title))
            }
        }
        val all=LabExport.report(novaVersion,NovaLab.all(a),true)
        for(title in titles) assertFalse("the export shows a title",all.contains(title))
        assertTrue(all.contains("[API Android]") && all.contains("[ADB seulement]"))
    }

    @Test fun theScreenNeverClaimsUhdFromTheWindowAndSaysWhereTheCompositorCanBeRead() = lab {a->
        val rows=NovaLab.rows(a,LabSection.SCREEN)
        assertTrue(rows.any {it.source==Provenance.WINDOW})
        assertTrue(rows.any {it.source==Provenance.ADB_ONLY && it.value.contains("SurfaceFlinger")})
        assertTrue(rows.none {it.value.contains("UHD") && it.source==Provenance.WINDOW})
        val video=NovaLab.rows(a,LabSection.VIDEO)
        assertTrue("a capability is not evidence of a title",video.any {it.value.contains("preuve") || it.value.contains("evidence")})
        assertTrue(video.any {it.name.contains("applications") && it.value.contains("non observable")})
    }

    @Test fun theLabPageOpensAndEveryTabIsReachable() = lab {a->
        for(section in LabSection.entries) {
            a.go("diag:"+section.key);shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(400))
            assertNotNull(section.key,a.ui.findViewWithTag<View>("diag:"+section.key))
            assertNotNull("${section.key} lists something",a.ui.findViewWithTag<View>("diag-line:0"))
            val root=a.window.decorView
            val bitmap=Bitmap.createBitmap(root.width,root.height,Bitmap.Config.ARGB_8888)
            root.draw(Canvas(bitmap))
            java.io.File("build/reports/nova-qa").apply {mkdirs()}.resolve("lab-"+section.key.substringAfter('-')+".png").outputStream().use {bitmap.compress(Bitmap.CompressFormat.PNG,100,it)}
            bitmap.recycle()
        }
    }

    @Test fun aPatternOpensOverThePageAndBackClosesIt() = lab {a->
        a.go("diag:lab-tests");shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(400))
        a.labSurface.pattern(1);assertTrue(a.labSurface.open)
        a.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_DPAD_RIGHT))
        assertTrue("right changes the pattern and keeps it open",a.labSurface.open)
        a.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_BACK))
        assertFalse(a.labSurface.open)
    }

    @Test fun theMeterEndsAndKeepsItsResultInMemoryOnly() = lab {a->
        a.go("diag:lab-perf");shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(400))
        a.lab.measure(2_000)
        assertTrue(a.lab.measuring)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(2_500))
        assertFalse(a.lab.measuring);assertNotNull(a.lab.last)
    }
}
