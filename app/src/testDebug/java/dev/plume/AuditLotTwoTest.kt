package dev.plume

import android.content.ComponentCallbacks2
import android.graphics.Bitmap
import android.os.Looper
import android.view.View
import android.widget.FrameLayout
import java.time.Duration
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Audit, second batch (patches 08 to 12 and 14). In-place Home updates are covered by AuditScenarioTest. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-w960dp-h540dp-land-television-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AuditLotTwoTest {
    private fun withHome(block:(NovaHomeActivity,(Long)->Unit)->Unit) {
        val ctrl=Robolectric.buildActivity(NovaHomeActivity::class.java).setup()
        try {
            val clock=shadowOf(Looper.getMainLooper())
            val settle={ms:Long -> clock.idleFor(Duration.ofMillis(ms))}
            settle(380)
            block(ctrl.get(),settle)
        } finally { ctrl.pause().stop().destroy() }
    }

    private fun awaitFeed(a:NovaHomeActivity,settle:(Long)->Unit) {
        val deadline=System.nanoTime()+java.util.concurrent.TimeUnit.SECONDS.toNanos(10)
        while(!a.loaded && System.nanoTime()<deadline) { Thread.sleep(10);settle(20) }
        assertTrue("demo feed loaded",a.loaded)
        settle(380)
    }

    /** Artwork decodes on real worker threads: wait in real time while the paused main looper advances. */
    private fun awaitBackdrop(a:NovaHomeActivity,settle:(Long)->Unit):NovaBackdrop {
        val deadline=System.nanoTime()+java.util.concurrent.TimeUnit.SECONDS.toNanos(10)
        fun hero()=a.ui.body.getChildAt(0) as NovaBackdrop
        while((hero().bitmap==null || hero().fading) && System.nanoTime()<deadline) { Thread.sleep(10);settle(20) }
        assertNotNull("demo artwork decoded: focus="+a.ui.findFocus()?.tag+" hero="+hero().tag+" info="+a.backdropInfo+" traces="+a.art.traces.snapshot(),hero().bitmap)
        return hero()
    }

    /** Patch 08 (P11): switching the backdrop image never requests a layout of the page. */
    @Test fun backdropSwitchDoesNotRequestLayout() {
        val hero=NovaBackdrop(RuntimeEnvironment.getApplication())
        hero.measure(View.MeasureSpec.makeMeasureSpec(1920,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(1080,View.MeasureSpec.EXACTLY))
        hero.layout(0,0,1920,1080)
        val image=Bitmap.createBitmap(64,36,Bitmap.Config.ARGB_8888)
        hero.show(image,false)
        assertFalse("no layout after showing an image",hero.isLayoutRequested)
        assertSame(image,hero.bitmap)
        hero.show(null,false)
        assertFalse("no layout after returning to the wall",hero.isLayoutRequested)
        hero.release();image.recycle()
    }

    /** Patch 08 (B2): a Home rebuilt with its backdrop already in memory shows it at once, without a fade. */
    @Test fun rebuiltHomeShowsCachedBackdropWithoutFade()=withHome { a,settle->
        awaitFeed(a,settle)
        assertTrue("motion enabled",a.ui.motion)
        val p=a.homeItems().first()
        requireNotNull(a.ui.findViewWithTag<View>("card:"+p.stableKey)).requestFocus()
        awaitBackdrop(a,settle)
        a.draw()
        val hero=a.ui.body.getChildAt(0) as NovaBackdrop
        assertNotNull(hero.bitmap)
        assertFalse("the rebuilt backdrop must not fade in again",hero.fading)
        // Another tab and back: the Home page is new and has no backdrop to adopt, only the image in memory.
        a.go("apps");settle(600)
        a.go("home")
        val returned=a.ui.body.getChildAt(0) as NovaBackdrop
        assertNotNull("image in memory shown at once",returned.bitmap)
        assertFalse("fails without patch 08: the new Home fades its backdrop in again",returned.fading)
    }

    /** Patch 09 (P10): rounded art and frames clip with their outline, not with a path. */
    @Test fun roundedViewsClipWithTheirOutline() {
        val stage=NovaStage(RuntimeEnvironment.getApplication(),1f,false)
        assertTrue(stage.art(NovaDesign.cardRadius).clipToOutline)
        assertFalse(stage.art(0).clipToOutline)
        assertTrue("the cropped image stays inside its view",stage.art(0).cropToPadding)
        assertTrue(stage.roundedFrame(14).clipToOutline)
    }

    /** Patch 10 (P9): the tone layer is not drawn when the cinematic effect has no strength. */
    @Test fun toneLayerIsSkippedWithoutStrength() {
        val ctx=RuntimeEnvironment.getApplication()
        val stage=NovaStage(ctx,1f,false);val container=FrameLayout(ctx)
        val cinema=NovaCinema(stage,container)
        cinema.apply("balanced",-1);assertEquals(View.GONE,container.getChildAt(2).visibility)
        cinema.apply("balanced",0);assertEquals(View.GONE,container.getChildAt(2).visibility)
        cinema.apply("balanced",55);assertEquals(View.VISIBLE,container.getChildAt(2).visibility)
    }

    /** Patch 11 (P8): in the background the page and decoded images are released, and rebuilt on return. */
    @Test fun backgroundTrimReleasesThePageAndResumeRebuildsIt() {
        val ctrl=Robolectric.buildActivity(NovaHomeActivity::class.java).setup()
        try {
            val clock=shadowOf(Looper.getMainLooper());clock.idleFor(Duration.ofMillis(380))
            val a=ctrl.get()
            ctrl.pause().stop()
            a.onTrimMemory(ComponentCallbacks2.TRIM_MEMORY_BACKGROUND)
            assertNull("page detached",a.ui.parent)
            assertEquals(0,a.art.memoryBytes)
            ctrl.start().resume();clock.idleFor(Duration.ofMillis(380))
            assertNotNull("page rebuilt on return",a.ui.parent)
            assertEquals("home",a.page)
            assertNotNull(a.ui.findViewWithTag<View>("nav:home"))
        } finally { ctrl.pause().stop().destroy() }
    }

    /** Patch 11: the release in the background keeps the focused card, and its selection, for the return. */
    @Test fun backgroundTrimKeepsTheFocusedCard() {
        val ctrl=Robolectric.buildActivity(NovaHomeActivity::class.java).setup()
        try {
            val clock=shadowOf(Looper.getMainLooper());clock.idleFor(Duration.ofMillis(380))
            val a=ctrl.get()
            awaitFeed(a) { clock.idleFor(Duration.ofMillis(it)) }
            val p=a.homeItems()[2]
            val tag="card:"+p.stableKey
            requireNotNull(a.ui.findViewWithTag<View>(tag)).requestFocus();clock.idleFor(Duration.ofMillis(380))
            ctrl.pause().stop()
            a.onTrimMemory(ComponentCallbacks2.TRIM_MEMORY_BACKGROUND)
            ctrl.start().resume();clock.idleFor(Duration.ofMillis(380))
            assertEquals("fails without the patch 11 fix: focus lost with the released page",tag,a.ui.findFocus()?.tag)
            assertEquals(p.stableKey,a.selected?.stableKey)
        } finally { ctrl.pause().stop().destroy() }
    }

    /** Patch 14 (P12): the minute tick refreshes the channel list without rebuilding the TV page. */
    @Test fun tvMinuteDoesNotRebuildTheChannelList()=withHome { a,settle->
        a.go("tv");settle(380)
        assertNotNull("channel list registers its tick",a.live.minuteTick)
        val stage=a.ui
        settle(61_000)
        assertSame("fails without patch 14: the TV page was rebuilt at the minute",stage,a.ui)
        a.go("tv:guide");settle(380)
        assertNull("the guide keeps the full redraw",a.live.minuteTick)
    }
}
