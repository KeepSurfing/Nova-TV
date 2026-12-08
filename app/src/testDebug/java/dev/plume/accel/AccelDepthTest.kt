package dev.plume.accel

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.nio.ByteBuffer
import java.nio.file.Files
import java.security.MessageDigest

/** The depth model's path through the bench, with a runtime made for the test: TensorFlow Lite is not on the host. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AccelDepthTest {
    private class Meter:dev.plume.accel.Meter {
        private var now=0L
        override fun memory()=MemoryReading(1000,null,null)
        override fun resetPeak() {}
        override fun peakRssKb():Int?=null
        override fun cpuMs()=0L
        override fun nanos():Long {now+=1_000_000;return now}
        override fun thermal():String?=null
    }

    /** Answers a ramp; [offset] makes a path disagree with the reference. */
    private class Runtime(private val offset:(DepthSetup)->Float={0f}):DepthRuntime {
        override val name="fake"
        val opened=mutableListOf<DepthSetup>()
        var closed=0
        override fun open(model:File,setup:DepthSetup):DepthSession {
            opened+=setup
            return object:DepthSession {
                override fun invoke(input:ByteBuffer,output:ByteBuffer) {
                    val out=output.asFloatBuffer()
                    for(i in 0 until out.capacity()) out.put(i,(i/DepthModel.SIZE).toFloat()+offset(setup))
                }
                override fun close() {closed++}
            }
        }
    }

    private val devices={NnapiDevices(1000008,listOf(NnapiDevice("mtk-mdla_shim",4,"5.1.1",30)))}
    private fun folder()=Files.createTempDirectory("depth").toFile()
    private fun job(backend:BackendId,threads:Int=1)=AccelJob(backend,Workload.DEPTH,DepthModel.SIZE,Precision.INT8,threads)
    private fun log(vararg lines:String)=RuntimeLog {block->block();lines.toList()}
    private fun replaced(n:Int,partitions:Int=1)="Replacing $n out of 138 node(s) with delegate (TfLiteNnapiDelegate) node, yielding $partitions partitions for the whole graph."
    private fun bench(folder:File,runtime:DepthRuntime?,log:RuntimeLog=log(),check:(File?)->String? = {null})=DepthBench(folder,runtime,devices,log,check)
    private fun DepthBench.measure(job:AccelJob)=run(BenchmarkRunner(Meter(),{null},{false},warmups=1,samples=3),job,job.record(Status.NOT_TESTED))

    private fun photo(folder:File) {
        val picture=Bitmap.createBitmap(320,180,Bitmap.Config.ARGB_8888).apply {eraseColor(0xffff0000.toInt())}
        folder.resolve("photo.png").outputStream().use {picture.compress(Bitmap.CompressFormat.PNG,100,it)}
    }

    @Test fun onlyTheExactModelIsLoaded() {
        val folder=folder();val file=folder.resolve("m")
        assertNotNull(DepthModel.refusal(file))
        file.writeText("model")
        val sum=MessageDigest.getInstance("SHA-256").digest("model".toByteArray()).joinToString("") {"%02x".format(it)}
        assertNull(DepthModel.refusal(file,5,sum))
        assertNotNull(DepthModel.refusal(file,6,sum))
        assertNotNull(DepthModel.refusal(file,5,DepthModel.SHA256))
        assertNotNull("the real size and checksum by default",DepthModel.refusal(file))
    }

    @Test fun thePictureGoesInAsRgbFromZeroToOne() {
        val red=Bitmap.createBitmap(40,20,Bitmap.Config.ARGB_8888).apply {eraseColor(0xffff8000.toInt())}
        val input=depthInput(red)
        assertEquals(DepthModel.SIZE*DepthModel.SIZE*3,input.size)
        assertEquals(1f,input[0],0f);assertEquals(128/255f,input[1],1e-6f);assertEquals(0f,input[2],0f)
        val gray=depthGray(floatArrayOf(2f,4f,6f,Float.NaN))
        assertEquals(listOf(0xff000000,0xff7f7f7f,0xffffffff,0xff000000).map {it.toInt()},gray.toList())
        assertEquals(0xff000000.toInt(),depthGray(floatArrayOf(3f,3f))[0])
    }

    @Test fun theDelegationIsReadFromTheRuntimeLog() {
        val partial=parseDelegation(listOf("Created TensorFlow Lite delegate for NNAPI.",replaced(120,3)),"TfLiteNnapiDelegate")!!
        assertEquals(120,partial.replaced);assertEquals(138,partial.total);assertEquals(3,partial.partitions);assertFalse(partial.whole)
        assertTrue(parseDelegation(listOf(replaced(138)),"TfLiteNnapiDelegate")!!.whole)
        assertNull(parseDelegation(listOf(replaced(138)),"TfLiteXNNPackDelegate"))
        assertNull(parseDelegation(emptyList(),"TfLiteNnapiDelegate"))
    }

    @Test fun theStatusOfAnNnapiRunFollowsWhatWasDelegated() {
        for((line,status) in listOf(replaced(138) to Status.EXECUTION_VERIFIED,replaced(120,3) to Status.PARTIAL_DELEGATION,
            "nothing about it" to Status.DELEGATION_UNKNOWN,replaced(0) to Status.UNSUPPORTED,
            "getSupportedOperations failed with code GENERAL_FAILURE: Device.cpp:210" to Status.COMPILATION_FAILED)) {
            val runtime=Runtime()
            val record=bench(folder(),runtime,log(line)).measure(job(BackendId.NNAPI_MDLA))
            assertEquals(line,status,record.status)
            assertEquals("mtk-mdla_shim",record.accelerator)
            assertEquals("every session is given back",runtime.opened.size,runtime.closed)
            // The reference first, on the CPU alone, then the driver asked for.
            assertEquals(listOf(null,"mtk-mdla_shim"),runtime.opened.map {it.accelerator})
            assertFalse(runtime.opened[0].xnnpack)
        }
    }

    @Test fun theCpuPathsRunAndAWrongAnswerIsRefused() {
        val runtime=Runtime()
        val record=bench(folder(),runtime).measure(job(BackendId.CPU_OPTIMIZED_ARM32,4))
        assertEquals(Status.EXECUTION_VERIFIED,record.status);assertEquals(Workload.DEPTH,record.workload)
        assertEquals(DepthModel.NAME,record.model);assertNotNull(record.medianMs);assertEquals(3,record.samples)
        assertEquals(4,runtime.opened[1].threads);assertTrue(runtime.opened[1].xnnpack)
        val wrong=Runtime {if(it.xnnpack) 100f else 0f}
        assertEquals(Status.INVALID_OUTPUT,bench(folder(),wrong).measure(job(BackendId.CPU_OPTIMIZED_ARM32)).status)
    }

    @Test fun whatIsMissingIsSaidAndNothingIsOpened() {
        val runtime=Runtime()
        assertEquals(Status.UNAVAILABLE,bench(folder(),null).measure(job(BackendId.CPU_REFERENCE)).status)
        assertEquals(Status.UNAVAILABLE,bench(folder(),runtime,check={"absent"}).measure(job(BackendId.CPU_REFERENCE)).status)
        assertEquals(Status.UNSUPPORTED,bench(folder(),runtime).measure(job(BackendId.GPU)).status)
        assertEquals(Status.UNAVAILABLE,bench(folder(),runtime).measure(job(BackendId.NNAPI_NEURON)).status)
        assertTrue(runtime.opened.isEmpty())
    }

    @Test fun aFailingRuntimeLeavesNoPathInTheRecord() {
        val folder=folder()
        val broken=object:DepthRuntime {
            override val name="broken"
            override fun open(model:File,setup:DepthSetup):DepthSession=throw IllegalArgumentException("cannot read "+model.path)
        }
        val record=bench(folder,broken).measure(job(BackendId.CPU_REFERENCE))
        assertEquals(Status.COMPILATION_FAILED,record.status)
        assertFalse(record.detail,record.detail.contains(folder.path))
        assertTrue(record.detail.contains(DepthModel.FILE))
    }

    @Test fun picturesAreWrittenForTheOwnersPhotoOnly() {
        val folder=folder()
        bench(folder,Runtime()).measure(job(BackendId.CPU_REFERENCE))
        assertFalse("none for the synthetic pattern",folder.resolve(DepthModel.DEPTH_PICTURE).exists())
        photo(folder)
        val record=bench(folder,Runtime()).measure(job(BackendId.CPU_REFERENCE))
        assertEquals(Status.EXECUTION_VERIFIED,record.status)
        for(name in listOf(DepthModel.INPUT_PICTURE,DepthModel.DEPTH_PICTURE)) {
            val picture=BitmapFactory.decodeFile(folder.resolve(name).path)
            assertEquals(name,320 to 180,picture.width to picture.height)
        }
        assertFalse("the record names no file of the owner",record.limits.contains(".png"))
    }
}
