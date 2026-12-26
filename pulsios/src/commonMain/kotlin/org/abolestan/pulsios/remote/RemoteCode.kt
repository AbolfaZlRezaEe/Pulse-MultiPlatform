package org.abolestan.pulsios.remote

internal object RemoteCode {
    const val CLIENT_HELLO = 0
    const val SERVER_HELLO = 1
    const val PAUSE = 2
    const val RESUME = 3
    const val PING = 6
    const val MESSAGE_STORED = 7
    const val TASK_CREATED = 8
    const val TASK_PROGRESS = 9
    const val TASK_COMPLETED = 10
    const val MESSAGE = 13
}
