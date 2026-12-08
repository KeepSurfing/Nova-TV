package dev.plume.accel

import org.tensorflow.lite.Interpreter
import org.tensorflow.lite.nnapi.NnApiDelegate
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** TensorFlow Lite 2.16.1. Its native library is only loaded by the first session, in ":depth" or in the lab's ":accel". */
internal fun depthRuntime():DepthRuntime? = TfliteRuntime

private object TfliteRuntime:DepthRuntime {
    override val name="TensorFlow Lite 2.16.1"

    override fun open(model:File,setup:DepthSetup):DepthSession {
        // The model is read into the process's own memory. Mapped from the file, the vendor's driver would be handed
        // NOVA's file itself, which Android does not let it read, and everything would stay on the CPU.
        val bytes=ByteBuffer.allocateDirect(model.length().toInt()).order(ByteOrder.nativeOrder())
        model.inputStream().channel.use {source->while(bytes.hasRemaining() && source.read(bytes)>=0) {}}
        bytes.rewind()
        return open(bytes,setup)
    }

    override fun open(model:ByteBuffer,setup:DepthSetup):DepthSession {
        val delegate=setup.accelerator?.let {device->
            NnApiDelegate(NnApiDelegate.Options().setAcceleratorName(device).setUseNnapiCpu(false)
                .setExecutionPreference(NnApiDelegate.Options.EXECUTION_PREFERENCE_SUSTAINED_SPEED))
        }
        val options=Interpreter.Options().apply {
            setNumThreads(setup.threads)
            setUseXNNPACK(setup.xnnpack)
            delegate?.let {addDelegate(it)}
        }
        val interpreter=try {Interpreter(model,options).also {it.allocateTensors()}}
            catch(e:RuntimeException) {delegate?.close();throw e}
        return object:DepthSession {
            override fun invoke(input:ByteBuffer,output:ByteBuffer)=interpreter.run(input,output)
            override fun close() {interpreter.close();delegate?.close()}
        }
    }
}
