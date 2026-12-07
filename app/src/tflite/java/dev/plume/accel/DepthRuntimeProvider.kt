package dev.plume.accel

import org.tensorflow.lite.Interpreter
import org.tensorflow.lite.nnapi.NnApiDelegate
import java.io.File
import java.nio.ByteBuffer

/** The lab build: TensorFlow Lite 2.16.1. Its native library is only loaded by the first session, in ":accel". */
internal fun depthRuntime():DepthRuntime? = TfliteRuntime

private object TfliteRuntime:DepthRuntime {
    override val name="TensorFlow Lite 2.16.1"

    override fun open(model:File,setup:DepthSetup):DepthSession {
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
