package org.abolestan.pulsios.capture

import kotlinx.cinterop.ObjCObjectVar
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import platform.Foundation.HTTPBody
import platform.Foundation.HTTPBodyStream
import platform.Foundation.NSData
import platform.Foundation.NSInputStream
import platform.Foundation.NSMutableURLRequest
import platform.Foundation.NSOutputStream
import platform.Foundation.NSStream
import platform.Foundation.create
import platform.Foundation.getBoundStreamsWithBufferSize
import platform.darwin.DISPATCH_QUEUE_PRIORITY_DEFAULT
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_global_queue
import platform.posix.usleep

internal class UrlRequestBody(
    private val stream: NSInputStream,
    private val body: BoundedBody,
    private val load: UrlProtocolLoad,
) {
    private companion object {
        const val CHUNK_SIZE = 32_768
        const val WAIT_MICROSECONDS = 2_000u
    }

    private val buffer = ByteArray(CHUNK_SIZE)
    private val pending = mutableListOf<ByteArray>()

    fun attach(
        request: NSMutableURLRequest,
        send: (NSMutableURLRequest) -> Unit,
    ) {
        dispatch_async(dispatch_get_global_queue(DISPATCH_QUEUE_PRIORITY_DEFAULT.toLong(), 0u)) {
            stream.open()
            var chunk = read()
            while (chunk != null && body.isComplete && !load.isStopped) {
                pending.add(chunk)
                chunk = read()
            }
            chunk?.let(pending::add)
            val failure = stream.streamError
            if (failure != null) {
                stream.close()
                load.failed(failure)
                return@dispatch_async
            }
            val complete = body.bytes()
            if (complete != null) {
                stream.close()
                request.HTTPBodyStream = null
                request.HTTPBody = data(complete)
                send(request)
            } else {
                pipe(request, send)
            }
        }
    }

    private fun pipe(
        request: NSMutableURLRequest,
        send: (NSMutableURLRequest) -> Unit,
    ) = memScoped {
        val input = alloc<ObjCObjectVar<NSInputStream?>>()
        val output = alloc<ObjCObjectVar<NSOutputStream?>>()
        NSStream.getBoundStreamsWithBufferSize(
            bufferSize = CHUNK_SIZE.toULong(),
            inputStream = input.ptr,
            outputStream = output.ptr,
        )
        val source = input.value ?: return@memScoped
        val sink = output.value ?: return@memScoped
        request.HTTPBodyStream = source
        sink.open()
        send(request)
        var isOpen = pending.all { write(sink, it) }
        pending.clear()
        while (isOpen) {
            val chunk = read() ?: break
            isOpen = write(sink, chunk)
        }
        stream.streamError?.let(load::failed)
        sink.close()
        stream.close()
    }

    private fun read(): ByteArray? {
        val count = buffer.usePinned { stream.read(it.addressOf(0).reinterpret(), CHUNK_SIZE.toULong()) }
        if (count <= 0) return null
        return buffer.copyOf(count.toInt()).also(body::append)
    }

    private fun write(
        sink: NSOutputStream,
        bytes: ByteArray,
    ): Boolean {
        var offset = 0
        while (offset < bytes.size) {
            if (load.isStopped) return false
            if (!sink.hasSpaceAvailable) {
                if (sink.streamError != null) return false
                usleep(WAIT_MICROSECONDS)
                continue
            }
            val count = bytes.usePinned {
                sink.write(it.addressOf(offset).reinterpret(), (bytes.size - offset).toULong())
            }
            if (count < 0) return false
            offset += count.toInt()
        }
        return true
    }

    private fun data(bytes: ByteArray): NSData =
        if (bytes.isEmpty()) {
            NSData()
        } else {
            bytes.usePinned {
                NSData.create(
                    bytes = it.addressOf(0),
                    length = bytes.size.toULong(),
                )
            }
        }
}
