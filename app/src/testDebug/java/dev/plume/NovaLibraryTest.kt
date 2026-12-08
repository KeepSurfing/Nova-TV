package dev.plume

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.ColorDrawable
import android.os.Looper
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.ScrollView
import android.widget.TextView
import java.io.File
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

/** The scrolled applications grid stays below its filters, and a focused tile stays whole. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-w960dp-h540dp-land-television-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NovaLibraryTest {
    private class Screen(val a:NovaHomeActivity) {
        val out=File("build/reports/nova-views").apply { mkdirs() }
        fun settle(ms:Long=600) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms)) }
        fun view(tag:String)=requireNotNull(a.ui.findViewWithTag<View>(tag)) {tag+" on "+a.page}
        fun focused()=requireNotNull(a.ui.findFocus()) {"no focus on "+a.page}
        /** A key goes to the views first, then the framework moves the focus: the host does the second part. */
        fun press(code:Int,direction:Int) {
            val handled=a.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN,code))
            if(!handled) a.ui.findFocus()?.focusSearch(direction)?.requestFocus(direction)
            a.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP,code))
            // A smooth scroll only advances while the page is drawn.
            repeat(12) { settle(50);render().recycle() }
        }
        fun down()=press(KeyEvent.KEYCODE_DPAD_DOWN,View.FOCUS_DOWN)
        fun up()=press(KeyEvent.KEYCODE_DPAD_UP,View.FOCUS_UP)
        fun render():Bitmap {
            val bitmap=Bitmap.createBitmap(a.ui.width,a.ui.height,Bitmap.Config.ARGB_8888)
            a.ui.draw(Canvas(bitmap))
            return bitmap
        }
        fun write(name:String) {
            val bitmap=render()
            File(out,"$name.png").outputStream().use { assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG,100,it)) }
            bitmap.recycle()
        }
        /** Bounds on the page, including the focus enlargement. */
        fun bounds(v:View):Rect {
            val page=IntArray(2);a.ui.getLocationOnScreen(page)
            val at=IntArray(2);v.getLocationOnScreen(at)
            val x=at[0]-page[0];val y=at[1]-page[1]
            return Rect(x,y,x+Math.round(v.width*v.scaleX),y+Math.round(v.height*v.scaleY))
        }
        fun scroller():ScrollView {
            fun find(v:View):ScrollView? = v as? ScrollView ?: (v as? ViewGroup)?.let {g->(0 until g.childCount).firstNotNullOfOrNull {find(g.getChildAt(it))}}
            return requireNotNull(find(a.ui))
        }
    }

    private fun withPage(page:String,block:Screen.()->Unit) {
        RuntimeEnvironment.getApplication().getSharedPreferences("nova.v1",android.content.Context.MODE_PRIVATE)
            .edit().clear().putBoolean("reduced",true).commit()
        val ctrl=Robolectric.buildActivity(NovaHomeActivity::class.java).setup()
        try {
            val screen=Screen(ctrl.get())
            val end=System.nanoTime()+java.util.concurrent.TimeUnit.SECONDS.toNanos(10)
            while(!screen.a.loaded && System.nanoTime()<end) { Thread.sleep(10);screen.settle(20) }
            assertTrue("demo feed loaded",screen.a.loaded)
            screen.settle()
            // Twenty plain magenta banners: five rows of four, easy to find wherever they are painted.
            val banner=Bitmap.createBitmap(320,180,Bitmap.Config.ARGB_8888).apply { eraseColor(Color.MAGENTA) }
            screen.a.apps=(0 until 20).map {NovaApp("demo.tile$it","Tuile $it",BitmapDrawable(screen.a.resources,banner),kind=AppArt.BANNER)}
            screen.a.go(page);screen.settle()
            screen.block()
        } finally { ctrl.pause().stop().destroy() }
    }

    private fun tilePixels(bitmap:Bitmap,above:Int):Int {
        val row=IntArray(bitmap.width);var count=0
        for(y in 0 until above) {
            bitmap.getPixels(row,0,bitmap.width,0,y,bitmap.width,1)
            count+=row.count {Color.red(it)>180 && Color.green(it)<80 && Color.blue(it)>180}
        }
        return count
    }

    /** The light focus line runs along all four sides of the enlarged tile: nothing cuts it. */
    private fun Screen.assertWholeFocus(bitmap:Bitmap,where:String) {
        val tile=focused();val box=bounds(tile)
        assertTrue("enlarged "+where,tile.scaleX>=1.075f)
        val line=Math.round(a.ui.px(4)*tile.scaleX)
        val sides=mapOf("top" to (box.centerX() to box.top+line),"bottom" to (box.centerX() to box.bottom-line),
            "left" to (box.left+line to box.centerY()),"right" to (box.right-line to box.centerY()))
        for((side,at) in sides) {
            assertTrue("$side side on the page $where: $box",at.first in 0 until bitmap.width && at.second in 0 until bitmap.height)
            val c=bitmap.getPixel(at.first,at.second)
            assertTrue("$side focus line $where: #"+Integer.toHexString(c),Color.red(c)>225 && Color.green(c)>225 && Color.blue(c)>220)
        }
    }

    @Test fun theScrolledGridStaysBelowTheFilters()=withPage("apps") {
        val chip=view("library:all")
        val filters=bounds(chip)
        val title=bounds(chip).top
        view("app:demo.tile0").requestFocus();settle()
        write("apps-grid-top")
        for(row in 0..4) {
            if(row>0) down()
            assertEquals("app:demo.tile"+row*4,focused().tag)
            val bitmap=render()
            assertEquals("tiles painted over the filters, the title or the menu, row $row",0,tilePixels(bitmap,filters.bottom))
            assertWholeFocus(bitmap,"on row $row")
            bitmap.recycle()
            assertEquals("the filters stay in place, row $row",filters,bounds(chip))
            val label=(focused().parent as ViewGroup).getChildAt(1) as TextView
            assertTrue("name of the focused tile, row $row",label.isShown && bounds(label).bottom<=a.ui.height)
            if(row==2) write("apps-grid-middle")
        }
        assertTrue("the grid scrolled",scroller().scrollY>0)
        write("apps-grid-bottom")
        for(row in 3 downTo 0) {
            up()
            assertEquals("app:demo.tile"+row*4,focused().tag)
            val bitmap=render()
            assertEquals("tiles painted over the filters on the way up, row $row",0,tilePixels(bitmap,filters.bottom))
            assertWholeFocus(bitmap,"on the way up, row $row")
            bitmap.recycle()
        }
        assertEquals("the first row shows the grid from its start",0,scroller().scrollY)
        up()
        assertTrue("Up from the first row reaches a filter",focused().tag.toString().startsWith("library:"))
        up()
        assertEquals("nav:apps",focused().tag)
        assertTrue(title>0)
    }

    @Test fun aRebuiltPageShowsTheSelectedTileWhole()=withPage("apps") {
        view("app:demo.tile17").requestFocus();settle()
        a.draw();repeat(12) { settle(50);render().recycle() }
        assertEquals("app:demo.tile17",focused().tag)
        val bitmap=render()
        assertEquals(0,tilePixels(bitmap,bounds(view("library:all")).bottom))
        assertWholeFocus(bitmap,"after a rebuild")
        bitmap.recycle()
    }

    @Test fun scrolledDiagnosticsStayInTheirList()=withPage("diag:watch") {
        // Magenta rows, so that a row painted outside the list is found wherever it lands.
        fun paintRows() {
            val panel=scroller().getChildAt(0) as ViewGroup
            for(i in 0 until panel.childCount) panel.getChildAt(i).background=ColorDrawable(Color.MAGENTA)
        }
        fun assertCut(where:String) {
            val zone=bounds(scroller());val row=bounds(focused());val bitmap=render()
            assertEquals("rows painted over the header, the title or the buttons $where",0,tilePixels(bitmap,zone.top))
            assertEquals("rows painted below the list $where",tilePixels(bitmap,zone.bottom),tilePixels(bitmap,bitmap.height))
            assertTrue("focused row inside the list $where: $row in $zone",row.top>=zone.top && row.bottom<=zone.bottom)
            for(y in listOf(row.top+1,row.bottom-2)) {
                val c=bitmap.getPixel(row.centerX(),y)
                assertTrue("focus line $where: #"+Integer.toHexString(c),Color.red(c)>225 && Color.green(c)>225 && Color.blue(c)>220)
            }
            bitmap.recycle()
        }
        paintRows()
        val tab=bounds(view("diag:watch"));val action=bounds(view("diag-action:0"))
        var last=0;while(a.ui.findViewWithTag<View>("diag-line:${last+1}")!=null) last++
        view("diag-line:0").requestFocus();settle()
        for(line in 1..last) {
            down()
            assertEquals("diag-line:$line",focused().tag)
            assertCut("on line $line")
        }
        assertTrue("the list scrolled",scroller().scrollY>0)
        assertEquals("the tabs stay in place",tab,bounds(view("diag:watch")))
        assertEquals("the buttons stay in place",action,bounds(view("diag-action:0")))
        a.draw();repeat(12) { settle(50);render().recycle() }
        paintRows()
        assertEquals("diag-line:$last",focused().tag)
        assertCut("after a rebuild")
        // The render kept for inspection shows the real row colours.
        a.draw();repeat(12) { settle(50);render().recycle() }
        write("diagnostics-last-line")
    }

    @Test fun scrolledSettingsLeaveTheTitleUntouched()=withPage("settings") {
        val menu=view("nav:settings")
        menu.requestFocus();settle()
        down()
        view("set:appearance").requestFocus();settle()
        fun titleBand():IntArray {
            val bitmap=render();val top=a.ui.px(150);val height=a.ui.px(120)
            val pixels=IntArray(bitmap.width*height)
            bitmap.getPixels(pixels,0,bitmap.width,0,top,bitmap.width,height);bitmap.recycle()
            return pixels
        }
        val before=titleBand()
        view("language").requestFocus();repeat(12) { settle(50);render().recycle() }
        assertTrue("the settings scrolled",scroller().scrollY>0)
        write("settings-scrolled")
        assertArrayEquals("rows painted over the title",before,titleBand())
    }
}
