package com.atomosremote.nativeapp.ui.settings

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class B48186PowerGatewayTest {

    @Test
    fun testAllPowerControls() = runBlocking {

        for (control in PowerGateway.Control.values()) {

            // Synthetic IDs for unit tests ONLY.
            val getId = 1
            val setId = 2
            val rxId = 3

            var current = control.values.last

            val events = mutableListOf<String>()

            val transport = object : PowerGateway.Transport {

                override suspend fun get(
                    opcode: Int,
                    responseOpcode: Int
                ): ByteArray {

                    assertEquals(getId, opcode)
                    assertEquals(rxId, responseOpcode)

                    events.add("GET:$current")

                    return byteArrayOf(
                        0x08,
                        current.toByte()
                    )
                }

                override suspend fun set(
                    opcode: Int,
                    payload: ByteArray
                ): Boolean {

                    assertEquals(setId, opcode)
                    assertEquals(2, payload.size)
                    assertEquals(0x08.toByte(), payload[0])

                    current = payload[1].toInt() and 0xFF

                    events.add("SET:$current")

                    return true
                }
            }

            val gateway = PowerGateway(
                transport,
                mapOf(
                    control to PowerGateway.Route(
                        getId,
                        setId,
                        rxId
                    )
                )
            )

            assertEquals(
                current,
                gateway.get(control)
            )

            for (value in control.values) {

                events.clear()

                val before = current

                val actual = gateway.set(
                    control,
                    value
                )

                assertEquals(value, actual)

                val expected = if (before != value) {
                    listOf(
                        "GET:$before",
                        "SET:$value",
                        "GET:$value"
                    )
                } else {
                    listOf(
                        "GET:$before",
                        "GET:$value"
                    )
                }

                assertEquals(expected, events)

                println(
                    "POWER_TEST_PASS " +
                    control.name +
                    " value=" + value +
                    " display=" +
                    gateway.display(control, actual) +
                    " flow=" + events
                )
            }
        }
    }

    @Test
    fun rejectedSetMustFail() = runBlocking {

        val control = PowerGateway.Control.TURBO_COOL

        val transport = object : PowerGateway.Transport {

            override suspend fun get(
                opcode: Int,
                responseOpcode: Int
            ) = byteArrayOf(0x08, 0x00)

            override suspend fun set(
                opcode: Int,
                payload: ByteArray
            ) = false
        }

        val gateway = PowerGateway(
            transport,
            mapOf(control to PowerGateway.Route(1, 2, 3))
        )

        var rejected = false

        try {
            gateway.set(control, 1)
        } catch (e: IllegalStateException) {
            rejected = true
        }

        assertTrue(rejected)

        println("SET_REJECTION_PROTECTION_PASS")
    }

    @Test
    fun readbackMismatchMustFail() = runBlocking {

        val control = PowerGateway.Control.DIM_DISPLAY

        val transport = object : PowerGateway.Transport {

            override suspend fun get(
                opcode: Int,
                responseOpcode: Int
            ) = byteArrayOf(0x08, 0x00)

            override suspend fun set(
                opcode: Int,
                payload: ByteArray
            ) = true
        }

        val gateway = PowerGateway(
            transport,
            mapOf(control to PowerGateway.Route(1, 2, 3))
        )

        var mismatch = false

        try {
            gateway.set(control, 1)
        } catch (e: IllegalStateException) {
            mismatch = true
        }

        assertTrue(mismatch)

        println("READBACK_MISMATCH_PROTECTION_PASS")
    }
}
