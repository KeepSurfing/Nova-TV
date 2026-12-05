package dev.plume

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PathMeasure
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.os.Looper
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import java.time.Duration
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 0.9.0 finishing: favourite glow, header pill and gear, page slide, NBA court and NBA Extra visual. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-w960dp-h540dp-land-television-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NovaFinishTest {
    private class Screen(val a:NovaHomeActivity) {
        fun settle(ms:Long=600) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms)) }
        fun key(code:Int,wait:Long=600) { for(action in listOf(KeyEvent.ACTION_DOWN,KeyEvent.ACTION_UP)) a.dispatchKeyEvent(KeyEvent(action,code));settle(wait) }
        fun view(tag:String)=requireNotNull(a.ui.findViewWithTag<View>(tag)) {tag+" on "+a.page}
        fun snap(name:String) {
            val root=a.window.decorView
            val bitmap=Bitmap.createBitmap(root.width,root.height,Bitmap.Config.ARGB_8888)
            root.draw(Canvas(bitmap));save(bitmap,name)
        }
    }

    private fun withHome(prepare:(NovaHomeActivity)->Unit={},block:Screen.()->Unit) {
        val ctrl=Robolectric.buildActivity(NovaHomeActivity::class.java).setup()
        try {
            val screen=Screen(ctrl.get())
            val end=System.nanoTime()+java.util.concurrent.TimeUnit.SECONDS.toNanos(10)
            while(!screen.a.loaded && System.nanoTime()<end) { Thread.sleep(10);screen.settle(20) }
            assertTrue("demo feed loaded",screen.a.loaded)
            prepare(screen.a);screen.settle()
            screen.block()
        } finally { ctrl.pause().stop().destroy() }
    }

    private fun Screen.halos()=a.favoriteApps().map {view("halo:"+it.pkg)}

    @Test fun onlyTheFocusedFavoriteKeepsAGlowHoweverFastTheFocusMoves()=withHome {
        val favorites=a.favoriteApps()
        assertTrue("several favourites",favorites.size>=3)
        for(app in favorites) { view("dock:"+app.pkg).requestFocus();settle(30) }
        settle()
        val lit=halos().map {it.alpha}
        assertEquals(lit.indices.map {if(it==lit.lastIndex)1f else 0f},lit)
        snap("v90-glow")
        view("all").requestFocus();settle()
        assertTrue("no glow without a focused favourite",halos().all {it.alpha==0f})
        view("dock:"+favorites[1].pkg).requestFocus();settle(30);view("nav:home").requestFocus();settle()
        assertTrue(halos().all {it.alpha==0f})
    }

    @Test fun everyGlowLiesUnderEveryBanner()=withHome {
        val parent=halos().first().parent as ViewGroup
        val lastGlow=halos().maxOf {parent.indexOfChild(it)}
        val firstBanner=a.favoriteApps().minOf {parent.indexOfChild(view("dock:"+it.pkg))}
        assertTrue("glows "+lastGlow+", banners "+firstBanner,lastGlow<firstBanner)
    }

    @Test fun theGlowIsFaintAndFadesOutBeforeItsEdges() {
        val context=org.robolectric.RuntimeEnvironment.getApplication()
        for((color,peak) in listOf(Color.rgb(252,52,61) to glowPeak,Color.rgb(228,233,241) to paleGlowPeak)) {
            val stage=NovaStage(context,1f,false)
            val halo=FavoriteHalo(stage,color,190,106)
            val w=190+2*glowReachX;val h=106+2*glowReachY
            halo.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.EXACTLY))
            halo.layout(0,0,w,h)
            val bitmap=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888)
            halo.draw(Canvas(bitmap))
            fun alpha(x:Int,y:Int)=Color.alpha(bitmap.getPixel(x,y))
            val strongest=(0 until h).maxOf {y->(0 until w).maxOf {x->alpha(x,y)}}
            assertTrue("peak $strongest",strongest in ((peak-.03f)*255).toInt()..(peak*255+1).toInt())
            for(x in 0 until w) { assertEquals(0,alpha(x,0));assertEquals(0,alpha(x,h-1)) }
            for(y in 0 until h) { assertEquals(0,alpha(0,y));assertEquals(0,alpha(w-1,y)) }
            // It weakens steadily from the visible edge of the lifted banner to the border, without a step.
            val row=h/2;val from=(glowReachX-190*.04f).toInt()
            var previous=alpha(from,row)
            for(x in from downTo 0) {
                val now=alpha(x,row)
                assertTrue("rises outward at $x",now<=previous+1);assertTrue("step at $x: $previous to $now",previous-now<=9)
                previous=now
            }
            bitmap.recycle()
        }
    }

    @Test fun glowColoursAreRestrainedAndIgnoreWhiteGrounds() {
        val banner=Bitmap.createBitmap(24,16,Bitmap.Config.ARGB_8888)
        banner.eraseColor(Color.WHITE)
        for(x in 8 until 16) for(y in 4 until 12) banner.setPixel(x,y,Color.rgb(30,80,230))
        assertEquals(Color.rgb(30,80,230),NovaGlow.sample(banner))
        banner.eraseColor(Color.WHITE)
        assertEquals(Color.WHITE,NovaGlow.sample(banner))
        banner.recycle()
        val hsv=FloatArray(3)
        Color.colorToHSV(NovaGlow.restrained(Color.rgb(255,0,0)),hsv)
        assertTrue(hsv[1]<=.75f);assertTrue(hsv[2]<=.93f)
        Color.colorToHSV(NovaGlow.restrained(Color.WHITE),hsv)
        assertTrue(hsv[2]<=.83f)
        assertEquals(paleGlowPeak,NovaGlow.peak(Color.WHITE));assertEquals(glowPeak,NovaGlow.peak(Color.rgb(252,52,61)))
    }

    private fun Screen.pillColor()=((view("nav-indicator").background as GradientDrawable).color!!).defaultColor

    @Test fun theFocusedTabHasABluePillAndNoOutline()=withHome {
        view("nav:home").requestFocus();settle()
        assertNull(view("nav:home").foreground)
        assertEquals(NovaDesign.navPill,pillColor())
        assertEquals(Color.WHITE,(view("nav:home") as TextView).currentTextColor)
        assertEquals(NovaDesign.navInk,(view("nav:tv") as TextView).currentTextColor)
        snap("v90-header-focused")
        view("dock:"+a.favoriteApps().first().pkg).requestFocus();settle()
        assertEquals("the current tab stays marked, subdued",NovaDesign.navResting,pillColor())
        assertTrue(view("nav:home").isSelected)
        assertEquals(Color.WHITE,(view("nav:home") as TextView).currentTextColor)
        // Content keeps its outline.
        assertNotNull(view("dock:"+a.favoriteApps().first().pkg).foreground)
        snap("v90-header-resting")
        view("nav:nba").requestFocus();settle()
        assertEquals("another tab with the focus carries its own pill",NovaDesign.navResting,pillColor())
        assertNotNull(view("nav:nba").background);assertNull(view("nav:nba").foreground)
        view("nav:home").requestFocus();settle()
        assertNull(view("nav:nba").background)
    }

    @Test fun settingsIsAGearThatBehavesLikeTheOtherTabs()=withHome {
        val gear=view("nav:settings") as TextView
        assertEquals("",gear.text.toString())
        assertEquals("Réglages",gear.contentDescription)
        assertNotNull(gear.compoundDrawables[1])
        view("nav:apps").requestFocus();settle();a.go("apps",true,"nav:apps");settle()
        key(KeyEvent.KEYCODE_DPAD_RIGHT)
        assertEquals("settings",a.page);assertEquals("nav:settings",a.ui.findFocus()?.tag)
        assertEquals(NovaDesign.navPill,pillColor())
        snap("v90-header-gear")
        key(KeyEvent.KEYCODE_DPAD_LEFT);assertEquals("apps",a.page)
    }

    @Test fun theSlideEndsWithinItsShorterDuration()=withHome {
        view("nav:home").requestFocus();settle()
        assertTrue(pageSlideMs in 160L..200L);assertTrue(pillMs in 120L..170L)
        assertTrue("a crossed tab never loads",sectionEntryMs>tabRepeatMs)
        a.go("apps",true,"nav:apps")
        settle(pageSlideMs+80)
        assertEquals(0f,a.ui.body.translationX)
        val shown=(a.ui.parent as ViewGroup).let {host->(0 until host.childCount).count {host.getChildAt(it).visibility==View.VISIBLE}}
        assertEquals("the page left is gone",1,shown)
    }

    @Test fun theThreePointLinesStayOnTheCourtAndMirrorEachOther() {
        val sides=listOf(true,false).map {left->
            val path=NovaCourt.threePoint(left)
            val box=RectF();path.computeBounds(box,true)
            assertTrue("$box",box.left>=NovaCourt.bounds.left-.01f && box.right<=NovaCourt.bounds.right+.01f &&
                box.top>=NovaCourt.bounds.top && box.bottom<=NovaCourt.bounds.bottom)
            // A straight corner at each end, along the length of the court.
            val measure=PathMeasure(path,false)
            fun at(distance:Float)=FloatArray(2).also {measure.getPosTan(distance,it,null)}
            val base=if(left) NovaCourt.bounds.left else NovaCourt.bounds.right
            for(end in listOf(0f to 40f,measure.length to measure.length-40f)) {
                assertEquals(base,at(end.first)[0],.01f);assertEquals(at(end.first)[1],at(end.second)[1],.01f)
            }
            box
        }
        val middle=NovaCourt.bounds.centerX()
        assertEquals(middle-sides[0].left,sides[1].right-middle,.01f)
        assertEquals(middle-sides[0].right,sides[1].left-middle,.01f)
        assertEquals(sides[0].top,sides[1].top,.01f);assertEquals(sides[0].bottom,sides[1].bottom,.01f)
    }

    @Test fun noCourtLineIsDrawnOutsideTheCourtAtAnyDisplaySize() {
        for(height in listOf(720,1080,1440,2160)) {
            val scale=height/1080f
            val marginX=200f;val marginY=300f
            val bitmap=Bitmap.createBitmap((1100*scale).toInt(),(800*scale).toInt(),Bitmap.Config.ARGB_8888)
            val canvas=Canvas(bitmap);canvas.scale(scale,scale);canvas.translate(marginX,marginY)
            NovaCourt.draw(canvas,Paint(Paint.ANTI_ALIAS_FLAG).apply {color=Color.WHITE;style=Paint.Style.STROKE;strokeWidth=2.8f})
            val back=Matrix().apply {setRotate(-NovaCourt.tilt,NovaCourt.pivotX,NovaCourt.pivotY)}
            val room=RectF(NovaCourt.bounds).apply {inset(-3f,-3f)}
            var drawn=0;var outside=0
            val row=IntArray(bitmap.width);val point=FloatArray(2)
            for(y in 0 until bitmap.height) {
                bitmap.getPixels(row,0,bitmap.width,0,y,bitmap.width,1)
                for(x in 0 until bitmap.width) if(Color.alpha(row[x])>24) {
                    drawn++
                    point[0]=(x+.5f)/scale-marginX;point[1]=(y+.5f)/scale-marginY;back.mapPoints(point)
                    if(!room.contains(point[0],point[1])) outside++
                }
            }
            assertTrue("$height: the court is drawn",drawn>2000)
            assertEquals("$height: pixels outside the court",0,outside)
            save(bitmap,"v90-court-$height")
        }
    }

    @Test fun theNbaPageShowsTheCorrectedCourt()=withHome {
        a.go("nba");settle();snap("v90-nba")
    }

    @Test fun nbaExtraHasItsOwnCardAndBackdrop()=withHome({it.prefs.edit().putBoolean("nba_extra",true).apply();it.draw(false)}) {
        val item=a.homeItems().first()
        assertEquals(NovaProgram.Source.SHORTCUT,item.source)
        val art=view("art:"+item.stableKey) as android.widget.ImageView
        assertTrue(art.drawable is NovaExtraArt)
        snap("v90-extra-welcome")
        view("card:"+item.stableKey).requestFocus();settle()
        assertTrue(view("card:"+item.stableKey).contentDescription.startsWith("NBA Extra"))
        snap("v90-extra-card")
        view("nav:home").requestFocus();settle()
        for((name,panorama) in listOf("card" to false,"backdrop" to true)) {
            val bitmap=Bitmap.createBitmap(1920,1080,Bitmap.Config.ARGB_8888)
            NovaExtraArt(panorama).apply {setBounds(0,0,1920,1080);draw(Canvas(bitmap))}
            save(bitmap,"v90-extra-art-$name")
        }
    }
}

private fun save(bitmap:Bitmap,name:String) {
    val dir=java.io.File("build/reports/nova-views").apply {mkdirs()}
    java.io.File(dir,"$name.png").outputStream().use {bitmap.compress(Bitmap.CompressFormat.PNG,100,it)};bitmap.recycle()
}
