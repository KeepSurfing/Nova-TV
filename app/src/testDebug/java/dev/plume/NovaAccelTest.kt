package dev.plume

import android.content.ComponentCallbacks2
import android.content.ComponentName
import android.content.ServiceConnection
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.os.Messenger
import android.view.View
import dev.plume.accel.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.Duration

/** The acceleration lab's screen, its process life and the memory it gives back. No benchmark process on the host. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-w960dp-h540dp-land-television-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NovaAccelTest {
    private fun idle(ms:Long=100)=shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))

    /** A benchmark process made of a Messenger on the test's own looper. */
    private class FakeLink(private val accept:Boolean=true,private val connect:Boolean=true):AccelLink {
        var connection:ServiceConnection?=null
        var opened=0
        var closed=0
        val killed=mutableListOf<Int>()
        val received=mutableListOf<Int>()
        var jobs:List<AccelJob> = emptyList()
        var reply:Messenger?=null
        private val service=Messenger(Handler(Looper.getMainLooper()) {m->
            received+=m.what
            if(m.what==MSG_RUN || m.what==MSG_DISCOVER) {
                reply=m.replyTo;jobs=AccelJob.list(m.data.getString(ACCEL_DATA,"[]"))
                send(MSG_HELLO,Bundle().apply {putInt("pid",4242)})
            }
            true
        })
        fun send(what:Int,data:Bundle=Bundle()) {reply!!.send(Message.obtain(null,what).apply {this.data=data})}
        fun started(job:AccelJob)=send(MSG_STARTED,Bundle().apply {putString(ACCEL_DATA,job.json().toString())})
        fun finished(record:AccelRecord)=send(MSG_RECORD,Bundle().apply {putString(ACCEL_DATA,record.json().toString())})
        override fun open(connection:ServiceConnection):Boolean {
            opened++;this.connection=connection
            if(accept && connect) Handler(Looper.getMainLooper()).post {connection.onServiceConnected(ComponentName("t","t"),service.binder)}
            return accept
        }
        override fun close(connection:ServiceConnection) {closed++}
        override fun kill(pid:Int) {killed+=pid}
    }

    private fun store()=AccelStore(File.createTempFile("accel",".json").also {it.delete()})
    private fun client(link:FakeLink,store:AccelStore=store(),changed:()->Unit={})=NovaAccel(store,link,{null},changed)
    private val jobs=listOf(AccelJob(BackendId.CPU_REFERENCE,Workload.NETWORK,64,Precision.FP32,1),AccelJob(BackendId.GPU,Workload.NETWORK,64,Precision.FP32,1))

    @Test fun nothingIsBoundUntilAButtonAsksForIt() {
        val link=FakeLink();val accel=client(link)
        idle()
        assertEquals(0,link.opened);assertFalse(accel.running);assertFalse(accel.loaded)
        accel.cancel();accel.release();assertEquals(0,link.opened);assertTrue(link.killed.isEmpty())
    }

    @Test fun resultsAreStoredAsTheyComeAndReleaseLetsGo() {
        val link=FakeLink();val store=store();val accel=client(link,store)
        accel.run(jobs,true,"d","l");idle()
        assertEquals(jobs,link.jobs);assertTrue(accel.running);assertEquals(2,accel.total)
        link.started(jobs[0]);idle();assertEquals(jobs[0],accel.job)
        link.finished(jobs[0].record(Status.EXECUTION_VERIFIED));idle();assertEquals(1,accel.done)
        link.started(jobs[1]);link.finished(jobs[1].record(Status.UNAVAILABLE));link.send(MSG_DONE);idle()
        assertFalse(accel.running);assertTrue("kept until released",accel.loaded)
        assertEquals(listOf(Status.EXECUTION_VERIFIED,Status.UNAVAILABLE),store.all().map {it.status})
        accel.run(jobs.take(1),true,"d","l");idle()
        assertEquals("the same process serves the next run",1,link.opened)
        link.send(MSG_DONE);idle()
        accel.release()
        assertFalse(accel.loaded);assertEquals(1,link.closed);assertTrue("an idle process ends by itself once unbound",link.killed.isEmpty())
    }

    @Test fun aRefusedOrSilentProcessIsReportedUnavailable() {
        val refused=store();val a=client(FakeLink(accept=false),refused)
        a.run(jobs,true,"d","l");idle()
        assertFalse(a.running);assertFalse(a.loaded);assertEquals(listOf(Status.UNAVAILABLE,Status.UNAVAILABLE),refused.all().map {it.status})
        val silent=store();val b=client(FakeLink(connect=false),silent)
        b.run(jobs,true,"d","l");idle(accelConnectMs-500);assertTrue(b.running)
        idle(1000);assertFalse(b.running);assertEquals(2,silent.all().size);assertTrue(silent.all().all {it.status==Status.UNAVAILABLE})
    }

    @Test fun aDeadProcessFailsItsJobAndTheOthersGoOnInANewOne() {
        val link=FakeLink();val store=store();val accel=client(link,store)
        accel.run(jobs,true,"d","l");idle()
        link.started(jobs[0]);idle()
        link.connection!!.onServiceDisconnected(ComponentName("t","t"));idle()
        assertEquals(Status.EXECUTION_FAILED,store.all().single().status)
        assertEquals(2,link.opened);assertEquals(listOf(jobs[1]),link.jobs);assertTrue(accel.running)
        link.started(jobs[1]);idle()
        link.connection!!.onServiceDisconnected(ComponentName("t","t"));idle()
        assertFalse(accel.running);assertEquals(2,store.all().size);assertEquals(2,link.opened)
    }

    @Test fun cancellingAsksFirstAndEndsAProcessThatDoesNotAnswer() {
        val link=FakeLink();val store=store();val accel=client(link,store)
        accel.run(jobs,true,"d","l");idle()
        link.started(jobs[0]);idle()
        accel.cancel();idle()
        assertTrue(MSG_CANCEL in link.received);assertTrue(link.killed.isEmpty())
        idle(accelCancelMs+200)
        assertFalse(accel.running);assertEquals(listOf(4242),link.killed);assertTrue(store.all().all {it.status==Status.CANCELLED})
        // A process that answers in time is not killed.
        val calm=FakeLink();val other=client(calm)
        other.run(jobs.take(1),true,"d","l");idle()
        calm.started(jobs[0]);other.cancel();calm.finished(jobs[0].record(Status.CANCELLED));calm.send(MSG_DONE);idle(accelCancelMs+200)
        assertTrue(calm.killed.isEmpty());assertTrue(other.loaded)
    }

    @Test fun discoveryKeepsTheFactsAndTheExportCarriesJsonAndCsv() {
        val link=FakeLink();val store=store();val accel=client(link,store)
        accel.discover(true);idle()
        assertEquals(MSG_DISCOVER,link.received.single())
        link.send(MSG_FACTS,Bundle().apply {putString(ACCEL_DATA,factsJson(listOf(Fact("GPU","Moteur","Mali","OpenGL ES"))))});link.send(MSG_DONE);idle()
        assertFalse(accel.running);assertEquals("Mali",store.discovered().single().value)
        val folder=File(RuntimeEnvironment.getApplication().cacheDir,"export").apply {mkdirs()}
        val (json,csv)=accel.export(folder)!!
        assertTrue(json.readText().contains("Mali"));assertTrue(csv.readText().startsWith("at,backend"))
        assertNull(accel.export(null))
    }

    private fun lab(block:(NovaHomeActivity)->Unit) {
        val ctrl=Robolectric.buildActivity(NovaHomeActivity::class.java).setup()
        try {val a=ctrl.get();idle(500);block(a)} finally {ctrl.pause().stop().destroy()}
    }

    private fun render(a:NovaHomeActivity,name:String) {
        val root=a.window.decorView
        val bitmap=Bitmap.createBitmap(root.width,root.height,Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bitmap))
        File("build/reports/nova-qa").apply {mkdirs()}.resolve("$name.png").outputStream().use {bitmap.compress(Bitmap.CompressFormat.PNG,100,it)}
        bitmap.recycle()
    }

    @Test fun theLabIsOffByDefaultAndOpeningItRunsNothing() = lab {a->
        assertNull("no service started with NOVA",shadowOf(a.application).nextStartedService)
        a.go("diag:lab-accel");idle(400)
        assertFalse(a.accel.running);assertFalse(a.accel.loaded)
        assertNull(shadowOf(a.application).nextStartedService)
        for(tag in listOf("diag:lab-accel","accel-pick:0","accel-pick:4","accel-act:0","accel-act:5","diag-line:0"))
            assertNotNull(tag,a.ui.findViewWithTag<View>(tag))
        assertTrue(a.accel.store.all().isEmpty())
        render(a,"lab-accel-empty")
    }

    @Test fun measuredAndRefusedEnginesAreShownSideBySide() = lab {a->
        fun record(job:AccelJob,status:Status,median:Float?=null,detail:String="")=job.record(status,detail).copy(medianMs=median,p95Ms=median?.times(1.1f),maxMs=median?.times(1.3f),
            coldMs=median?.times(2f),compileMs=median?.div(2f),initMs=.4f)
        val all=comparisonJobs(Workload.NETWORK,64,Precision.FP32,4)
        a.accel.store.put(record(all[0],Status.EXECUTION_VERIFIED,120f))
        a.accel.store.put(record(all[1],Status.EXECUTION_VERIFIED,18f))
        a.accel.store.put(record(all[3],Status.EXECUTION_VERIFIED,7.5f))
        a.accel.store.put(record(all[4],Status.INVALID_OUTPUT,null,"max 0.4"))
        a.accel.store.put(record(all[5],Status.PARTIAL_DELEGATION,null,"RESIZE ×2"))
        a.accel.store.put(record(all[6],Status.UNAVAILABLE,null,"absent"))
        assertEquals(7.5f,shownRecord(a.accel.store.all(),BackendId.CPU_OPTIMIZED_ARM32)!!.medianMs!!,0f)
        a.go("diag:lab-accel");idle(400)
        val state=a.ui.findViewWithTag<View>("diag-line:0") as android.view.ViewGroup
        val texts=(0 until state.childCount).map {(state.getChildAt(it) as android.widget.TextView).text.toString()}
        assertEquals(listOf("État","Exécution vérifiée","Exécution vérifiée","Résultat faux","Délégation partielle","Indisponible"),texts)
        render(a,"lab-accel-results")
    }

    @Test fun scrolledRowsStayUnderTheButtons() = lab {a->
        a.go("diag:lab-accel");idle(400)
        val scroll=generateSequence(a.ui.findViewWithTag<View>("diag-line:0").parent) {it.parent}.filterIsInstance<android.widget.ScrollView>().first()
        assertTrue((scroll.parent as android.view.ViewGroup).clipChildren)
        scroll.scrollTo(0,10000);idle(200)
        assertTrue(scroll.scrollY>0)
        render(a,"lab-accel-scrolled")
    }

    private fun offering(depth:Boolean,block:()->Unit) {
        val before=depthOffered;depthOffered=depth
        try {block()} finally {depthOffered=before}
    }

    @Test fun aNormalBuildOffersNoModel() = lab {a->
        offering(false) {
            AccelChoice(a).workload=Workload.DEPTH
            assertEquals("a choice left by the lab build is not kept",Workload.NETWORK,AccelChoice(a).workload)
        }
    }

    @Test fun theLabBuildShowsTheModelItsFolderAndTheDepthMap() = lab {a->
        offering(true) {
            val folder=DepthModel.folder(a.getExternalFilesDir(null))!!.apply {mkdirs()}
            fun picture(name:String,color:Int) {
                val bitmap=Bitmap.createBitmap(640,360,Bitmap.Config.ARGB_8888).apply {eraseColor(color)}
                folder.resolve(name).outputStream().use {bitmap.compress(Bitmap.CompressFormat.PNG,100,it)}
            }
            picture(DepthModel.INPUT_PICTURE,0xff356090.toInt());picture(DepthModel.DEPTH_PICTURE,0xff808080.toInt())
            AccelChoice(a).workload=Workload.DEPTH
            val jobs=comparisonJobs(Workload.DEPTH,DepthModel.SIZE,Precision.INT8,4)
            a.accel.store.put(jobs[1].record(Status.EXECUTION_VERIFIED).copy(medianMs=90f,delegation="XNNPACK 120 / 138 opérations"))
            a.accel.store.put(jobs[5].record(Status.PARTIAL_DELEGATION).copy(medianMs=40f,delegation="120 / 138 opérations · 3 morceaux",accelerator="mtk-mdla_shim"))
            a.accel.store.put(jobs[6].record(Status.DELEGATION_UNKNOWN).copy(medianMs=60f,delegation="non confirmée",accelerator="mtk-neuron_shim"))
            a.go("diag:lab-accel");idle(400)
            val state=a.ui.findViewWithTag<View>("diag-line:0") as android.view.ViewGroup
            val texts=(0 until state.childCount).map {(state.getChildAt(it) as android.widget.TextView).text.toString()}
            assertEquals(listOf("État","Non testé","Exécution vérifiée","Non testé","Délégation partielle","Délégation inconnue"),texts)
            assertNotNull(a.ui.findViewWithTag<View>("accel-depth"))
            render(a,"lab-accel-depth")
            val scroll=generateSequence(state.parent) {it.parent}.filterIsInstance<android.widget.ScrollView>().first()
            scroll.scrollTo(0,10000);idle(200)
            render(a,"lab-accel-depth-pictures")
        }
    }

    @Test fun theChoiceIsKeptOutsideNovaSettings() = lab {a->
        val choice=AccelChoice(a)
        assertEquals(Workload.NETWORK,choice.workload);assertEquals(64,choice.size);assertEquals(Precision.FP32,choice.precision)
        choice.size=256;choice.precision=Precision.INT8;choice.backend=BackendId.NNAPI_MDLA
        assertEquals(256,AccelChoice(a).size);assertEquals(Precision.INT8,AccelChoice(a).precision);assertEquals(BackendId.NNAPI_MDLA,AccelChoice(a).backend)
        assertFalse(a.prefs.all.keys.any {it in listOf("size","precision","backend","workload","threads")})
    }

    @Test fun leavingNovaFromHomeGivesTheMovingWallBack() = lab {a->
        a.go("home");idle(1500)
        val root=a.window.decorView
        val bitmap=Bitmap.createBitmap(root.width,root.height,Bitmap.Config.ARGB_8888);root.draw(Canvas(bitmap));bitmap.recycle()
        val before=a.livingBytes
        assertTrue("the Home of this build moves its wall",before>0)
        a.onTrimMemory(ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW)
        assertEquals("nothing is taken from the screen NOVA is showing",before,a.livingBytes)
        a.onLowMemory()
        assertEquals(before,a.livingBytes)
        NovaMemory.hidden(a,ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN)
        assertEquals(0L,a.livingBytes)
        assertTrue(NovaMemory.held(a).all {it.bytes>=0})
    }
}
