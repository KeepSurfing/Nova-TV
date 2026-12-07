package dev.plume.accel

/**
 * The native side of the lab. Nothing here is touched when NOVA starts: the library is loaded by the lab's own process,
 * on the first request that needs it.
 */
internal object NovaNative {
    /** Why the library could not be loaded, null once it is. */
    val failure:String? by lazy {
        try {System.loadLibrary("novalab");null}
        catch(e:UnsatisfiedLinkError) {say("bibliothèque native absente de ce build","native library missing from this build")}
        catch(e:SecurityException) {say("chargement refusé","loading refused")}
    }
    @JvmStatic external fun cpuKernels():String
    @JvmStatic external fun cpuCompile(shapes:IntArray,ops:IntArray,weights:FloatArray,bias:FloatArray,precision:Int,
        scales:FloatArray?,zeros:IntArray?,weightScales:FloatArray?,qweights:ByteArray?,qbias:IntArray?,threads:Int):Long
    @JvmStatic external fun nnapiDevices():Array<String>
    @JvmStatic external fun nnapiSupported(device:String,shapes:IntArray,ops:IntArray,weights:FloatArray,bias:FloatArray,precision:Int,
        scales:FloatArray?,zeros:IntArray?,weightScales:FloatArray?,qweights:ByteArray?,qbias:IntArray?):BooleanArray
    @JvmStatic external fun nnapiCompile(device:String,shapes:IntArray,ops:IntArray,weights:FloatArray,bias:FloatArray,precision:Int,
        scales:FloatArray?,zeros:IntArray?,weightScales:FloatArray?,qweights:ByteArray?,qbias:IntArray?):Long
    @JvmStatic external fun run(handle:Long,input:FloatArray,output:FloatArray,times:LongArray)
    @JvmStatic external fun destroy(handle:Long)
}

/** A graph flattened for the native side: weights and bias of every operation one after the other. */
internal class GraphPack(graph:Graph,val precision:Precision,quantization:Quantization?) {
    val shapes=IntArray(graph.tensors.size*3).also {out->graph.tensors.forEachIndexed {i,s->out[i*3]=s.h;out[i*3+1]=s.w;out[i*3+2]=s.c}}
    val ops=IntArray(graph.ops.size*7).also {out->graph.ops.forEachIndexed {i,op->
        val f=intArrayOf(op.kind.ordinal,op.input,op.other,op.output,op.kernel,op.stride,if(op.relu) 1 else 0)
        f.copyInto(out,i*7)
    }}
    val weights=FloatArray(graph.ops.sumOf {it.weights.size}).also {out->var at=0;for(op in graph.ops) {op.weights.copyInto(out,at);at+=op.weights.size}}
    val bias=FloatArray(graph.ops.sumOf {it.bias.size}).also {out->var at=0;for(op in graph.ops) {op.bias.copyInto(out,at);at+=op.bias.size}}
    private val q=if(precision==Precision.INT8) requireNotNull(quantization) else null
    val scales=q?.scales
    val zeros=q?.zeros
    val weightScales=q?.weightScales
    val qweights=q?.let {source->ByteArray(weights.size).also {out->var at=0;for(w in source.weights) {w.copyInto(out,at);at+=w.size}}}
    val qbias=q?.let {source->IntArray(bias.size).also {out->var at=0;for(b in source.bias) {b.copyInto(out,at);at+=b.size}}}
}

private class NativeGraph(private var handle:Long,private val separated:Boolean):CompiledGraph {
    private val times=LongArray(3)
    override fun run(input:FloatArray,output:FloatArray):Timing {
        check(handle!=0L)
        try {NovaNative.run(handle,input,output,times)}
        catch(e:IllegalStateException) {throw BackendFailure(Status.EXECUTION_FAILED,e.message.orEmpty())}
        return Timing(times[0],times[1].takeIf {separated && it>=0},times[2].takeIf {it>=0})
    }
    override fun close() {if(handle!=0L) {NovaNative.destroy(handle);handle=0}}
}

/** The native kernels of NOVA: NEON on ARM, plain C elsewhere. */
internal class CpuBackend:InferenceBackend {
    override val id=BackendId.CPU_OPTIMIZED_ARM32
    override fun probe():Capability {
        NovaNative.failure?.let {return Capability(false,reason=it)}
        val abi=if(android.os.Process.is64Bit()) android.os.Build.SUPPORTED_64_BIT_ABIS.firstOrNull() else android.os.Build.SUPPORTED_32_BIT_ABIS.firstOrNull()
        val kernels=NovaNative.cpuKernels()
        return Capability(true,runtime="NOVA C ($kernels, ${abi ?: "?"})",delegation=say("CPU explicite","Explicit CPU"),
            limits=if(kernels=="neon") say("Noyaux écrits pour ce banc, pas une bibliothèque d’inférence optimisée.","Kernels written for this bench, not an optimized inference library.")
                else say("Sans NEON sur cette architecture : noyaux scalaires.","No NEON on this architecture: scalar kernels."))
    }
    override fun compile(graph:Graph,precision:Precision,threads:Int,quantization:Quantization?):CompiledGraph {
        if(precision==Precision.FP16) throw BackendFailure(Status.UNSUPPORTED,say("Pas de calcul FP16 sur Cortex-A73 : non implémenté.","No FP16 arithmetic on Cortex-A73: not implemented."))
        val p=GraphPack(graph,precision,quantization)
        val handle=try {NovaNative.cpuCompile(p.shapes,p.ops,p.weights,p.bias,precision.ordinal,p.scales,p.zeros,p.weightScales,p.qweights,p.qbias,threads)}
            catch(e:IllegalStateException) {throw BackendFailure(Status.COMPILATION_FAILED,e.message.orEmpty())}
        return NativeGraph(handle,false)
    }
}

/** One NNAPI driver as the system names it. */
internal class NnapiDevice(val name:String,val type:Int,val version:String,val featureLevel:Long) {
    val typeName get()=when(type) {1->say("autre","other");2->"CPU";3->"GPU";4->say("accélérateur","accelerator");else->say("inconnu","unknown")}
}

internal class NnapiDevices(val runtimeFeatureLevel:Long,val devices:List<NnapiDevice>) {
    /** The driver whose public name contains [wanted]. Its name need not be the one of the registered service. */
    fun named(wanted:String)=devices.filter {it.name.contains(wanted,ignoreCase=true)}
    companion object {
        fun parse(lines:Array<String>):NnapiDevices {
            val runtime=lines.firstOrNull()?.substringAfter('\t')?.toLongOrNull() ?: -1
            return NnapiDevices(runtime,lines.drop(1).mapNotNull {line->
                val f=line.split('\t')
                if(f.size!=4) null else NnapiDevice(f[0],f[1].toIntOrNull() ?: 0,f[2],f[3].toLongOrNull() ?: -1)
            })
        }
    }
}

/** The status a native NNAPI error stands for. Its message begins with the stage that failed. */
internal fun nnapiStatus(message:String):Status=when {
    message.startsWith("execute")->Status.EXECUTION_FAILED
    message.contains("UNAVAILABLE_DEVICE")->Status.UNAVAILABLE
    else->Status.COMPILATION_FAILED
}

/** What a driver says it takes of a graph: all of it, a part, or nothing. Nothing is run on a part. */
internal fun nnapiRefusal(graph:Graph,supported:BooleanArray):BackendFailure? {
    val taken=supported.count {it}
    if(taken==graph.ops.size) return null
    val refused=graph.ops.indices.filter {!supported.getOrElse(it) {false}}.map {graph.ops[it].kind.name}.groupingBy {it}.eachCount()
        .entries.joinToString(", ") {"${it.key} ×${it.value}"}
    return BackendFailure(if(taken==0) Status.UNSUPPORTED else Status.PARTIAL_DELEGATION,
        say("Le pilote prend $taken opérations sur ${graph.ops.size} ; refusées : $refused. Rien n’est exécuté, aucun repli sur le CPU.",
            "The driver takes $taken operations of ${graph.ops.size}; refused: $refused. Nothing is run, no fallback to the CPU."))
}

/** One NNAPI driver, alone. */
internal class NnapiBackend(override val id:BackendId,private val devices:()->NnapiDevices=::queryNnapi):InferenceBackend {
    private var device:NnapiDevice?=null
    override fun probe():Capability {
        NovaNative.failure?.let {return Capability(false,reason=it)}
        val found=try {devices()} catch(e:IllegalStateException) {return Capability(false,reason=e.message.orEmpty())}
        val wanted=id.device!!
        val match=found.named(wanted).firstOrNull()
        device=match
        val runtime=say("NNAPI, niveau ","NNAPI, level ")+found.runtimeFeatureLevel
        if(match==null) return Capability(false,runtime=runtime,
            reason=say("Aucun appareil NNAPI dont le nom contient « $wanted » (exposés : ","No NNAPI device whose name contains \"$wanted\" (exposed: ")+
                found.devices.joinToString {it.name}.ifEmpty {say("aucun","none")}+").")
        val others=found.named(wanted).drop(1).joinToString {it.name}
        return Capability(true,accelerator=match.name,driver=match.version,runtime=runtime,
            delegation=say("Ce seul appareil (createForDevices), sans le CPU de référence de NNAPI","This device alone (createForDevices), without the NNAPI reference CPU")+
                (if(others.isEmpty()) "" else say(" ; aussi : ","; also: ")+others),
            limits=say("Une exécution par le pilote ne prouve pas qu’un accélérateur dédié a calculé : implémentation physique non vérifiée.",
                "A run by the driver does not prove that a dedicated accelerator computed: physical implementation unverified."))
    }
    override fun compile(graph:Graph,precision:Precision,threads:Int,quantization:Quantization?):CompiledGraph {
        val name=device?.name ?: throw BackendFailure(Status.UNAVAILABLE,say("Appareil absent.","Device absent."))
        val p=GraphPack(graph,precision,quantization)
        try {
            val supported=NovaNative.nnapiSupported(name,p.shapes,p.ops,p.weights,p.bias,precision.ordinal,p.scales,p.zeros,p.weightScales,p.qweights,p.qbias)
            nnapiRefusal(graph,supported)?.let {throw it}
            return NativeGraph(NovaNative.nnapiCompile(name,p.shapes,p.ops,p.weights,p.bias,precision.ordinal,p.scales,p.zeros,p.weightScales,p.qweights,p.qbias),true)
        } catch(e:IllegalStateException) {
            val message=e.message.orEmpty()
            throw BackendFailure(nnapiStatus(message),message)
        }
    }
}

internal fun queryNnapi():NnapiDevices=NnapiDevices.parse(NovaNative.nnapiDevices())

internal fun backendFor(id:BackendId):InferenceBackend=when(id) {
    BackendId.CPU_REFERENCE->ReferenceBackend()
    BackendId.CPU_OPTIMIZED_ARM32->CpuBackend()
    BackendId.GPU->GpuBackend()
    BackendId.NNAPI_MDLA,BackendId.NNAPI_NEURON->NnapiBackend(id)
}
