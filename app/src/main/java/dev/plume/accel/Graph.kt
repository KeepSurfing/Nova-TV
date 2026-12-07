package dev.plume.accel

/*
 * The synthetic network of the Hardware Acceleration Lab. No weight is downloaded: inputs and weights come from fixed
 * seeds, so every backend computes the same thing and the CPU reference says what it must give. It resembles the
 * operations of a small vision encoder-decoder; it estimates neither depth nor segmentation.
 *
 * Tensors are NHWC with a batch of one. Convolution filters are [out, h, w, in] and depthwise filters [1, h, w, out],
 * the layouts of NNAPI.
 */

internal enum class OpKind { CONV, DEPTHWISE, AVG_POOL, ADD, RELU, RESIZE }

internal data class Shape(val h:Int,val w:Int,val c:Int) {
    val size:Int get()=Math.multiplyExact(Math.multiplyExact(h,w),c)
}

internal class Op(
    val kind:OpKind,
    val input:Int,
    /** Second operand of an addition, -1 elsewhere. */
    val other:Int,
    val output:Int,
    val kernel:Int,
    val stride:Int,
    /** A ReLU fused with the operation. */
    val relu:Boolean,
    val weights:FloatArray,
    val bias:FloatArray,
)

internal class Graph(val id:String,val tensors:List<Shape>,val ops:List<Op>) {
    val input:Shape get()=tensors.first()
    val output:Shape get()=tensors[ops.last().output]
    /** Multiply-accumulates of the convolutions, a size of the work and nothing more. */
    val macs:Long get()=ops.sumOf {op->
        val out=tensors[op.output]
        when(op.kind) {
            OpKind.CONV->out.size.toLong()*op.kernel*op.kernel*tensors[op.input].c
            OpKind.DEPTHWISE->out.size.toLong()*op.kernel*op.kernel
            else->0L
        }
    }
}

/** Padding before, in the "same" convention of TensorFlow and NNAPI, for one axis. */
internal fun samePadding(input:Int,kernel:Int,stride:Int):Int {
    val out=(input+stride-1)/stride
    return maxOf((out-1)*stride+kernel-input,0)/2
}

private class Builder(first:Shape,seed:Long) {
    val tensors=mutableListOf(first)
    val ops=mutableListOf<Op>()
    private val random=java.util.Random(seed)
    private val none=FloatArray(0)

    private fun uniform(count:Int,reach:Float)=FloatArray(count) {(random.nextFloat()*2f-1f)*reach}
    private fun add(shape:Shape):Int {tensors+=shape;return tensors.lastIndex}

    fun conv(from:Int,out:Int,kernel:Int,stride:Int=1,relu:Boolean=true):Int {
        val s=tensors[from]
        val to=add(Shape((s.h+stride-1)/stride,(s.w+stride-1)/stride,out))
        // Weights are small enough that activations stay of the order of one through the whole network.
        val reach=(1.7/Math.sqrt((kernel*kernel*s.c).toDouble())).toFloat()
        ops+=Op(OpKind.CONV,from,-1,to,kernel,stride,relu,uniform(out*kernel*kernel*s.c,reach),uniform(out,.1f))
        return to
    }
    fun depthwise(from:Int,stride:Int=1,relu:Boolean=true):Int {
        val s=tensors[from]
        val to=add(Shape((s.h+stride-1)/stride,(s.w+stride-1)/stride,s.c))
        ops+=Op(OpKind.DEPTHWISE,from,-1,to,3,stride,relu,uniform(9*s.c,.55f),uniform(s.c,.1f))
        return to
    }
    fun pool(from:Int):Int {
        val s=tensors[from]
        val to=add(Shape(s.h/2,s.w/2,s.c))
        ops+=Op(OpKind.AVG_POOL,from,-1,to,2,2,false,none,none)
        return to
    }
    fun sum(a:Int,b:Int,relu:Boolean=false):Int {
        require(tensors[a]==tensors[b])
        val to=add(tensors[a])
        ops+=Op(OpKind.ADD,a,b,to,1,1,relu,none,none)
        return to
    }
    fun relu(from:Int):Int {
        val to=add(tensors[from])
        ops+=Op(OpKind.RELU,from,-1,to,1,1,true,none,none)
        return to
    }
    /** Nearest neighbour, twice as large. */
    fun resize(from:Int):Int {
        val s=tensors[from]
        val to=add(Shape(s.h*2,s.w*2,s.c))
        ops+=Op(OpKind.RESIZE,from,-1,to,1,1,false,none,none)
        return to
    }
}

internal object SyntheticModels {
    /** Sizes offered by the lab. Larger ones wait until memory and latency are known on the television. */
    val sizes=listOf(64,128,256)
    const val SEED=20261207L

    /** Three plain convolutions: the smallest graph a driver can be asked to take. */
    fun convolution(size:Int):Graph {
        require(size in sizes)
        val b=Builder(Shape(size,size,3),SEED)
        val a=b.conv(0,8,3)
        val c=b.conv(a,8,3)
        b.conv(c,4,1,relu=false)
        return Graph("nova-synth-conv-v1",b.tensors,b.ops)
    }

    /** A small encoder-decoder with every operation of the lab. */
    fun network(size:Int):Graph {
        require(size in sizes)
        val b=Builder(Shape(size,size,3),SEED+1)
        var x=b.conv(0,8,3,stride=2)
        x=b.depthwise(x)
        x=b.conv(x,16,1)
        x=b.depthwise(x,stride=2)
        val skip=b.relu(b.conv(x,16,1,relu=false))
        var y=b.depthwise(skip)
        y=b.conv(y,16,1,relu=false)
        val residual=b.sum(skip,y,relu=true)
        var deep=b.pool(residual)
        deep=b.conv(deep,16,1)
        var up=b.sum(b.resize(deep),residual)
        up=b.conv(up,8,3)
        up=b.resize(up)
        b.conv(up,1,3,relu=false)
        return Graph("nova-synth-net-v1",b.tensors,b.ops)
    }

    /** Gradients and a checker board in [0, 1]: the same on every run and every backend. */
    fun input(shape:Shape):FloatArray {
        val values=FloatArray(shape.size)
        var i=0
        for(y in 0 until shape.h) for(x in 0 until shape.w) for(c in 0 until shape.c) {
            val ramp=when(c) {0->x.toFloat()/(shape.w-1);1->y.toFloat()/(shape.h-1);else->(x+y).toFloat()/(shape.w+shape.h-2)}
            val checker=if(((x/8)+(y/8))%2==0) .25f else 0f
            values[i++]=(ramp*.75f+checker).coerceIn(0f,1f)
        }
        return values
    }
}
