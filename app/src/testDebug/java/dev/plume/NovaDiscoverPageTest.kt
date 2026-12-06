package dev.plume

import android.os.Looper
import android.view.View
import dev.plume.discover.*
import java.time.Duration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 0.13.0: the Discover screen. Names here are test labels; the production source holds none. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-w960dp-h540dp-land-television-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NovaDiscoverPageTest {
    private fun program(pkg:String,id:String,title:String)=NovaProgram(pkg,id,title,NovaProgram.Source.WATCH_NEXT,contentId=id,duration=1000,position=500)
    private fun <T> run(block:(NovaHomeActivity,()->Unit)->T):T {
        val ctrl=Robolectric.buildActivity(NovaHomeActivity::class.java).setup()
        try {
            val a=ctrl.get();val clock=shadowOf(Looper.getMainLooper());clock.idleFor(Duration.ofMillis(500))
            return block(a) {clock.idleFor(Duration.ofMillis(500))}
        } finally {ctrl.pause().stop().destroy()}
    }
    private fun View.has(tag:String)=findViewWithTag<View>(tag)!=null
    private val profiles=listOf(mapOf(ProviderId.PRIME to "Alice P",ProviderId.NETFLIX to "Alice N"),mapOf(ProviderId.PRIME to "Bruno P",ProviderId.NETFLIX to "Bruno N"))

    @Test fun discoverIsOffByDefaultAndAsksBeforeAnythingIsKept() = run {a,settle->
        assertFalse(a.prefs.getBoolean("discover",false))
        a.go("settings:discover");settle()
        assertTrue(a.ui.has("discover:on"));assertFalse(a.ui.has("discover:save"))
        assertEquals("nothing is collected while it is off",0,a.discover.observe(listOf(program("com.netflix.ninja","x","Titre"))))
    }
    @Test fun turningItOnShowsTheHouseholdForm() = run {a,settle->
        a.go("settings:discover");settle();a.ui.findViewWithTag<View>("discover:on")!!.performClick();settle()
        assertTrue(a.prefs.getBoolean("discover",false))
        for(tag in listOf("discover:name:0","discover:name:1","discover:profile:0:prime","discover:profile:0:netflix","discover:profile:1:prime","discover:profile:1:netflix","discover:save"))
            assertTrue(tag,a.ui.has(tag))
    }
    @Test fun anObservedResumeStaysToAssignUntilTheHouseholdChooses() = run {a,settle->
        a.discover.enable(true);a.discover.saveHousehold(listOf("Alice","Bruno"),profiles)
        assertEquals(2,a.discover.observe(listOf(program("com.netflix.ninja","n1","Film N"),program("com.amazon.amazonvideo.livingroom","p1","Film P"),program("com.other","o1","Autre"))))
        assertEquals("a second read adds nothing",0,a.discover.observe(listOf(program("com.netflix.ninja","n1","Film N"))))
        val alice=a.discover.household!!.members[0].id
        assertTrue(a.discover.data.store.open(alice).events().isEmpty())
        a.go("settings:discover");settle()
        val inbox=a.discover.data.store.unattributed()
        assertEquals(2,inbox.size);assertTrue(inbox.all {it.attribution==Attribution.UNKNOWN && it.member==null})
        a.discover.assign(inbox.first {it.provider==ProviderId.NETFLIX}.id,alice,false)
        a.discover.select(alice.value);a.go("settings:discover");settle()
        val mine=a.discover.data.store.open(alice).events()
        assertEquals(1,mine.size);assertEquals(Attribution.EXPLICIT_USER_ASSIGNMENT,mine[0].attribution)
        assertTrue("the title is on Alice's Netflix column",a.ui.has("discover:item:"+mine[0].id))
        assertEquals("nothing leaked to the other member",0,a.discover.data.store.open(a.discover.household!!.members[1].id).events().size)
        assertEquals("a read after the choice does not bring it back",0,a.discover.observe(listOf(program("com.netflix.ninja","n1","Film N"))))
    }
    @Test fun theChoiceOfWhoSurvivesAReopenAndTheFileHoldsTheHousehold() = run {a,settle->
        a.discover.enable(true);a.discover.saveHousehold(listOf("Alice","Bruno"),profiles)
        a.discover.select("ensemble")
        val file=java.io.File(a.noBackupFilesDir,"discover.json")
        assertTrue(file.isFile)
        val back=DiscoverFile.load(file)
        assertEquals(listOf("Alice","Bruno"),back.household!!.members.map {it.displayName});assertEquals("ensemble",back.selected)
        a.discover.eraseAll();assertFalse(file.exists());assertNull(a.discover.household)
    }
    @Test fun theSettingsRowOpensThePageAndBackComesBackToIt() = run {a,settle->
        a.go("settings");settle()
        a.go("settings:discover");settle()
        assertEquals("settings:discover",a.page)
        a.onBackPressed();settle()
        assertEquals("settings",a.page)
    }

    private fun shot(a:NovaHomeActivity,name:String) {
        val root=a.ui;val bitmap=android.graphics.Bitmap.createBitmap(root.width.coerceAtLeast(1),root.height.coerceAtLeast(1),android.graphics.Bitmap.Config.ARGB_8888)
        root.draw(android.graphics.Canvas(bitmap))
        java.io.File("build/reports/nova-qa").apply {mkdirs()}.resolve("discover-$name.png").outputStream().use {bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)}
        bitmap.recycle()
    }
    @Test fun everyScreenIsDrawnAndReadable() = run {a,settle->
        a.go("settings:discover");settle();shot(a,"1-off")
        a.discover.enable(true);a.go("settings:discover");settle();shot(a,"2-form-empty")
        a.discover.draft=DiscoverDraft(arrayOf("Alice","Bruno"),arrayOf(mutableMapOf(ProviderId.PRIME to "Alice P"),mutableMapOf()));a.go("settings:discover");settle();shot(a,"3-form-filled")
        a.discover.saveHousehold(listOf("Alice","Bruno"),profiles)
        val titles=listOf("Un film long à lire" to "com.netflix.ninja","Série de nuit" to "com.netflix.ninja","Court métrage" to "com.netflix.ninja","Documentaire" to "com.amazon.amazonvideo.livingroom","Comédie d’été" to "com.amazon.amazonvideo.livingroom","Thriller" to "com.netflix.ninja","Drame" to "com.amazon.amazonvideo.livingroom")
        a.discover.observe(titles.mapIndexed {i,(t,p)->program(p,"r$i",t)})
        val (alice,bruno)=a.discover.household!!.members.map {it.id}
        val events=a.discover.data.store.unattributed()
        a.discover.assign(events[0].id,alice,false);a.discover.assign(events[1].id,alice,false);a.discover.assign(events[3].id,alice,false)
        a.discover.assign(events[2].id,bruno,false);a.discover.assign(events[4].id,null,true)
        a.discover.data.store.open(alice).rate(events[0].content,4);a.discover.data.store.open(alice).watchlist(events[1].content,true)
        a.discover.select("inbox");a.go("settings:discover");settle();shot(a,"4-inbox")
        a.discover.select(alice.value);a.go("settings:discover");settle();shot(a,"5-alice")
        a.discover.select(bruno.value);a.go("settings:discover");settle();shot(a,"6-bruno")
        a.discover.select("ensemble");a.go("settings:discover");settle();shot(a,"7-together")
        assertTrue(a.ui.has("discover:who:ensemble"))
    }
}
