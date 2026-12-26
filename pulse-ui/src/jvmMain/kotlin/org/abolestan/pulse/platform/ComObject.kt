package org.abolestan.pulse.platform

import com.sun.jna.Function
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.ptr.PointerByReference

internal class ComObject(
    private val pointer: Pointer,
) : AutoCloseable {

    companion object {
        private const val RELEASE = 2

        fun create(
            block: (PointerByReference) -> Int,
        ): ComObject {
            val reference = PointerByReference()
            checkResult(block(reference))
            return ComObject(pointer = checkNotNull(reference.value))
        }

        fun checkResult(
            result: Int,
        ) {
            if (result < 0) throw WindowsNativeException(result)
        }
    }

    override fun close() {
        invoke(index = RELEASE, arguments = emptyArray())
    }

    fun call(
        index: Int,
        vararg arguments: Any?,
    ) = checkResult(invoke(index = index, arguments = arguments))

    fun createFrom(
        index: Int,
        vararg arguments: Any?,
    ): ComObject = create { reference -> invoke(index = index, arguments = arrayOf(*arguments, reference)) }

    fun asArgument(): Pointer = pointer

    private fun invoke(
        index: Int,
        arguments: Array<out Any?>,
    ): Int {
        val table = pointer.getPointer(0)
        val function = Function.getFunction(table.getPointer(index.toLong() * Native.POINTER_SIZE))
        val nativeArguments = arguments.map { if (it is ComObject) it.pointer else it }
        return function.invokeInt(arrayOf(pointer, *nativeArguments.toTypedArray()))
    }
}
