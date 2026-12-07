package dev.plume.accel

import android.app.ActivityManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Debug
import android.os.PowerManager
import android.os.Process
import android.os.SystemClock
import java.io.File

/** One fact of the television. [source] says who told it. */
internal class Fact(val group:String,val name:String,val value:String,val source:String)

/** What can be read without starting anything: no library, no context, no driver. */
internal fun hardwareFacts(context:Context):List<Fact> {
    val out=mutableListOf<Fact>()
    val group=say("Matériel","Hardware")
    val android=say("API Android","Android API")
    fun add(name:String,source:String=android,value:()->String?) {
        out+=Fact(group,name,runCatching(value).getOrNull()?.takeIf {it.isNotBlank()} ?: say("indisponible","unavailable"),source)
    }
    val cpu=runCatching {File("/proc/cpuinfo").readText()}.getOrDefault("")
    fun cpuField(name:String)=cpu.lineSequence().filter {it.startsWith(name)}.map {it.substringAfter(':').trim()}.distinct().joinToString(", ")
    add(say("Processeur","Processor"),"/proc/cpuinfo") {
        listOf(Build.HARDWARE,cpuField("CPU part").takeIf {it.isNotEmpty()}?.let {part->part+if(part.contains("0xd09")) " (Cortex-A73)" else ""},
            cpuField("CPU architecture").takeIf {it.isNotEmpty()}?.let {"ARMv$it"}).filterNotNull().joinToString(" · ")
    }
    add(say("Cœurs disponibles","Available cores")) {Runtime.getRuntime().availableProcessors().toString()}
    add(say("Extensions d’instructions","Instruction extensions"),"/proc/cpuinfo") {cpuField("Features")}
    add(say("Architecture applicative","Application architecture")) {
        (if(Process.is64Bit()) "64 bits" else "32 bits")+" · "+Build.SUPPORTED_ABIS.joinToString(", ")
    }
    add(say("ABI 64 bits","64-bit ABIs")) {Build.SUPPORTED_64_BIT_ABIS.joinToString(", ").ifEmpty {say("aucune","none")}}
    add(say("Version Android","Android version")) {"${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"}
    val manager=context.getSystemService(ActivityManager::class.java)
    add(say("Mémoire disponible / totale","Memory available / total")) {
        val info=ActivityManager.MemoryInfo().also(manager::getMemoryInfo)
        "${info.availMem shr 20} / ${info.totalMem shr 20} MiB"+if(info.lowMemory) say(" · pression signalée"," · pressure reported") else ""
    }
    add(say("Classe mémoire / grand tas","Memory class / large heap")) {"${manager.memoryClass} / ${manager.largeMemoryClass} MiB"}
    add("OpenGL ES") {manager.deviceConfigurationInfo.glEsVersion}
    add("Vulkan") {
        val features=context.packageManager.systemAvailableFeatures
        val level=features.firstOrNull {it.name==PackageManager.FEATURE_VULKAN_HARDWARE_LEVEL}
        val version=features.firstOrNull {it.name==PackageManager.FEATURE_VULKAN_HARDWARE_VERSION}?.version
        if(version==null) say("non annoncé","not reported")
        else "${version shr 22}.${(version shr 12) and 0x3ff}.${version and 0xfff}"+(level?.let {say(" · niveau "," · level ")+it.version} ?: "")+
            say(" (non utilisé par le banc)"," (unused by the bench)")
    }
    return out
}

/** What needs the runtime: the renderer, the NNAPI drivers and what each says it takes. Run in the lab's process. */
internal fun runtimeFacts():List<Fact> {
    val out=mutableListOf<Fact>()
    var group="GPU"
    fun add(name:String,value:String,source:String) {out+=Fact(group,name,value,source)}
    try {
        GlContext().use {gl->
            add(say("Moteur de rendu","Renderer"),gl.renderer,"OpenGL ES")
            add(say("Version du pilote","Driver version"),gl.driver,"OpenGL ES")
            add(say("Nuanceurs de calcul","Compute shaders"),if(gl.version>=31) say("disponibles","available") else say("absents","absent"),"OpenGL ES")
            add(say("Texture maximale","Maximum texture"),"${gl.maxTexture} px","OpenGL ES")
            add("Extensions (${gl.extensions.size})",gl.extensions.joinToString(" "),"OpenGL ES")
        }
    } catch(e:RuntimeException) {add(say("Contexte OpenGL ES","OpenGL ES context"),say("refusé : ","refused: ")+e.message,"OpenGL ES")}
    group="NNAPI"
    NovaNative.failure?.let {add("NNAPI",it,"NOVA");return out}
    val found=try {queryNnapi()} catch(e:IllegalStateException) {add("NNAPI",e.message.orEmpty(),"NNAPI");return out}
    add(say("Niveau de fonctionnalités du runtime","Runtime feature level"),found.runtimeFeatureLevel.toString(),"NNAPI")
    add(say("Appareils exposés à NOVA","Devices exposed to NOVA"),found.devices.size.toString(),"NNAPI")
    val graph=SyntheticModels.network(SyntheticModels.sizes.first())
    val input=SyntheticModels.input(graph.input)
    val quantization=Reference.quantization(graph,input)
    for(device in found.devices) {
        add(device.name,"${device.typeName} · "+say("version ","version ")+device.version+say(" · niveau "," · level ")+device.featureLevel,"NNAPI")
        val taken=Precision.entries.joinToString(" · ") {precision->
            val p=GraphPack(graph,precision,quantization)
            precision.name+" "+try {
                val supported=NovaNative.nnapiSupported(device.name,p.shapes,p.ops,p.weights,p.bias,precision.ordinal,p.scales,p.zeros,p.weightScales,p.qweights,p.qbias)
                val refused=graph.ops.indices.filter {!supported[it]}.map {graph.ops[it].kind.name}.distinct()
                "${supported.count {it}}/${supported.size}"+(if(refused.isEmpty()) "" else say(" (refuse "," (refuses ")+refused.joinToString(", ")+")")
            } catch(e:IllegalStateException) {e.message.orEmpty()}
        }
        add(device.name+say(" · opérations prises"," · operations taken"),taken,"NNAPI")
    }
    return out
}

internal fun thermalName(context:Context):String? {
    if(Build.VERSION.SDK_INT<29) return null
    val power=context.getSystemService(PowerManager::class.java) ?: return null
    val status=runCatching {power.currentThermalStatus}.getOrNull() ?: return null
    val name=listOf("NONE","LIGHT","MODERATE","SEVERE","CRITICAL","EMERGENCY","SHUTDOWN").getOrNull(status) ?: status.toString()
    val headroom=if(Build.VERSION.SDK_INT>=30) runCatching {power.getThermalHeadroom(0)}.getOrNull()?.takeIf {it.isFinite()} else null
    return name+(headroom?.let {String.format(java.util.Locale.ROOT," · headroom %.2f",it)} ?: "")
}

/** Readings of the process that runs the benchmark. */
internal class ProcessMeter(private val context:Context):Meter {
    override fun memory():MemoryReading {
        val info=Debug.MemoryInfo().also {Debug.getMemoryInfo(it)}
        return MemoryReading(info.totalPss.takeIf {it>0},info.getMemoryStat("summary.graphics")?.toIntOrNull(),info.getMemoryStat("summary.native-heap")?.toIntOrNull())
    }
    private var reset=false
    /** Asks the kernel to restart the peak of this process. When it refuses, the peak is not reported at all. */
    override fun resetPeak() {reset=runCatching {File("/proc/self/clear_refs").writeText("5")}.isSuccess}
    override fun peakRssKb():Int? = if(!reset) null else runCatching {
        File("/proc/self/status").readLines().first {it.startsWith("VmHWM:")}.filter {it.isDigit()}.toInt()
    }.getOrNull()
    override fun cpuMs()=Process.getElapsedCpuTime()
    override fun nanos()=SystemClock.elapsedRealtimeNanos()
    override fun thermal()=thermalName(context)
}

/** Refuses a run, or its continuation, when the television is short of memory or says so. */
internal class SystemMemoryGuard(private val context:Context,private val pressed:()->Boolean,private val floorMb:Int=MEMORY_FLOOR_MB):MemoryGuard {
    override fun refusal():String? {
        if(pressed()) return say("Android a signalé une pression sur la mémoire.","Android reported memory pressure.")
        val info=ActivityManager.MemoryInfo().also {context.getSystemService(ActivityManager::class.java).getMemoryInfo(it)}
        return memoryRefusal(info.availMem shr 20,info.lowMemory,floorMb)
    }
}

internal fun memoryRefusal(availableMb:Long,low:Boolean,floorMb:Int):String? = when {
    low->say("Android signale peu de mémoire.","Android reports low memory.")
    availableMb<floorMb->say("$availableMb MiB disponibles, sous le seuil de $floorMb MiB.","$availableMb MiB available, under the floor of $floorMb MiB.")
    else->null
}

internal fun systemLoad():String? = runCatching {File("/proc/loadavg").readText().split(' ').take(3).joinToString(" ")}.getOrNull()?.takeIf {it.isNotBlank()}
