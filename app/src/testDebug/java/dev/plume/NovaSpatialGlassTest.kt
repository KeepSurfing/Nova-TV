package dev.plume

import android.app.Activity
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.view.View
import android.widget.FrameLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.abs
import kotlin.math.pow

/** 0.12.0 stages B to D: depth that stays inside the focus budget, glass that stays legible, and shared-element geometry. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-w960dp-h540dp-land-television-xhdpi")
class NovaSpatialGlassTest {
    private fun luminance(c:Int):Double {
        fun channel(v:Int):Double {val s=v/255.0;return if(s<=.03928) s/12.92 else ((s+.055)/1.055).pow(2.4)}
        return .2126*channel(Color.red(c))+.7152*channel(Color.green(c))+.0722*channel(Color.blue(c))
    }
    private fun over(top:Int,under:Int):Int {
        val a=Color.alpha(top)/255.0
        fun mix(f:Int,b:Int)=(f*a+b*(1-a)).toInt()
        return Color.rgb(mix(Color.red(top),Color.red(under)),mix(Color.green(top),Color.green(under)),mix(Color.blue(top),Color.blue(under)))
    }
    private fun contrast(a:Int,b:Int):Double {val l1=luminance(a);val l2=luminance(b);return (maxOf(l1,l2)+.05)/(minOf(l1,l2)+.05)}

    @Test fun glassStaysLegibleOverTheBrightestPicture() {
        for(v in GlassVariant.entries) for(c in NovaGlass.colors(v)) {
            val worst=over(c,Color.WHITE)
            assertTrue("${v.name}: pearl text on ${Integer.toHexString(worst)} is ${contrast(NovaDesign.pearl,worst)}",contrast(NovaDesign.pearl,worst)>=4.5)
        }
    }

    @Test fun variantsLetMoreOrLessThroughInOrder() {
        assertTrue(GlassVariant.LIGHT.alpha<GlassVariant.STANDARD.alpha && GlassVariant.STANDARD.alpha<GlassVariant.DEEP.alpha)
        for(v in GlassVariant.entries) {val c=NovaGlass.colors(v);assertEquals(v.alpha,Color.alpha(c[0]));assertEquals(v.alpha,Color.alpha(c[1]))}
    }

    @Test fun glassIsLighterAtTheTopAndNeverBlursOrCapturesAnything() {
        val c=NovaGlass.colors(GlassVariant.STANDARD)
        assertTrue(luminance(c[0])>luminance(c[1]))
        val stage=NovaStage(org.robolectric.RuntimeEnvironment.getApplication(),1f,false)
        val flat=NovaGlass.drawable(stage,GlassVariant.STANDARD,20,FxLevel.ESSENTIAL)
        val balanced=NovaGlass.drawable(stage,GlassVariant.STANDARD,20,FxLevel.BALANCED)
        val spatial=NovaGlass.drawable(stage,GlassVariant.STANDARD,20,FxLevel.SPATIAL)
        assertTrue("essential is one flat colour",flat is GradientDrawable && (flat as GradientDrawable).colors==null)
        assertTrue("balanced is a gradient with an edge",balanced is GradientDrawable && (balanced as GradientDrawable).colors!!.size==2)
        assertTrue("spatial adds the light along the top",spatial is LayerDrawable && (spatial as LayerDrawable).numberOfLayers==2)
    }

    @Test fun focusDepthFollowsTheLevelAndEssentialHasNoShadowNorAnimation() {
        val ctx=org.robolectric.RuntimeEnvironment.getApplication()
        for((level,z) in listOf(FxLevel.ESSENTIAL to 0f,FxLevel.BALANCED to 5f,FxLevel.SPATIAL to 8f)) {
            val stage=NovaStage(ctx,1f,true).apply {fxLevel={level}}
            val card=View(ctx)
            stage.interactive(card,"card:x",19) {}
            card.onFocusChangeListener.onFocusChange(card,true)
            assertEquals("${level.name} lift",z,card.translationZ,0f)
            if(level==FxLevel.ESSENTIAL) assertEquals("essential applies the scale at once",1.035f,card.scaleX,0f)
            card.onFocusChangeListener.onFocusChange(card,false)
            assertEquals(0f,card.translationZ,0f)
        }
    }

    @Test fun spatialFocusAddsLightOnlyToContentCardsNotToHeaderTabs() {
        val ctx=org.robolectric.RuntimeEnvironment.getApplication()
        val stage=NovaStage(ctx,1f,false).apply {fxLevel={FxLevel.SPATIAL}}
        val card=View(ctx);val tab=View(ctx)
        stage.interactive(card,"card:x",19) {};stage.interactive(tab,"nav:home",35) {}
        card.onFocusChangeListener.onFocusChange(card,true);tab.onFocusChangeListener.onFocusChange(tab,true)
        assertTrue(card.foreground is LayerDrawable)
        assertNull("a header tab shows its focus with its pill alone",tab.foreground)
    }

    @Test fun theWallLeansOnlyThroughItsInteriorAndNothingWhenNotAsked() {
        val w=640;val h=360;val n=(wallColumns+1)*(wallRows+1)*2
        val plain=FloatArray(n).also {wallMesh(it,w,h,5000L)}
        val still=FloatArray(n).also {wallMesh(it,w,h,5000L,0.0)}
        val leaning=FloatArray(n).also {wallMesh(it,w,h,5000L,wallParallaxReach.toDouble())}
        assertTrue("no lean: identical to the wall before 0.12.0",plain.contentEquals(still))
        var moved=0
        for(row in 0..wallRows) for(column in 0..wallColumns) {
            val i=(row*(wallColumns+1)+column)*2
            val dx=leaning[i]-plain[i]
            assertEquals("y is untouched",plain[i+1],leaning[i+1],0f)
            if(column==0 || column==wallColumns) assertEquals("the border does not move",0f,dx,0.001f)
            assertTrue("no point leans further than the reach",abs(dx)<=wallParallaxReach*w/1920f+.001f)
            if(abs(dx)>.5f) moved++
        }
        assertTrue("the interior leans",moved>wallRows*(wallColumns-8))
    }

    @Test fun carryGeometryShrinksEvenlyToTheSourceAndNeverBelowTheFloor() {
        val c=NovaCarry.between(100f,100f,200f,100f,400f,300f,800f,400f)!!
        assertEquals(.25f,c.scale,0f)
        assertEquals(200f-800f,c.dx,0f);assertEquals(150f-500f,c.dy,0f)
        assertEquals(NovaCarry.smallest,NovaCarry.between(0f,0f,10f,10f,0f,0f,1000f,1000f)!!.scale,0f)
        assertEquals("a source larger than the target does not enlarge it",1f,NovaCarry.between(0f,0f,900f,900f,0f,0f,100f,100f)!!.scale,0f)
        assertNull(NovaCarry.between(0f,0f,0f,10f,0f,0f,10f,10f))
        assertNull(NovaCarry.between(0f,0f,10f,10f,0f,0f,10f,0f))
    }

    private fun laidOut(source:Boolean=true):Triple<FrameLayout,View,View> {
        val activity=Robolectric.buildActivity(Activity::class.java).setup().get()
        val root=FrameLayout(activity)
        val from=View(activity);val to=View(activity)
        root.addView(from,FrameLayout.LayoutParams(200,100).apply {leftMargin=100;topMargin=100})
        root.addView(to,FrameLayout.LayoutParams(800,400).apply {leftMargin=400;topMargin=300})
        activity.setContentView(root,FrameLayout.LayoutParams(1920,1080))
        root.measure(View.MeasureSpec.makeMeasureSpec(1920,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(1080,View.MeasureSpec.EXACTLY))
        root.layout(0,0,1920,1080)
        return Triple(root,from,to)
    }

    @Test fun aCarriedViewStartsOverItsSourceAndCanBeReversedMidFlight() {
        val (_,from,to)=laidOut()
        val m=NovaMotion {true}
        assertTrue(m.carryIn(to,"detail",from))
        assertEquals(.25f,to.scaleX,.001f);assertEquals(0f,to.alpha,0f)
        assertEquals(from.left+100f-(to.left+400f),to.translationX,1f)
        assertTrue(m.running(to,"detail"))
        assertTrue("reversible before it ends",m.reverse(to,"detail",MotionRole.SHARED))
        assertEquals(1,m.reversed)
    }

    @Test fun withoutMotionACarriedViewIsSimplyThere() {
        val (_,from,to)=laidOut()
        val m=NovaMotion {false}
        assertTrue(m.carryIn(to,"detail",from))
        assertEquals(1f,to.alpha,0f);assertEquals(1f,to.scaleX,0f);assertEquals(0f,to.translationX,0f)
        assertFalse(m.running(to))
    }

    @Test fun aSourceWithoutSizeCarriesNothing() {
        val (_,_,to)=laidOut()
        val unattached=View(to.context)
        assertFalse(NovaMotion {true}.carryIn(to,"detail",unattached))
        assertNotNull(to)
        assertEquals(1f,to.scaleX,0f)
    }
}
