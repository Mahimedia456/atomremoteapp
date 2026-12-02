package com.atomosremote.nativeapp.ui.settings

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal class PowerGateway(
    private val transport: Transport,
    private val routes: Map<Control, Route>
) {
    enum class Control(val values: IntRange) {
        COOLING_MODE(0..2),
        TURBO_COOL(0..1),
        DIM_DISPLAY(0..1)
    }

    data class Route(
        val getOpcode: Int,
        val setOpcode: Int,
        val responseOpcode: Int
    )

    interface Transport {
        suspend fun get(
            opcode: Int,
            responseOpcode: Int
        ): ByteArray

        suspend fun set(
            opcode: Int,
            payload: ByteArray
        ): Boolean
    }

    private val mutex = Mutex()

    private fun route(control: Control): Route =
        requireNotNull(routes[control])

    private fun encode(
        control: Control,
        value: Int
    ): ByteArray {
        require(value in control.values)
        return byteArrayOf(0x08, value.toByte())
    }

    private fun decode(
        control: Control,
        payload: ByteArray
    ): Int {
        require(payload.size == 2)
        require(payload[0] == 0x08.toByte())

        val value = payload[1].toInt() and 0xFF
        require(value in control.values)

        return value
    }

    private suspend fun read(control: Control): Int {
        val r = route(control)
        return decode(
            control,
            transport.get(r.getOpcode, r.responseOpcode)
        )
    }

    suspend fun get(control: Control): Int =
        mutex.withLock { read(control) }

    suspend fun set(
        control: Control,
        value: Int
    ): Int = mutex.withLock {
        val payload = encode(control, value)
        val r = route(control)
        val current = read(control)

        if (current != value) {
            check(transport.set(r.setOpcode, payload)) {
                "Recorder rejected SET"
            }
        }

        val actual = read(control)
        check(actual == value) {
            "SET readback mismatch"
        }

        actual
    }

    fun display(control: Control, value: Int): String {
        require(value in control.values)

        return when (control) {
            Control.COOLING_MODE ->
                listOf("Auto", "Low", "Medium")[value]

            Control.TURBO_COOL,
            Control.DIM_DISPLAY ->
                listOf("Off", "On")[value]
        }
    }
}
