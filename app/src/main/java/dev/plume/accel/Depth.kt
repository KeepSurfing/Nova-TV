package dev.plume.accel

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.os.Build
import android.util.Log
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest

/**
 * The one real model the lab knows. It is not part of NOVA: the owner copies it, and a photo of their choice, into
 * NOVA's own files folder. No other file is loaded, and no picture NOVA holds for its own screens is ever read.
 */
internal object DepthModel {
    const val FILE="midas_v2_1_small_quant.tflite"
    const val BYTES=17_779_248L
    const val SHA256="a8e71bf6201e5f4af9ef236282672dcb3fc3dd4e4c3d3c22f3786fb919f00a27"
    const val NAME="midas-v2.1-small-int8-nxp-256"
    const val SIZE=256
    const val FOLDER="nova-depth"
    val photos=listOf("photo.jpg","photo.jpeg","photo.png","photo.webp")
    /** Written after a run on a photo, for the lab to show them. */
    const val INPUT_PICTURE="input.png"
    const val DEPTH_PICTURE="depth.png"

    fun folder(files:File?):File? = files?.resolve(FOLDER)
    fun photo(folder:File?):File? = photos.firstNotNullOfOrNull {name->folder?.resolve(name)?.takeIf {it.isFile}}

    /** Why the file cannot be used, null when it is exactly the model that was measured and licensed. */
    fun refusal(file:File?,bytes:Long=BYTES,sha256:String=SHA256):String? {
        if(file==null || !file.isFile) return say("Modèle absent du dossier $FOLDER de NOVA.","Model absent from NOVA's $FOLDER folder.")
        val other=say("Le fichier n’est pas le modèle attendu (taille ou empreinte différente) : il n’est pas chargé.",
            "The file is not the expected model (different size or checksum): it is not loaded.")
        if(file.length()!=bytes) return other
        val digest=MessageDigest.getInstance("SHA-256")
        file.inputStream().use {source->val buffer=ByteArray(1 shl 16);while(true) {val n=source.read(buffer);if(n<0) break;digest.update(buffer,0,n)}}
        return if(digest.digest().joinToString("") {"%02x".format(it)}==sha256) null else other
    }
}

internal class DepthSetup(val threads:Int,val xnnpack:Boolean,/** The exact NNAPI device name, null for the CPU. */ val accelerator:String?)

internal interface DepthSession:AutoCloseable {
    /** Both buffers are direct, native order, FP32. */
    fun invoke(input:ByteBuffer,output:ByteBuffer)
}

/** The model runtime of the lab build; [depthRuntime] gives none in a normal NOVA. */
internal interface DepthRuntime {
    val name:String
    fun open(model:File,setup:DepthSetup):DepthSession
    /** The same from the model's bytes, in a direct buffer: the model a build carries is not a file. */
    fun open(model:ByteBuffer,setup:DepthSetup):DepthSession=throw UnsupportedOperationException()
}

/** What TensorFlow Lite said it gave to a delegate, out of the whole graph. */
internal class Delegated(val replaced:Int,val total:Int,val partitions:Int) {
    val whole:Boolean get()=replaced>=total
    fun text()="$replaced / $total "+say("opérations","operations")+(if(partitions>1) " · $partitions "+say("morceaux","partitions") else "")
}

private val replacing=Regex("""Replacing (\d+) out of (\d+) node\(s\) with delegate \((\w+)\) node, yielding (\d+) partitions""")

internal fun parseDelegation(lines:List<String>,delegate:String):Delegated? = lines.mapNotNull {replacing.find(it)}
    .lastOrNull {it.groupValues[3]==delegate}?.let {Delegated(it.groupValues[1].toInt(),it.groupValues[2].toInt(),it.groupValues[4].toInt())}

/** The line by which NNAPI says that a driver failed while it was asked about the model. */
internal fun driverFailure(lines:List<String>):String? = lines.firstOrNull {it.contains("failed with code")}?.trim()?.take(200)

/** Runs [block] and gives the lines the runtime logged meanwhile. */
internal fun interface RuntimeLog {
    fun during(block:()->Unit):List<String>
}

/** The benchmark process reads its own log, which Android allows without any permission. */
internal val processLog=RuntimeLog {block->
    val marker="mark-"+System.nanoTime()
    Log.i("novalab",marker)
    block()
    runCatching {
        val reader=Runtime.getRuntime().exec(arrayOf("logcat","-d","-v","raw","--pid="+android.os.Process.myPid(),"-s","tflite:V","novalab:V","Manager:E"))
        val lines=reader.inputStream.bufferedReader().readLines()
        reader.destroy()
        val from=lines.indexOfLast {it.contains(marker)}
        if(from<0) emptyList() else lines.drop(from+1)
    }.getOrDefault(emptyList())
}

/** A picture with edges, a ramp and shapes, so that a run without a photo still computes something. */
internal fun depthTestPicture():Bitmap {
    val side=DepthModel.SIZE
    val bitmap=Bitmap.createBitmap(side,side,Bitmap.Config.ARGB_8888)
    val canvas=Canvas(bitmap)
    val paint=Paint(Paint.ANTI_ALIAS_FLAG)
    paint.shader=LinearGradient(0f,0f,0f,side.toFloat(),0xff2a4a7a.toInt(),0xffc8a070.toInt(),Shader.TileMode.CLAMP)
    canvas.drawRect(0f,0f,side.toFloat(),side.toFloat(),paint)
    paint.shader=null
    paint.color=0xff203020.toInt();canvas.drawRect(0f,side*.62f,side.toFloat(),side.toFloat(),paint)
    paint.color=0xffd8d8e0.toInt();canvas.drawCircle(side*.35f,side*.55f,side*.2f,paint)
    paint.color=0xff803828.toInt();canvas.drawRect(side*.6f,side*.3f,side*.85f,side*.7f,paint)
    return bitmap
}

/** The owner's photo, upright and no larger than needed. Null when it cannot be decoded. */
internal fun decodePhoto(file:File,limit:Int=1024):Bitmap? = runCatching {
    if(Build.VERSION.SDK_INT>=28) ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) {decoder,info,_->
        decoder.allocator=ImageDecoder.ALLOCATOR_SOFTWARE
        val longest=maxOf(info.size.width,info.size.height)
        if(longest>limit) decoder.setTargetSize(maxOf(info.size.width*limit/longest,1),maxOf(info.size.height*limit/longest,1))
    } else {
        val bounds=BitmapFactory.Options().apply {inJustDecodeBounds=true}
        BitmapFactory.decodeFile(file.path,bounds)
        var sample=1
        while(maxOf(bounds.outWidth,bounds.outHeight)/sample>limit) sample*=2
        BitmapFactory.decodeFile(file.path,BitmapFactory.Options().apply {inSampleSize=sample})
    }
}.getOrNull()

/** The whole picture stretched to the model's square: RGB, 0 to 1, no mean or deviation, as the model card gives it. */
internal fun depthInput(source:Bitmap):FloatArray {
    val side=DepthModel.SIZE
    val scaled=Bitmap.createScaledBitmap(source,side,side,true)
    val pixels=IntArray(side*side)
    scaled.getPixels(pixels,0,side,0,0,side,side)
    if(scaled!==source) scaled.recycle()
    val out=FloatArray(side*side*3)
    for(i in pixels.indices) {
        out[i*3]=((pixels[i] shr 16) and 255)/255f
        out[i*3+1]=((pixels[i] shr 8) and 255)/255f
        out[i*3+2]=(pixels[i] and 255)/255f
    }
    return out
}

/** The answer as grays, nearer is brighter. The values are relative to this picture only. */
internal fun depthGray(values:FloatArray):IntArray {
    var low=Float.MAX_VALUE;var high=-Float.MAX_VALUE
    for(v in values) if(v.isFinite()) {low=minOf(low,v);high=maxOf(high,v)}
    val span=if(high>low) high-low else 1f
    return IntArray(values.size) {i->
        val g=if(values[i].isFinite()) ((values[i]-low)/span*255f).toInt().coerceIn(0,255) else 0
        (0xff shl 24) or (g shl 16) or (g shl 8) or g
    }
}

/** Writes the photo and its depth map in the photo's own proportions. */
internal fun writeDepthPictures(folder:File,photo:Bitmap,values:FloatArray,limit:Int=640) {
    val longest=maxOf(photo.width,photo.height)
    val width=maxOf(photo.width*minOf(limit,longest)/longest,1)
    val height=maxOf(photo.height*minOf(limit,longest)/longest,1)
    fun write(bitmap:Bitmap,name:String) {
        val sized=Bitmap.createScaledBitmap(bitmap,width,height,true)
        folder.resolve(name).outputStream().use {sized.compress(Bitmap.CompressFormat.PNG,100,it)}
    }
    write(photo,DepthModel.INPUT_PICTURE)
    write(Bitmap.createBitmap(depthGray(values),DepthModel.SIZE,DepthModel.SIZE,Bitmap.Config.ARGB_8888),DepthModel.DEPTH_PICTURE)
}

private fun direct(floats:Int)=ByteBuffer.allocateDirect(floats*4).order(ByteOrder.nativeOrder())

/** A session as the runner sees it. The copies in and out are part of the time; the invocation alone is [Timing.compute]. */
private class DepthGraph(private val session:DepthSession,override val report:DelegationReport?):CompiledGraph {
    private val input=direct(DepthModel.SIZE*DepthModel.SIZE*3)
    private val output=direct(DepthModel.SIZE*DepthModel.SIZE)
    override fun run(input:FloatArray,output:FloatArray):Timing {
        val start=System.nanoTime()
        this.input.rewind();this.input.asFloatBuffer().put(input);this.output.rewind()
        val invoked=System.nanoTime()
        session.invoke(this.input,this.output)
        val done=System.nanoTime()
        this.output.rewind();this.output.asFloatBuffer().get(output)
        return Timing(System.nanoTime()-start,done-invoked)
    }
    override fun close()=session.close()
}

/**
 * The depth model on each path of the lab, by the same protocol as the synthetic graphs. The reference is TensorFlow
 * Lite's own CPU kernels on one thread. An NNAPI run asks for one named driver without the NNAPI reference CPU, but
 * TensorFlow Lite keeps on its CPU what the driver refuses: what it reports having delegated decides the status.
 */
internal class DepthBench(
    private val folder:File?,
    private val runtime:DepthRuntime?,
    private val devices:()->NnapiDevices={NovaNative.failure?.let {error(it)};queryNnapi()},
    private val log:RuntimeLog=processLog,
    private val check:(File?)->String? = {DepthModel.refusal(it)},
) {
    fun run(runner:BenchmarkRunner,job:AccelJob,base:AccelRecord):AccelRecord {
        val model=folder?.resolve(DepthModel.FILE)
        val file=DepthModel.photo(folder)
        val photo=file?.let {decodePhoto(it)}
        var accelerator:String?=null
        var answer:FloatArray?=null
        val record=runner.measure(job.backend,Workload.DEPTH,DepthModel.SIZE,Precision.INT8,job.threads,DepthModel.NAME,base,probe={
            val engine=runtime ?: return@measure Capability(false,reason=say("Ce build n’embarque pas TensorFlow Lite.","This build does not carry TensorFlow Lite."))
            if(job.backend==BackendId.GPU) throw BackendFailure(Status.UNSUPPORTED,say("Pas de délégué GPU dans ce build.","No GPU delegate in this build."))
            check(model)?.let {return@measure Capability(false,runtime=engine.name,reason=it)}
            var driver:String?=null
            job.backend.device?.let {wanted->
                val found=try {devices()} catch(e:IllegalStateException) {return@measure Capability(false,runtime=engine.name,reason=e.message.orEmpty())}
                val match=found.named(wanted).firstOrNull() ?: return@measure Capability(false,runtime=engine.name,
                    reason=say("Aucun appareil NNAPI dont le nom contient « $wanted ».","No NNAPI device whose name contains \"$wanted\"."))
                accelerator=match.name;driver=match.version
            }
            val source=if(photo!=null) say("Image : la photo du dossier ${DepthModel.FOLDER}.","Picture: the photo of the ${DepthModel.FOLDER} folder.")
                else say("Image : mire de synthèse, faute de photo lisible.","Picture: a synthetic pattern, for want of a readable photo.")
            Capability(true,accelerator=accelerator,driver=driver,runtime=engine.name,
                limits=source+if(accelerator==null) "" else " "+say("Une exécution par le pilote ne prouve pas qu’un accélérateur dédié a calculé.",
                    "A run by the driver does not prove that a dedicated accelerator computed."))
        },prepare={
            val engine=runtime!!
            val input=depthInput(photo ?: depthTestPicture())
            val reference=FloatArray(DepthModel.SIZE*DepthModel.SIZE)
            DepthGraph(engine.open(model!!,DepthSetup(1,false,null)),null).use {it.run(input,reference)}
            Prepared(input,reference) {
                val xnnpack=job.backend==BackendId.CPU_OPTIMIZED_ARM32
                var session:DepthSession?=null
                val lines=log.during {session=engine.open(model,DepthSetup(job.threads,xnnpack,accelerator))}
                val opened=session!!
                val report=when {
                    accelerator!=null->{
                        val taken=parseDelegation(lines,"TfLiteNnapiDelegate")
                        val failed=driverFailure(lines)
                        if(taken==null && failed!=null) {
                            opened.close()
                            throw BackendFailure(Status.COMPILATION_FAILED,say("Le pilote a échoué : ","The driver failed: ")+failed)
                        }
                        if(taken!=null && taken.replaced==0) {
                            opened.close()
                            throw BackendFailure(Status.UNSUPPORTED,say("Le pilote ne prend aucune opération du modèle.","The driver takes no operation of the model."))
                        }
                        when {
                            taken==null->DelegationReport(Status.DELEGATION_UNKNOWN,say("non confirmée","not confirmed"),
                                say("TensorFlow Lite n’a pas indiqué ce que le pilote a pris : son CPU peut avoir tout calculé.",
                                    "TensorFlow Lite did not say what the driver took: its CPU may have computed everything."))
                            taken.whole->DelegationReport(null,taken.text(),"")
                            else->DelegationReport(Status.PARTIAL_DELEGATION,taken.text(),
                                say("Le reste est calculé par le CPU de TensorFlow Lite.","The rest is computed by TensorFlow Lite's CPU."))
                        }
                    }
                    xnnpack->DelegationReport(null,parseDelegation(lines,"TfLiteXNNPackDelegate")?.let {"XNNPACK "+it.text()} ?: "XNNPACK ?","")
                    else->DelegationReport(null,say("noyaux de base","built-in kernels"),"")
                }
                val graph=DepthGraph(opened,report)
                object:CompiledGraph by graph {
                    override fun run(input:FloatArray,output:FloatArray)=graph.run(input,output).also {answer=output}
                }
            }
        })
        // Only an accepted answer is kept, and only for the owner's photo. Photo and map are written together, so the lab
        // never shows one run's map beside another picture.
        val accepted=record.status in listOf(Status.EXECUTION_VERIFIED,Status.PARTIAL_DELEGATION,Status.DELEGATION_UNKNOWN) && record.medianMs!=null
        val target=folder
        val map=answer
        if(target!=null && accepted && map!=null && photo!=null) runCatching {writeDepthPictures(target,photo,map)}
        // A runtime's own message may name the file: the export carries no path.
        return if(target==null) record else record.copy(detail=record.detail.replace(target.path,DepthModel.FOLDER))
    }
}
