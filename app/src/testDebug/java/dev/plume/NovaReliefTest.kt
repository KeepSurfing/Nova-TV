package dev.plume

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Rect
import dev.plume.accel.DepthModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.math.abs

/** The cutting of a card's picture into planes, and where the planes go. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NovaReliefTest {
    private val side=DepthModel.SIZE

    /** A far wall, a middle band at the bottom and a near square in the middle. */
    private fun map()=ByteArray(side*side) {i->
        val x=i%side;val y=i/side
        when {
            x in 90..165 && y in 70..220 -> 220
            y>=200 -> 120
            else -> 20
        }.toByte()
    }
    private fun picture(width:Int=640,height:Int=360)=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888).apply {
        val pixels=IntArray(width*height) {i->
            val x=(i%width)*side/width;val y=(i/width)*side/height
            if(x in 90..165 && y in 70..220) 0xffd02020.toInt() else if(y>=200) 0xff20a040.toInt() else 0xff2040a0.toInt()
        }
        setPixels(pixels,0,width,0,0,width,height)
    }

    @Test fun thePictureIsCroppedAsTheCardShowsIt() {
        assertEquals(Rect(0,0,640,360),cardCrop(picture(),480,270))
        assertEquals(Rect(80,0,560,360),cardCrop(picture(),400,300))
        // A poster on a wide card keeps its middle.
        val crop=cardCrop(picture(400,600),480,270)
        assertEquals(400,crop.width());assertEquals(225,crop.height());assertEquals(187,crop.top)
    }

    @Test fun theDepthsArePartedWhereTheyDiffer() {
        val cuts=depthCuts(map())!!
        assertTrue("$cuts",cuts.first in 21..120 && cuts.second in 121..220)
        assertNull("a flat map parts nothing",depthCuts(ByteArray(side*side) {80}))
        assertNull("nor one with two depths only",depthCuts(ByteArray(side*side) {if(it%side<128) 0 else 200.toByte()}))
        assertNull("nor a near speck",depthCuts(ByteArray(side*side) {i->(if(i<50) 250 else if(i%side<128) 10 else 100).toByte()}))
    }

    private fun level(levels:FloatArray,x:Int,y:Int)=levels[(y*reliefRows/side)*(reliefColumns+1)+x*reliefColumns/side]

    @Test fun eachPointOfTheMeshKnowsItsPlane() {
        val levels=depthLevels(map())!!
        assertEquals("the near square",2f,level(levels,128,140),0f)
        assertEquals("the far wall, away from it",0f,level(levels,20,40),0f)
        assertEquals("the middle band",1f,level(levels,20,240),.01f)
        val across=reliefColumns+1
        for(i in levels.indices) {
            if(i%across<reliefColumns) assertTrue(abs(levels[i]-levels[i+1])<=reliefStep+.001f)
            if(i+across<levels.size) assertTrue(abs(levels[i]-levels[i+across])<=reliefStep+.001f)
        }
        assertNull(depthLevels(ByteArray(side*side)))
        val source=picture(400,600)
        val planes=depthPlanes(source,cardCrop(source,480,270),map())!!
        assertEquals("a poster is cut to what the card shows",400 to 225,planes.picture.width to planes.picture.height)
        val wide=picture()
        assertTrue("a picture of the card's shape is not copied",depthPlanes(wide,cardCrop(wide,480,270),map())!!.picture===wide)
    }

    @Test fun theMeshStartsFlatNeverFoldsAndNeverShowsAnEdge() {
        // The hardest case: columns of near and far side by side.
        val harsh=ByteArray(side*side) {i->when((i%side)/40%3) {0->10;1->120;else->240}.toByte()}
        val points=FloatArray((reliefColumns+1)*(reliefRows+1)*2)
        val across=reliefColumns+1
        for(levels in listOf(depthLevels(map())!!,depthLevels(harsh)!!)) {
            reliefMesh(points,levels,reliefPose(0,1,524f),524f,295f)
            for(i in levels.indices) {
                assertEquals((i%across)*524f/reliefColumns,points[i*2],.01f)
                assertEquals((i/across)*295f/reliefRows,points[i*2+1],.01f)
            }
            for(direction in listOf(-1,1)) for(time in 0..13_000L step 65) {
                reliefMesh(points,levels,reliefPose(time,direction,524f),524f,295f)
                for(row in 0..reliefRows) for(column in 0..reliefColumns) {
                    val i=row*across+column
                    if(column<reliefColumns) assertTrue("folds at $time",points[(i+1)*2]>points[i*2])
                    if(row<reliefRows) assertTrue("folds at $time",points[(i+across)*2+1]>points[i*2+1])
                    // The border stays outside the card.
                    if(column==0) assertTrue("$time",points[i*2]<=.01f)
                    if(column==reliefColumns) assertTrue("$time",points[i*2]>=523.99f)
                    if(row==0) assertTrue("$time",points[i*2+1]<=.01f)
                    if(row==reliefRows) assertTrue("$time",points[i*2+1]>=294.99f)
                }
            }
        }
    }

    @Test fun thePlanesStartInPlaceThenPartWithoutShowingAnEdge() {
        assertTrue(reliefPose(0,1,500f).all {it.scale==1f && it.x==0f && it.y==0f})
        var widest=0f
        for(t in 0..13_000L step 50) widest=maxOf(widest,reliefPose(t,1,500f).let {abs(it[2].x-it[0].x)})
        assertTrue("near and far part by $widest pixels",widest>12f && widest<30f)
        assertEquals(-reliefPose(1600,1,500f)[2].x,reliefPose(1600,-1,500f)[2].x,.001f)
    }

    /** Pictures for the eyes: the project's own fictional artwork with the depth map the TV computed for it. */
    @Test @Config(qualifiers="w960dp-h540dp-xhdpi") fun renderThePlanesOfTheSampleArtwork() {
        val context=RuntimeEnvironment.getApplication()
        val source=BitmapFactory.decodeResource(context.resources,
            context.resources.getIdentifier("nova_glasshouse","drawable",context.packageName),BitmapFactory.Options().apply {inScaled=false})
        val gray=javaClass.getResourceAsStream("/nova/glasshouse-depth.png")!!.use {BitmapFactory.decodeStream(it)}
        val sized=Bitmap.createScaledBitmap(gray,side,side,true)
        val map=ByteArray(side*side) {(sized.getPixel(it%side,it/side) and 255).toByte()}
        val crop=cardCrop(source,524,295)
        val planes=depthPlanes(source,crop,map)
        assertNotNull(planes);planes!!
        val out=File("build/reports/nova-qa").apply {mkdirs()}
        fun save(name:String,bitmap:Bitmap)=File(out,name).outputStream().use {bitmap.compress(Bitmap.CompressFormat.PNG,100,it)}
        var now=0L
        val view=NovaDepthView(context).apply {layout(0,0,524,295);clock={now};show(planes,1) {true}}
        for((name,time) in listOf("rest" to 0L,"right" to reliefPeriodMs/4,"left" to reliefPeriodMs*3/4)) {
            now=time;view.advance()
            val frame=Bitmap.createBitmap(524,295,Bitmap.Config.ARGB_8888)
            view.draw(Canvas(frame))
            save("relief-$name.png",frame)
        }
        // The planes the mesh found: far dark, middle grey, near light.
        save("relief-levels.png",Bitmap.createBitmap(IntArray(planes.levels.size) {0xff000000.toInt() or 0x010101*(planes.levels[it]*127).toInt()},
            reliefColumns+1,reliefRows+1,Bitmap.Config.ARGB_8888).let {Bitmap.createScaledBitmap(it,524,295,true)})
    }
}
