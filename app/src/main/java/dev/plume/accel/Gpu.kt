package dev.plume.accel

import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLES20
import android.opengl.GLES30
import android.opengl.GLES31
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/** An offscreen OpenGL ES 3 context, owned by the thread that created it. */
internal class GlContext:AutoCloseable {
    private var display:EGLDisplay=EGL14.EGL_NO_DISPLAY
    private var context:EGLContext=EGL14.EGL_NO_CONTEXT
    private var surface:EGLSurface=EGL14.EGL_NO_SURFACE
    val version:Int
    val renderer:String
    val driver:String
    val extensions:List<String>
    val maxTexture:Int

    init {
        try {
            display=EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            check(display!=EGL14.EGL_NO_DISPLAY && EGL14.eglInitialize(display,IntArray(2),0,IntArray(2),1)) {"EGL indisponible"}
            val configs=arrayOfNulls<EGLConfig>(1);val found=IntArray(1)
            // 0x40 is EGL_OPENGL_ES3_BIT.
            check(EGL14.eglChooseConfig(display,intArrayOf(EGL14.EGL_RENDERABLE_TYPE,0x40,EGL14.EGL_SURFACE_TYPE,EGL14.EGL_PBUFFER_BIT,EGL14.EGL_NONE),0,configs,0,1,found,0) && found[0]>0) {"aucune configuration ES 3"}
            context=EGL14.eglCreateContext(display,configs[0],EGL14.EGL_NO_CONTEXT,intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION,3,EGL14.EGL_NONE),0)
            check(context!=EGL14.EGL_NO_CONTEXT) {"contexte ES 3 refusé"}
            surface=EGL14.eglCreatePbufferSurface(display,configs[0],intArrayOf(EGL14.EGL_WIDTH,1,EGL14.EGL_HEIGHT,1,EGL14.EGL_NONE),0)
            check(EGL14.eglMakeCurrent(display,surface,surface,context)) {"contexte non activé"}
        } catch(e:Throwable) {close();throw e}
        val numbers=IntArray(1)
        GLES20.glGetIntegerv(GLES30.GL_MAJOR_VERSION,numbers,0);val major=numbers[0]
        GLES20.glGetIntegerv(GLES30.GL_MINOR_VERSION,numbers,0);version=major*10+numbers[0]
        renderer=GLES20.glGetString(GLES20.GL_RENDERER).orEmpty()
        driver=GLES20.glGetString(GLES20.GL_VERSION).orEmpty()
        extensions=GLES20.glGetString(GLES20.GL_EXTENSIONS).orEmpty().split(' ').filter {it.isNotEmpty()}.sorted()
        GLES20.glGetIntegerv(GLES20.GL_MAX_TEXTURE_SIZE,numbers,0);maxTexture=numbers[0]
    }

    override fun close() {
        if(display==EGL14.EGL_NO_DISPLAY) return
        EGL14.eglMakeCurrent(display,EGL14.EGL_NO_SURFACE,EGL14.EGL_NO_SURFACE,EGL14.EGL_NO_CONTEXT)
        if(surface!=EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display,surface)
        if(context!=EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(display,context)
        EGL14.eglReleaseThread()
        display=EGL14.EGL_NO_DISPLAY;context=EGL14.EGL_NO_CONTEXT;surface=EGL14.EGL_NO_SURFACE
    }
}

/** The compute shaders of the lab: one invocation per output pixel, FP32 in highp. */
internal object GpuShaders {
    private const val HEAD="""#version 310 es
layout(local_size_x=8,local_size_y=8) in;
precision highp float;
precision highp int;
layout(std430,binding=0) readonly buffer A { float a[]; };
layout(std430,binding=1) writeonly buffer O { float o[]; };
layout(std430,binding=2) readonly buffer W { float w[]; };
uniform ivec3 inShape;
uniform ivec3 outShape;
uniform ivec4 params;
uniform ivec2 extra;
void main() {
    int x=int(gl_GlobalInvocationID.x);
    int y=int(gl_GlobalInvocationID.y);
    if(x>=outShape.y || y>=outShape.x) return;
    int at=(y*outShape.y+x)*outShape.z;
"""
    // params: kernel, stride, padding above, padding left. extra: fused ReLU, offset of the bias after the weights.
    private const val CONV="""    int k=params.x;
    int y0=y*params.y-params.z;
    int x0=x*params.y-params.w;
    for(int c0=0;c0<outShape.z;c0++) {
        float sum=w[extra.y+c0];
        for(int ky=0;ky<k;ky++) {
            int iy=y0+ky;
            if(iy<0 || iy>=inShape.x) continue;
            for(int kx=0;kx<k;kx++) {
                int ix=x0+kx;
                if(ix<0 || ix>=inShape.y) continue;
                int base=(iy*inShape.y+ix)*inShape.z;
                int tap=(c0*k+ky)*k+kx;
                for(int c=0;c<inShape.z;c++) sum+=a[base+c]*w[tap*inShape.z+c];
            }
        }
        o[at+c0]=extra.x==1 ? max(sum,0.0) : sum;
    }
}
"""
    private const val DEPTHWISE="""    int k=params.x;
    int y0=y*params.y-params.z;
    int x0=x*params.y-params.w;
    for(int c=0;c<outShape.z;c++) {
        float sum=w[extra.y+c];
        for(int ky=0;ky<k;ky++) {
            int iy=y0+ky;
            if(iy<0 || iy>=inShape.x) continue;
            for(int kx=0;kx<k;kx++) {
                int ix=x0+kx;
                if(ix<0 || ix>=inShape.y) continue;
                sum+=a[(iy*inShape.y+ix)*inShape.z+c]*w[(ky*k+kx)*outShape.z+c];
            }
        }
        o[at+c]=extra.x==1 ? max(sum,0.0) : sum;
    }
}
"""
    private const val POOL="""    int row=inShape.y*inShape.z;
    for(int c=0;c<outShape.z;c++) {
        int p=((y*2)*inShape.y+x*2)*inShape.z+c;
        o[at+c]=(a[p]+a[p+inShape.z]+a[p+row]+a[p+row+inShape.z])*0.25;
    }
}
"""
    private const val ADD="""    for(int c=0;c<outShape.z;c++) {
        float v=a[at+c]+w[at+c];
        o[at+c]=extra.x==1 ? max(v,0.0) : v;
    }
}
"""
    private const val RELU="""    for(int c=0;c<outShape.z;c++) o[at+c]=max(a[at+c],0.0);
}
"""
    private const val RESIZE="""    for(int c=0;c<outShape.z;c++) o[at+c]=a[((y/2)*inShape.y+x/2)*inShape.z+c];
}
"""
    fun source(kind:OpKind)=HEAD+when(kind) {
        OpKind.CONV->CONV;OpKind.DEPTHWISE->DEPTHWISE;OpKind.AVG_POOL->POOL;OpKind.ADD->ADD;OpKind.RELU->RELU;OpKind.RESIZE->RESIZE
    }
}

internal class GpuBackend:InferenceBackend {
    override val id=BackendId.GPU
    private var gl:GlContext?=null

    override fun probe():Capability {
        val context=try {GlContext()} catch(e:RuntimeException) {return Capability(false,reason=e.message.orEmpty())}
        gl=context
        if(context.version<31) {
            context.close();gl=null
            return Capability(false,accelerator=context.renderer,driver=context.driver,reason="OpenGL ES ${context.version/10}.${context.version%10}"+say(" : les nuanceurs de calcul demandent 3.1.",": compute shaders need 3.1."))
        }
        val software=listOf("swiftshader","llvmpipe","software").any {context.renderer.contains(it,true)}
        return Capability(true,accelerator=context.renderer,driver=context.driver,runtime="OpenGL ES ${context.version/10}.${context.version%10}, "+say("nuanceurs de calcul","compute shaders"),
            delegation=say("Tout le graphe en nuanceurs écrits pour ce banc : ce n’est pas un délégué d’inférence de production",
                "The whole graph in shaders written for this bench: not a production inference delegate"),
            limits=if(software) say("Moteur de rendu logiciel : ce n’est pas une mesure de GPU.","Software renderer: this is not a GPU measure.")
                else say("Le temps de calcul seul est pris autour de glFinish, sans compteur matériel.","The compute time is taken around glFinish, without a hardware counter."))
    }

    override fun compile(graph:Graph,precision:Precision,threads:Int,quantization:Quantization?):CompiledGraph {
        val context=gl ?: throw BackendFailure(Status.UNAVAILABLE,say("Contexte absent.","No context."))
        if(precision!=Precision.FP32) {
            context.close();gl=null
            throw BackendFailure(Status.UNSUPPORTED,say("Les nuanceurs de ce banc ne calculent qu’en FP32.","The shaders of this bench compute in FP32 only."))
        }
        gl=null
        return try {Compiled(context,graph)} catch(e:RuntimeException) {
            context.close()
            throw BackendFailure(Status.COMPILATION_FAILED,e.message.orEmpty())
        }
    }

    private class Compiled(private val gl:GlContext,private val graph:Graph):CompiledGraph {
        private val programs=HashMap<OpKind,Int>()
        private val tensors=IntArray(graph.tensors.size)
        private val weights=IntArray(graph.ops.size)
        private val outputSize=graph.output.size

        init {
            GLES20.glGenBuffers(tensors.size,tensors,0)
            graph.tensors.forEachIndexed {i,shape->allocate(tensors[i],null,shape.size,GLES20.GL_DYNAMIC_DRAW)}
            GLES20.glGenBuffers(weights.size,weights,0)
            graph.ops.forEachIndexed {i,op->
                if(op.weights.isNotEmpty()) {
                    val data=floats(op.weights.size+op.bias.size)
                    data.put(op.weights).put(op.bias).position(0)
                    allocate(weights[i],data,op.weights.size+op.bias.size,GLES20.GL_STATIC_DRAW)
                }
                if(op.kind !in programs) programs[op.kind]=program(GpuShaders.source(op.kind))
            }
            check("préparation")
        }

        private fun floats(count:Int):FloatBuffer=ByteBuffer.allocateDirect(Math.multiplyExact(count,4)).order(ByteOrder.nativeOrder()).asFloatBuffer()

        private fun allocate(buffer:Int,data:FloatBuffer?,count:Int,usage:Int) {
            GLES20.glBindBuffer(GLES31.GL_SHADER_STORAGE_BUFFER,buffer)
            GLES20.glBufferData(GLES31.GL_SHADER_STORAGE_BUFFER,Math.multiplyExact(count,4),data,usage)
        }

        private fun program(source:String):Int {
            val shader=GLES20.glCreateShader(GLES31.GL_COMPUTE_SHADER)
            GLES20.glShaderSource(shader,source);GLES20.glCompileShader(shader)
            val status=IntArray(1)
            GLES20.glGetShaderiv(shader,GLES20.GL_COMPILE_STATUS,status,0)
            if(status[0]==0) throw IllegalStateException("nuanceur : "+GLES20.glGetShaderInfoLog(shader).take(300))
            val program=GLES20.glCreateProgram()
            GLES20.glAttachShader(program,shader);GLES20.glLinkProgram(program);GLES20.glDeleteShader(shader)
            GLES20.glGetProgramiv(program,GLES20.GL_LINK_STATUS,status,0)
            if(status[0]==0) throw IllegalStateException("liaison : "+GLES20.glGetProgramInfoLog(program).take(300))
            return program
        }

        private fun check(stage:String) {
            val error=GLES20.glGetError()
            if(error!=GLES20.GL_NO_ERROR) throw IllegalStateException("$stage : erreur GL 0x"+Integer.toHexString(error))
        }

        override fun run(input:FloatArray,output:FloatArray):Timing {
            try {
                val begin=System.nanoTime()
                val data=floats(input.size);data.put(input).position(0)
                GLES20.glBindBuffer(GLES31.GL_SHADER_STORAGE_BUFFER,tensors[0])
                GLES20.glBufferSubData(GLES31.GL_SHADER_STORAGE_BUFFER,0,input.size*4,data)
                GLES20.glFinish()
                val start=System.nanoTime()
                graph.ops.forEachIndexed {i,op->dispatch(i,op)}
                GLES31.glMemoryBarrier(GLES31.GL_BUFFER_UPDATE_BARRIER_BIT)
                GLES20.glFinish()
                val computed=System.nanoTime()
                GLES20.glBindBuffer(GLES31.GL_SHADER_STORAGE_BUFFER,tensors[graph.ops.last().output])
                val mapped=GLES30.glMapBufferRange(GLES31.GL_SHADER_STORAGE_BUFFER,0,outputSize*4,GLES30.GL_MAP_READ_BIT) as? ByteBuffer
                    ?: throw IllegalStateException("lecture du résultat refusée")
                mapped.order(ByteOrder.nativeOrder()).asFloatBuffer().get(output)
                GLES30.glUnmapBuffer(GLES31.GL_SHADER_STORAGE_BUFFER)
                check("exécution")
                return Timing(System.nanoTime()-begin,computed-start)
            } catch(e:IllegalStateException) {throw BackendFailure(Status.EXECUTION_FAILED,e.message.orEmpty())}
        }

        private fun dispatch(index:Int,op:Op) {
            val program=programs.getValue(op.kind)
            val source=graph.tensors[op.input];val target=graph.tensors[op.output]
            GLES20.glUseProgram(program)
            GLES30.glBindBufferBase(GLES31.GL_SHADER_STORAGE_BUFFER,0,tensors[op.input])
            GLES30.glBindBufferBase(GLES31.GL_SHADER_STORAGE_BUFFER,1,tensors[op.output])
            val third=if(op.kind==OpKind.ADD) tensors[op.other] else if(op.weights.isNotEmpty()) weights[index] else 0
            GLES30.glBindBufferBase(GLES31.GL_SHADER_STORAGE_BUFFER,2,third)
            GLES20.glUniform3i(GLES20.glGetUniformLocation(program,"inShape"),source.h,source.w,source.c)
            GLES20.glUniform3i(GLES20.glGetUniformLocation(program,"outShape"),target.h,target.w,target.c)
            GLES20.glUniform4i(GLES20.glGetUniformLocation(program,"params"),op.kernel,op.stride,
                samePadding(source.h,op.kernel,op.stride),samePadding(source.w,op.kernel,op.stride))
            GLES20.glUniform2i(GLES20.glGetUniformLocation(program,"extra"),if(op.relu) 1 else 0,op.weights.size)
            GLES31.glDispatchCompute((target.w+7)/8,(target.h+7)/8,1)
            GLES31.glMemoryBarrier(GLES31.GL_SHADER_STORAGE_BARRIER_BIT)
        }

        override fun close() {
            for(program in programs.values) GLES20.glDeleteProgram(program)
            programs.clear()
            GLES20.glDeleteBuffers(tensors.size,tensors,0)
            GLES20.glDeleteBuffers(weights.size,weights,0)
            gl.close()
        }
    }
}
