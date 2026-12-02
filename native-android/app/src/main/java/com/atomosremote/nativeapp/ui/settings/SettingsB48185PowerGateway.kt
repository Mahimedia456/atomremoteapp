package com.atomosremote.nativeapp.ui.settings

internal object SettingsB48185PowerGateway {

    enum class Control(
        val getCommand: String,
        val setCommand: String,
        val options: List<String>
    ) {
        COOLING_MODE(
            "General.FanCoolingModeGet",
            "General.FanCoolingModeSet",
            listOf("Auto", "Low", "Medium")
        ),
        TURBO_COOL(
            "General.FanTurboCoolGet",
            "General.FanTurboCoolSet",
            listOf("Off", "On")
        ),
        DIM_DISPLAY(
            "General.FanDimDisplayGet",
            "General.FanDimDisplaySet",
            listOf("Off", "On")
        )
    }

    enum class Operation {
        GET, SET
    }

    data class Request(
        val control: Control,
        val operation: Operation,
        val symbolicCommand: String,
        val candidatePayload: ByteArray?,
        val opcode: Int? = null,
        val transmissionAllowed: Boolean = false,
        val reason: String = "WIRE_MAPPING_UNVERIFIED"
    )

    fun prepareGet(control: Control): Request {
        return Request(
            control = control,
            operation = Operation.GET,
            symbolicCommand = control.getCommand,
            candidatePayload = null
        )
    }

    fun prepareSet(
        control: Control,
        option: Int
    ): Request {
        require(option in control.options.indices)

        return Request(
            control = control,
            operation = Operation.SET,
            symbolicCommand = control.setCommand,
            candidatePayload = byteArrayOf(
                0x08.toByte(),
                option.toByte()
            )
        )
    }

    fun canTransmit(request: Request): Boolean {
        // Fail closed until independently verified.
        return false
    }

    fun selfTest(): Boolean {
        for (control in Control.values()) {
            val get = prepareGet(control)

            check(get.opcode == null)
            check(!canTransmit(get))
            check(!get.transmissionAllowed)

            for (option in control.options.indices) {
                val set = prepareSet(control, option)

                check(set.opcode == null)
                check(!canTransmit(set))
                check(!set.transmissionAllowed)

                check(
                    set.candidatePayload!!.contentEquals(
                        byteArrayOf(
                            0x08.toByte(),
                            option.toByte()
                        )
                    )
                )
            }
        }
        return true
    }
}
