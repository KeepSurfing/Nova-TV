package dev.plume

import android.graphics.Bitmap
import android.graphics.Rect
import dev.plume.accel.DepthModel
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/*
 * A card's picture parted into three planes by a depth map, and where each plane is at a moment. Nothing here touches a view.
 *
 * A depth map is DepthModel.SIZE² bytes, row by row, higher is nearer, relative to its own picture.
 *
 * Each plane moves as one block. The planes are not cut out: the picture is drawn through a mesh, and between two planes
 * it gives a little. Cut out, the model's soft edges left haze around subjects, and a wall or a floor that recedes was
 * torn in two.
 */
internal const val reliefColumns=48
internal const val reliefRows=27

/** The part of a picture a card shows, and the plane of each point of its mesh: 0 far, 1 middle, 2 near. */
internal class DepthPlanes(val picture:Bitmap,val levels:FloatArray,private val copied:Boolean) {
    val bytes get()=levels.size*4+if(copied) picture.allocationByteCount else 0
}

/** The part of [source] a view of [width]×[height] shows, as CENTER_CROP does. */
internal fun cardCrop(source:Bitmap,width:Int,height:Int):Rect {
    val across=source.width.toLong()*height
    val down=source.height.toLong()*width
    return if(across>down) {
        val w=(down/height).toInt().coerceIn(1,source.width)
        Rect((source.width-w)/2,0,(source.width-w)/2+w,source.height)
    } else {
        val h=(across/width).toInt().coerceIn(1,source.height)
        Rect(0,(source.height-h)/2,source.width,(source.height-h)/2+h)
    }
}

private fun scaled(source:Bitmap,crop:Rect,width:Int,height:Int):IntArray {
    val part=Bitmap.createBitmap(source,crop.left,crop.top,crop.width(),crop.height())
    val sized=Bitmap.createScaledBitmap(part,width,height,true)
    val pixels=IntArray(width*height)
    sized.getPixels(pixels,0,width,0,0,width,height)
    return pixels
}

/** What the model reads: the visible part stretched to its square, three bytes a pixel, red green blue. */
internal fun depthRgb(source:Bitmap,crop:Rect):ByteArray {
    val side=DepthModel.SIZE
    val pixels=scaled(source,crop,side,side)
    return ByteArray(side*side*3) {i->(pixels[i/3] shr (16-8*(i%3))).toByte()}
}

/**
 * The two depths that part the far, middle and near planes: those that make the three groups the most different from one
 * another (Otsu's criterion, three classes). Null when the map holds no such separation: a flat map, or a near plane that
 * would be a speck or almost the whole picture.
 */
internal fun depthCuts(map:ByteArray):Pair<Int,Int>? {
    val count=IntArray(256)
    for(b in map) count[b.toInt() and 255]++
    val weight=LongArray(257);val sum=LongArray(257)
    for(v in 0..255) {weight[v+1]=weight[v]+count[v];sum[v+1]=sum[v]+count[v].toLong()*v}
    fun score(from:Int,to:Int):Double {
        val w=weight[to]-weight[from]
        if(w==0L) return 0.0
        val s=(sum[to]-sum[from]).toDouble()
        return s*s/w
    }
    var best=-1.0;var cuts:Pair<Int,Int>?=null
    for(low in 1..254) for(high in low+1..255) {
        if(weight[low]==0L || weight[high]==weight[low] || weight[256]==weight[high]) continue
        val value=score(0,low)+score(low,high)+score(high,256)
        if(value>best) {best=value;cuts=low to high}
    }
    val found=cuts ?: return null
    val near=(weight[256]-weight[found.second]).toDouble()/map.size
    val far=weight[found.first].toDouble()/map.size
    // Where no pixel lies between two groups, the cut goes to the middle of the gap, not against the first of them.
    fun middle(cut:Int):Int {
        var under=cut-1;while(count[under]==0) under--
        var over=cut;while(count[over]==0) over++
        return (under+over+1)/2
    }
    return if(near>=.02 && near<=.75 && far>=.03) middle(found.first) to middle(found.second) else null
}

/** How much a point of depth [value] belongs to the plane that starts at [cut]. */
private fun share(value:Float,cut:Int):Float {
    val t=((value-cut)/(2f*EDGE)+.5f).coerceIn(0f,1f)
    return t*t*(3-2*t)
}
private const val EDGE=14f
/** Two neighbouring points of the mesh differ by this much of a plane at most, so that the picture never folds. */
internal const val reliefStep=.5f
/** A point is as near as the nearest thing this close to it, in map pixels: the model's edges are soft. */
private const val REACH=3

/**
 * The plane of each point of the mesh. The change from one plane to a farther one is spread over the farther side: what
 * stands in front keeps its shape. Null when [depthCuts] finds nothing to part.
 */
internal fun depthLevels(map:ByteArray):FloatArray? {
    val side=DepthModel.SIZE
    if(map.size!=side*side) return null
    val cuts=depthCuts(map) ?: return null
    val across=reliefColumns+1
    val levels=FloatArray(across*(reliefRows+1)) {i->
        val x=(i%across)*(side-1)/reliefColumns;val y=(i/across)*(side-1)/reliefRows
        var high=0
        for(v in maxOf(0,y-REACH)..minOf(side-1,y+REACH)) for(u in maxOf(0,x-REACH)..minOf(side-1,x+REACH))
            high=maxOf(high,map[v*side+u].toInt() and 255)
        share(high.toFloat(),cuts.first)+share(high.toFloat(),cuts.second)
    }
    // Two sweeps, as for a distance: each point rises to its highest neighbour less one step.
    for(forward in listOf(true,false)) {
        val order=if(forward) levels.indices else levels.indices.reversed()
        for(i in order) {
            val x=i%across;val y=i/across
            val back=if(forward) -1 else 1
            if(x+back in 0 until across) levels[i]=maxOf(levels[i],levels[i+back]-reliefStep)
            if(y+back in 0..reliefRows) levels[i]=maxOf(levels[i],levels[i+back*across]-reliefStep)
        }
    }
    return levels
}

/** The planes of the part [crop] of [source]. Null when the picture has no depth to show. */
internal fun depthPlanes(source:Bitmap,crop:Rect,map:ByteArray):DepthPlanes? {
    val levels=depthLevels(map) ?: return null
    val whole=crop.left==0 && crop.top==0 && crop.width()==source.width && crop.height()==source.height
    return DepthPlanes(if(whole) source else Bitmap.createBitmap(source,crop.left,crop.top,crop.width(),crop.height()),levels,!whole)
}

/** One full sway of the planes. */
internal const val reliefPeriodMs=6500L
/** The planes leave their place gently: at time 0 they are exactly the still picture. */
private const val reliefRampMs=600f
/** How far each plane, far to near, goes sideways, in widths of the card, and how much it is enlarged to hide its edges. */
private val reliefReach=floatArrayOf(-.010f,.008f,.026f)
private val reliefZoom=floatArrayOf(.045f,.060f,.075f)

internal class PlanePose(val scale:Float,val x:Float,val y:Float)

/**
 * Where the three planes of a card [width] wide are, [time] after they appeared. The sway starts toward the side the
 * carousel moved to ([direction], -1 or 1; 0 counts as 1).
 */
internal fun reliefPose(time:Long,direction:Int,width:Float):List<PlanePose> {
    val r=(time/reliefRampMs).coerceIn(0f,1f).let {it*it*(3-2*it)}
    val phase=2*PI*(time%reliefPeriodMs)/reliefPeriodMs
    val side=(if(direction<0) -1 else 1)*r*sin(phase).toFloat()
    val up=r*((cos(phase)-1)/2).toFloat()
    return (0..2).map {PlanePose(1f+reliefZoom[it]*r,reliefReach[it]*side*width,reliefReach[it]*up*.35f*width)}
}

/** The points of the mesh of a card [width]×[height], each where its plane, or the way between two planes, is now. */
internal fun reliefMesh(points:FloatArray,levels:FloatArray,poses:List<PlanePose>,width:Float,height:Float) {
    val across=reliefColumns+1
    for(i in levels.indices) {
        val level=levels[i]
        val low=level.toInt().coerceIn(0,1);val t=level-low
        val a=poses[low];val b=poses[low+1]
        val scale=a.scale+(b.scale-a.scale)*t
        val x=(i%across)*width/reliefColumns;val y=(i/across)*height/reliefRows
        points[i*2]=width/2+(x-width/2)*scale+a.x+(b.x-a.x)*t
        points[i*2+1]=height/2+(y-height/2)*scale+a.y+(b.y-a.y)*t
    }
}
