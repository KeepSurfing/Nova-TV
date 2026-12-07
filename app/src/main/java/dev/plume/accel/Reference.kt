package dev.plume.accel

import kotlin.math.abs

/**
 * The CPU reference: plain loops on one thread, written to be read and checked, not to be fast. It answers in FP32 and
 * in signed 8 bits.
 *
 * Quantization of the INT8 path, the same for every backend that takes it:
 * - activations: signed, one scale and zero point per tensor, from the minimum and maximum the FP32 reference gave;
 * - weights: signed, symmetric (zero point 0), one scale per operation, largest magnitude = 127;
 * - bias: 32 bits, scale = input scale × weight scale, zero point 0;
 * - requantization: in 32-bit floats, rounded half away from zero, then clamped to [-128, 127] (from the zero point
 *   upward when a ReLU is fused).
 */

internal class Quantization(
    val scales:FloatArray,
    val zeros:IntArray,
    /** Per operation, empty for those without weights. */
    val weightScales:FloatArray,
    val weights:List<ByteArray>,
    val bias:List<IntArray>,
)

internal fun roundAway(value:Float):Int=if(value>=0f) (value+.5f).toInt() else (value-.5f).toInt()

internal fun quantize(value:Float,scale:Float,zero:Int):Byte=(roundAway(value/scale)+zero).coerceIn(-128,127).toByte()

internal object Reference {
    /** Every tensor of a run in FP32. */
    fun tensors(graph:Graph,input:FloatArray):List<FloatArray> {
        require(input.size==graph.input.size)
        val values=graph.tensors.map {FloatArray(it.size)}
        input.copyInto(values[0])
        for(op in graph.ops) apply(graph,op,values)
        return values
    }

    fun run(graph:Graph,input:FloatArray):FloatArray=tensors(graph,input)[graph.ops.last().output]

    private fun apply(graph:Graph,op:Op,values:List<FloatArray>) {
        val s=graph.tensors[op.input];val d=graph.tensors[op.output]
        val src=values[op.input];val dst=values[op.output]
        when(op.kind) {
            OpKind.CONV,OpKind.DEPTHWISE->{
                val depthwise=op.kind==OpKind.DEPTHWISE
                val padY=samePadding(s.h,op.kernel,op.stride);val padX=samePadding(s.w,op.kernel,op.stride)
                for(y in 0 until d.h) for(x in 0 until d.w) for(o in 0 until d.c) {
                    var sum=op.bias[o]
                    for(ky in 0 until op.kernel) {
                        val iy=y*op.stride-padY+ky
                        if(iy<0 || iy>=s.h) continue
                        for(kx in 0 until op.kernel) {
                            val ix=x*op.stride-padX+kx
                            if(ix<0 || ix>=s.w) continue
                            val base=(iy*s.w+ix)*s.c
                            if(depthwise) sum+=src[base+o]*op.weights[(ky*op.kernel+kx)*d.c+o]
                            else for(c in 0 until s.c) sum+=src[base+c]*op.weights[((o*op.kernel+ky)*op.kernel+kx)*s.c+c]
                        }
                    }
                    dst[(y*d.w+x)*d.c+o]=if(op.relu) maxOf(sum,0f) else sum
                }
            }
            OpKind.AVG_POOL->for(y in 0 until d.h) for(x in 0 until d.w) for(c in 0 until d.c) {
                val a=((y*2)*s.w+x*2)*s.c+c;val b=a+s.w*s.c
                dst[(y*d.w+x)*d.c+c]=(src[a]+src[a+s.c]+src[b]+src[b+s.c])*.25f
            }
            OpKind.ADD->{
                val other=values[op.other]
                for(i in dst.indices) {val v=src[i]+other[i];dst[i]=if(op.relu) maxOf(v,0f) else v}
            }
            OpKind.RELU->for(i in dst.indices) dst[i]=maxOf(src[i],0f)
            OpKind.RESIZE->for(y in 0 until d.h) for(x in 0 until d.w) for(c in 0 until d.c)
                dst[(y*d.w+x)*d.c+c]=src[((y/2)*s.w+x/2)*s.c+c]
        }
    }

    /** Calibrates the INT8 path on the FP32 run of [input]. */
    fun quantization(graph:Graph,input:FloatArray):Quantization {
        val values=tensors(graph,input)
        val scales=FloatArray(values.size);val zeros=IntArray(values.size)
        for((i,tensor) in values.withIndex()) {
            var low=0f;var high=0f
            for(v in tensor) {if(v<low) low=v;if(v>high) high=v}
            val scale=if(high>low) (high-low)/255f else 1f
            scales[i]=scale
            zeros[i]=(-128-roundAway(low/scale)).coerceIn(-128,127)
        }
        // Pooling and resizing move values without changing them: NNAPI asks for the same scale on both sides.
        for(op in graph.ops) if(op.kind==OpKind.AVG_POOL || op.kind==OpKind.RESIZE) {
            scales[op.output]=scales[op.input];zeros[op.output]=zeros[op.input]
        }
        val weightScales=FloatArray(graph.ops.size)
        val weights=mutableListOf<ByteArray>();val bias=mutableListOf<IntArray>()
        for((i,op) in graph.ops.withIndex()) {
            var top=0f
            for(v in op.weights) top=maxOf(top,abs(v))
            val scale=if(top>0f) top/127f else 1f
            weightScales[i]=if(op.weights.isEmpty()) 0f else scale
            weights+=ByteArray(op.weights.size) {roundAway(op.weights[it]/scale).coerceIn(-127,127).toByte()}
            val biasScale=scales[op.input]*scale
            bias+=IntArray(op.bias.size) {roundAway(op.bias[it]/biasScale)}
        }
        return Quantization(scales,zeros,weightScales,weights,bias)
    }

    /** The INT8 path. [input] and the answer are real values: quantization is part of the run. */
    fun runInt8(graph:Graph,q:Quantization,input:FloatArray):FloatArray {
        require(input.size==graph.input.size)
        val values=graph.tensors.map {ByteArray(it.size)}
        for(i in input.indices) values[0][i]=quantize(input[i],q.scales[0],q.zeros[0])
        for((index,op) in graph.ops.withIndex()) applyInt8(graph,op,index,q,values)
        val out=graph.ops.last().output
        return FloatArray(values[out].size) {(values[out][it]-q.zeros[out])*q.scales[out]}
    }

    private fun applyInt8(graph:Graph,op:Op,index:Int,q:Quantization,values:List<ByteArray>) {
        val s=graph.tensors[op.input];val d=graph.tensors[op.output]
        val src=values[op.input];val dst=values[op.output]
        val inZero=q.zeros[op.input];val outZero=q.zeros[op.output]
        val floor=if(op.relu) maxOf(-128,outZero) else -128
        fun store(i:Int,value:Float) {dst[i]=(roundAway(value)+outZero).coerceIn(floor,127).toByte()}
        when(op.kind) {
            OpKind.CONV,OpKind.DEPTHWISE->{
                val depthwise=op.kind==OpKind.DEPTHWISE
                val w=q.weights[index];val bias=q.bias[index]
                val multiplier=q.scales[op.input]*q.weightScales[index]/q.scales[op.output]
                val padY=samePadding(s.h,op.kernel,op.stride);val padX=samePadding(s.w,op.kernel,op.stride)
                for(y in 0 until d.h) for(x in 0 until d.w) for(o in 0 until d.c) {
                    var sum=bias[o]
                    for(ky in 0 until op.kernel) {
                        val iy=y*op.stride-padY+ky
                        if(iy<0 || iy>=s.h) continue
                        for(kx in 0 until op.kernel) {
                            val ix=x*op.stride-padX+kx
                            if(ix<0 || ix>=s.w) continue
                            val base=(iy*s.w+ix)*s.c
                            if(depthwise) sum+=(src[base+o]-inZero)*w[(ky*op.kernel+kx)*d.c+o]
                            else for(c in 0 until s.c) sum+=(src[base+c]-inZero)*w[((o*op.kernel+ky)*op.kernel+kx)*s.c+c]
                        }
                    }
                    store((y*d.w+x)*d.c+o,sum*multiplier)
                }
            }
            // Same scale and zero point on both sides: the mean of the four signed values, rounded half away from zero.
            OpKind.AVG_POOL->for(y in 0 until d.h) for(x in 0 until d.w) for(c in 0 until d.c) {
                val a=((y*2)*s.w+x*2)*s.c+c;val b=a+s.w*s.c
                val sum=src[a]+src[a+s.c]+src[b]+src[b+s.c]
                dst[(y*d.w+x)*d.c+c]=(if(sum>=0) (sum+2)/4 else (sum-2)/4).toByte()
            }
            OpKind.ADD->{
                val other=values[op.other]
                val left=q.scales[op.input]/q.scales[op.output];val right=q.scales[op.other]/q.scales[op.output]
                for(i in dst.indices) store(i,(src[i]-inZero)*left+(other[i]-q.zeros[op.other])*right)
            }
            OpKind.RELU->{
                val ratio=q.scales[op.input]/q.scales[op.output]
                for(i in dst.indices) store(i,(src[i]-inZero)*ratio)
            }
            OpKind.RESIZE->for(y in 0 until d.h) for(x in 0 until d.w) for(c in 0 until d.c)
                dst[(y*d.w+x)*d.c+c]=src[((y/2)*s.w+x/2)*s.c+c]
        }
    }
}
