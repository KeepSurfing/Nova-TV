package dev.plume

import android.content.Context
import android.graphics.BitmapFactory
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import dev.plume.accel.AccelJob
import dev.plume.accel.AccelRecord
import dev.plume.accel.BackendId
import dev.plume.accel.DepthModel
import dev.plume.accel.Fact
import dev.plume.accel.Precision
import dev.plume.accel.Status
import dev.plume.accel.SyntheticModels
import dev.plume.accel.Workload
import dev.plume.accel.accelFrench
import dev.plume.accel.comparisonJobs
import dev.plume.accel.depthRuntime
import dev.plume.accel.hardwareFacts
import dev.plume.accel.speedup
import java.util.Locale

/** What the lab was last asked for. Its own file: not part of NOVA's settings, of a backup or of the settings transfer. */
internal class AccelChoice(context:Context) {
    private val prefs=context.getSharedPreferences("nova.accel",Context.MODE_PRIVATE)
    var workload:Workload
        get()=(Workload.entries.firstOrNull {it.key==prefs.getString("workload",null)} ?: Workload.NETWORK)
            .takeIf {it!=Workload.DEPTH || depthOffered} ?: Workload.NETWORK
        set(v) {prefs.edit().putString("workload",v.key).apply()}
    var size:Int
        get()=prefs.getInt("size",SyntheticModels.sizes.first()).takeIf {it in SyntheticModels.sizes} ?: SyntheticModels.sizes.first()
        set(v) {prefs.edit().putInt("size",v).apply()}
    var precision:Precision
        get()=Precision.entries.firstOrNull {it.name==prefs.getString("precision",null)} ?: Precision.FP32
        set(v) {prefs.edit().putString("precision",v.name).apply()}
    var backend:BackendId
        get()=BackendId.entries.firstOrNull {it.name==prefs.getString("backend",null)} ?: BackendId.CPU_OPTIMIZED_ARM32
        set(v) {prefs.edit().putString("backend",v.name).apply()}
    var threads:Int
        get()=prefs.getInt("threads",1).takeIf {it in listOf(1,2,4)} ?: 1
        set(v) {prefs.edit().putInt("threads",v).apply()}
}

/** True in the lab build, which carries a model runtime. The tests set it to see the screen of that build. */
internal var depthOffered=depthRuntime()!=null

internal fun statusLabel(status:Status,french:Boolean):String {
    val pair=when(status) {
        Status.NOT_TESTED->"Non testé" to "Not tested"
        Status.UNAVAILABLE->"Indisponible" to "Unavailable"
        Status.UNSUPPORTED->"Non pris en charge" to "Unsupported"
        Status.COMPILATION_FAILED->"Échec de compilation" to "Compilation failed"
        Status.EXECUTION_FAILED->"Échec d’exécution" to "Execution failed"
        Status.INVALID_OUTPUT->"Résultat faux" to "Wrong output"
        Status.PARTIAL_DELEGATION->"Délégation partielle" to "Partial delegation"
        Status.EXECUTION_VERIFIED->"Exécution vérifiée" to "Execution verified"
        Status.ABORTED_MEMORY_PRESSURE->"Arrêté : mémoire" to "Stopped: memory"
        Status.CANCELLED->"Annulé" to "Cancelled"
        Status.DELEGATION_UNKNOWN->"Délégation inconnue" to "Delegation unknown"
    }
    return if(french) pair.first else pair.second
}

internal fun workloadLabel(workload:Workload,french:Boolean)=when(workload) {
    Workload.OPERATORS->if(french) "Opérations prises" else "Operations taken"
    Workload.CONVOLUTION->"Convolution"
    Workload.NETWORK->if(french) "Réseau synthétique" else "Synthetic network"
    Workload.DEPTH->if(french) "Profondeur (MiDaS)" else "Depth (MiDaS)"
}

internal fun millis(v:Float?):String=when {
    v==null->"—"
    v<10f->String.format(Locale.ROOT,"%.2f ms",v)
    v<100f->String.format(Locale.ROOT,"%.1f ms",v)
    else->String.format(Locale.ROOT,"%.0f ms",v)
}
private fun mib(kb:Int?)=kb?.let {String.format(Locale.ROOT,"%.1f MiB",it/1024f)} ?: "—"

/** The line of one engine: the optimized CPU shows its fastest verified thread count, the others their last run. */
internal fun shownRecord(records:List<AccelRecord>,backend:BackendId):AccelRecord? {
    val mine=records.filter {it.backend==backend}
    return mine.filter {it.status==Status.EXECUTION_VERIFIED && it.medianMs!=null}.minByOrNull {it.medianMs!!} ?: mine.maxByOrNull {it.at}
}

/**
 * Réglages, Système, NOVA Quality Lab, Accélération. Nothing runs by opening it: the television is only asked for its
 * public facts. A benchmark starts on a button, in its own process, and ends with the screen.
 */
internal class NovaAccelPage(private val a:NovaHomeActivity) {
    private val u=a.ui
    private val french=a.words("fr","en")=="fr"
    private fun t(f:String,e:String)=if(french) f else e
    private val choice=AccelChoice(a)
    private val accel=a.accel
    /** The depth model has one input size and one precision, whatever the synthetic tests were set to. */
    private val depth=choice.workload==Workload.DEPTH
    private val size=if(depth) DepthModel.SIZE else choice.size
    private val precision=if(depth) Precision.INT8 else choice.precision

    private fun backendName(id:BackendId)=if(french) id.fr else id.en

    private fun <T> pick(title:String,values:List<T>,name:(T)->String,set:(T)->Unit) {
        a.menu(title,"",values.map {v->name(v) to {set(v);a.draw()}})
    }

    private fun displayLine():String {
        @Suppress("DEPRECATION") val mode=a.windowManager.defaultDisplay.mode
        return "${mode.physicalWidth}x${mode.physicalHeight}@"+String.format(Locale.ROOT,"%.0f",mode.refreshRate)+
            " · window ${a.window.decorView.width}x${a.window.decorView.height}"
    }

    private fun start(jobs:List<AccelJob>) {
        accel.run(jobs,french,displayLine(),t("labo au premier plan, écran fixe","lab in the foreground, still screen"))
    }

    fun show(tabs:List<View>,rows:MutableList<List<View>>) {
        accelFrench=french
        val selectors=mutableListOf(
            t("Test : ","Test: ")+workloadLabel(choice.workload,french) to {
                pick(t("Test","Test"),listOfNotNull(Workload.NETWORK,Workload.CONVOLUTION,Workload.DEPTH.takeIf {depthOffered}),{workloadLabel(it,french)}) {choice.workload=it}
            },
            t("Entrée : ","Input: ")+"$size × $size" to {
                if(!depth) pick(t("Taille d’entrée","Input size"),SyntheticModels.sizes,{"$it × $it"}) {choice.size=it}
            },
            t("Précision : ","Precision: ")+precision.name to {
                if(!depth) pick(t("Précision","Precision"),Precision.entries.toList(),{it.name}) {choice.precision=it}
            },
            t("Moteur : ","Engine: ")+backendName(choice.backend) to {
                pick(t("Moteur du test seul","Engine of the single test"),BackendId.entries.toList(),::backendName) {choice.backend=it}
            },
            t("Fils CPU : ","CPU threads: ")+choice.threads to {
                pick(t("Fils du CPU optimisé","Threads of the optimized CPU"),listOf(1,2,4),{it.toString()}) {choice.threads=it}
            },
        )
        rows+=selectors.mapIndexed {i,(label,fn)->u.button(label,"accel-pick:$i",lift=false,click=fn).also {u.place(u,it,76+i*354,366,342,56)}}
        val actions=listOf<Triple<String,Boolean,()->Unit>>(
            Triple(t("Découvrir","Discover"),!accel.running) {accel.discover(french)},
            Triple(t("Lancer le test","Run the test"),!accel.running) {
                start(listOf(AccelJob(choice.backend,choice.workload,size,precision,
                    if(choice.backend==BackendId.CPU_OPTIMIZED_ARM32) choice.threads else 1)))
            },
            Triple(t("Comparer les moteurs","Compare the engines"),!accel.running) {
                start(comparisonJobs(choice.workload,size,precision,Runtime.getRuntime().availableProcessors()))
            },
            Triple(t("Annuler","Cancel"),accel.running) {accel.cancel()},
            Triple(t("Libérer","Release"),accel.loaded) {accel.release()},
            Triple(t("Exporter","Export"),true) {export()},
        )
        rows+=actions.mapIndexed {i,(label,usable,fn)->u.button(label,"accel-act:$i",lift=false) {if(usable) fn()}.also {
            it.alpha=if(usable) 1f else .45f
            u.place(u,it,76+i*295,430,283,56)
        }}
        u.place(u,u.label(statusLine(),23,NovaDesign.muted,lines=2),77,492,1750,44)

        val panel=LinearLayout(a).apply {orientation=LinearLayout.VERTICAL}
        // NOVA's root lets focus effects spill over, so it clips none of its children: the scrolled rows would cover the buttons.
        val scroll=ScrollView(a).apply {isFocusable=false;addView(panel)}
        u.place(u,FrameLayout(a).apply {addView(scroll)},76,542,1768,488)
        table(panel,rows)
        facts(panel,rows,t("Matériel","Hardware"),hardwareFacts(a))
        val found=accel.store.discovered()
        facts(panel,rows,t("Accélérateurs","Accelerators"),found.ifEmpty {listOf(Fact("",t("GPU et NNAPI","GPU and NNAPI"),
            statusLabel(Status.NOT_TESTED,french)+t(" : « Découvrir » interroge les pilotes dans un processus à part."," : \"Discover\" asks the drivers from a separate process."),"NOVA"))})
        facts(panel,rows,t("Modèles réels","Real models"),listOf(
            Fact("",t("Profondeur","Depth"),depthLine(),"NOVA"),
            Fact("",t("Segmentation","Segmentation"),statusLabel(Status.NOT_TESTED,french)+t(" : aucun modèle n’est inclus dans NOVA."," : NOVA includes no model."),"NOVA"),
        ))
        if(depthOffered) pictures(panel,rows)
        u.linkRows(rows)
        u.focus(a.focusKey,tabs[LabSection.entries.indexOf(LabSection.ACCEL)])
    }

    private fun depthFolder()=DepthModel.folder(a.getExternalFilesDir(null))

    private fun depthLine():String {
        if(!depthOffered) return statusLabel(Status.NOT_TESTED,french)+t(" : aucun modèle ni moteur n’est inclus dans NOVA."," : NOVA includes no model and no runtime.")
        // Made by NOVA, so that a copy by ADB lands in a folder the application can read.
        val folder=depthFolder()?.apply {mkdirs()} ?: return statusLabel(Status.UNAVAILABLE,french)
        val model=if(folder.resolve(DepthModel.FILE).length()==DepthModel.BYTES) t("modèle présent","model present")
            else t("modèle absent (${DepthModel.FILE})","model absent (${DepthModel.FILE})")
        val photo=if(DepthModel.photo(folder)!=null) t("photo présente","photo present") else t("sans photo : mire de synthèse","no photo: synthetic pattern")
        return "$model · $photo · "+t("dossier ","folder ")+DepthModel.FOLDER
    }

    /** The owner's photo beside the depth map of the last accepted run. Both were written small by the test process. */
    private fun pictures(panel:LinearLayout,rows:MutableList<List<View>>) {
        val folder=depthFolder() ?: return
        val found=listOf(DepthModel.INPUT_PICTURE,DepthModel.DEPTH_PICTURE).map {folder.resolve(it)}
        if(found.any {!it.isFile}) return
        val bitmaps=found.map {BitmapFactory.decodeFile(it.path) ?: return}
        val box=u.frame().apply {background=u.shape(NovaDesign.slate,9)}
        u.interactive(box,"accel-depth",9,lift=false) {}
        bitmaps.forEachIndexed {i,bitmap->
            u.place(box,ImageView(a).apply {setImageBitmap(bitmap);scaleType=ImageView.ScaleType.FIT_CENTER},18+i*870,12,854,420)
        }
        panel.addView(box,LinearLayout.LayoutParams(-1,u.px(444)).apply {topMargin=u.px(4)})
        rows+=listOf(box)
    }

    private fun statusLine():String {
        val job=accel.job
        return when {
            job!=null->t("En cours ","Running ")+(accel.done+1)+" / "+accel.total+" : "+backendName(job.backend)+" · "+
                workloadLabel(job.workload,french)+" ${job.size} · ${job.precision.name}"+(if(job.threads>1) " · ${job.threads} "+t("fils","threads") else "")
            accel.running->t("Démarrage du processus d’essai…","Starting the test process…")
            accel.note.isNotEmpty()->accel.note
            else->t("Rien n’est lancé. Un essai occupe le processeur quelques secondes à quelques minutes : ne le lancez pas pendant une vidéo.",
                "Nothing runs. A test keeps the processor busy from seconds to minutes: do not start one during a video.")
        }
    }

    /** One column per engine for the workload, size and precision chosen above. A figure not measured stays a dash. */
    private fun table(panel:LinearLayout,rows:MutableList<List<View>>) {
        val all=accel.store.all()
        val same=all.filter {it.workload==choice.workload && it.size==size && it.precision==precision}
        val shown=BackendId.entries.map {shownRecord(same,it)}
        val lines=mutableListOf<Pair<String,(AccelRecord)->String>>(
            t("État","Status") to {r->statusLabel(r.status,french)},
            t("Appareil / fils","Device / threads") to {r->
                if(r.backend==BackendId.CPU_REFERENCE || r.backend==BackendId.CPU_OPTIMIZED_ARM32) "${r.threads} "+t(if(r.threads>1) "fils" else "fil",if(r.threads>1) "threads" else "thread")
                else r.accelerator ?: "—"
            },
            t("Initialisation","Initialization") to {r->millis(r.initMs)},
            t("Compilation","Compilation") to {r->millis(r.compileMs)},
            t("Premier passage","Cold run") to {r->millis(r.coldMs)},
            t("Médiane","Median") to {r->millis(r.medianMs)},
            "P95" to {r->millis(r.p95Ms)},
            t("Maximum","Maximum") to {r->millis(r.maxMs)},
            t("Calcul seul (médiane)","Compute alone (median)") to {r->millis(r.computeMs)},
            t("Mémoire crête du processus","Process peak memory") to {r->mib(r.peakRssKb)},
            t("PSS ajoutée","PSS added") to {r->if(r.pssAfterKb!=null && r.pssBeforeKb!=null) mib(r.pssAfterKb-r.pssBeforeKb) else "—"},
            t("Cœurs occupés","Busy cores") to {r->r.cpuCores?.let {String.format(Locale.ROOT,"%.1f",it)} ?: "—"},
            t("Écart max à la référence","Max gap to reference") to {r->r.errorMax?.let {String.format(Locale.ROOT,"%.2g",it)} ?: "—"},
            t("Gain sur le CPU optimisé","Speed-up over optimized CPU") to {r->speedup(r,all)?.let {String.format(Locale.ROOT,"× %.2f",it)} ?: "—"},
            t("Temps matériel annoncé","Hardware time claimed") to {r->millis(r.driverHardwareMs)},
            t("Images lentes de NOVA","NOVA slow frames") to {r->if(r.uiSlow!=null) "${r.uiSlow} / ${r.uiFrames}" else "—"},
        )
        // The synthetic graphs are only run whole; a model runtime may share one between a driver and its CPU.
        if(depth) lines.add(2,t("Délégation","Delegation") to {r->r.delegation.ifEmpty {"—"}})
        val head=u.frame()
        u.place(head,u.label(t("Entrée ","Input ")+"$size · ${precision.name}",22,NovaDesign.muted),18,0,290,52)
        BackendId.entries.forEachIndexed {c,id->u.place(head,u.label(backendName(id),23,NovaDesign.pearl,"sans-serif-medium",2),322+c*289,0,281,52)}
        panel.addView(head,LinearLayout.LayoutParams(-1,u.px(52)))
        for((i,line) in lines.withIndex()) {
            val (name,value)=line
            val cells=shown.map {record->record?.let(value) ?: if(i==0) statusLabel(Status.NOT_TESTED,french) else "—"}
            val detail=BackendId.entries.indices.joinToString("\n") {c->
                backendName(BackendId.entries[c])+" : "+cells[c]+(if(i==0) shown[c]?.detail?.takeIf {it.isNotBlank()}?.let {" · $it"}.orEmpty() else "")
            }+if(i==0) shown.mapNotNull {it?.limits?.takeIf(String::isNotBlank)}.distinct().joinToString("") {"\n$it"} else ""
            val box=box(panel,rows,name,detail)
            u.place(box,u.label(name,21,NovaDesign.muted,lines=2),18,0,300,58)
            cells.forEachIndexed {c,cell->u.place(box,u.label(cell,22,NovaDesign.pearl,lines=2),322+c*289,0,281,58)}
        }
        val threads=same.filter {it.backend==BackendId.CPU_OPTIMIZED_ARM32}.sortedBy {it.threads}
        if(threads.size>1) {
            val text=threads.joinToString("   ·   ") {"${it.threads} : "+(it.medianMs?.let(::millis) ?: statusLabel(it.status,french))}
            val name=t("CPU optimisé par fils","Optimized CPU by threads")
            val box=box(panel,rows,name,text)
            u.place(box,u.label(name,21,NovaDesign.muted,lines=2),18,0,300,58)
            u.place(box,u.label(text,22,NovaDesign.pearl,lines=2),322,0,1420,58)
        }
    }

    private fun facts(panel:LinearLayout,rows:MutableList<List<View>>,title:String,list:List<Fact>) {
        panel.addView(u.label(title,28,NovaDesign.pearl,"sans-serif-medium"),LinearLayout.LayoutParams(-1,u.px(52)).apply {topMargin=u.px(14)})
        for(fact in list) {
            val box=box(panel,rows,fact.name,fact.value+"   ["+fact.source+"]")
            u.place(box,u.label(fact.name,22,NovaDesign.muted,lines=2),18,0,500,58)
            u.place(box,u.label(fact.value+"   ["+fact.source+"]",22,NovaDesign.pearl,lines=2),522,0,1226,58)
        }
    }

    private var line=0
    private fun box(panel:LinearLayout,rows:MutableList<List<View>>,title:String,detail:String):FrameLayout {
        val i=line++
        val box=u.frame().apply {background=u.shape(if(i%2==0) NovaDesign.slate else 0xff18212c.toInt(),9)}
        u.interactive(box,"diag-line:$i",9,lift=false) {a.menu(title,detail,listOf(a.getString(R.string.n_close) to {}),bodyLines=14)}
        panel.addView(box,LinearLayout.LayoutParams(-1,u.px(58)).apply {bottomMargin=u.px(4)})
        rows+=listOf(box)
        return box
    }

    private fun export() {
        val files=accel.export(a.getExternalFilesDir(null))
        a.menu(t("Résultats de l’accélération","Acceleration results"),
            if(files==null) t("Rien n’a été écrit.","Nothing was written.")
            else t("JSON et CSV écrits dans les fichiers de NOVA :\n","JSON and CSV written in NOVA's files:\n")+files.first.absolutePath+"\n"+files.second.name+
                t("\nIls portent l’empreinte du micrologiciel, aucun titre, adresse, numéro de série ni identifiant.",
                    "\nThey carry the firmware fingerprint, no title, address, serial number or identifier."),
            listOf(a.getString(R.string.n_close) to {}),bodyLines=10)
    }
}
