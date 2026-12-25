package com.kk.labelprinter.protocol

import org.junit.Assert.assertEquals
import org.junit.Test

class ProtocolModuleSmokeTest {
    @Test
    fun `given protocol module when info queried then returns expected module metadata`() {
        assertEquals("niimbot-protocol", ProtocolModuleInfo.MODULE_NAME)
        assertEquals(384, ProtocolModuleInfo.B1_PRINTHEAD_WIDTH_PX)
    }
}
