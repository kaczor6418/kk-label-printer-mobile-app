package com.kk.labelprinter.engine

import org.junit.Assert.assertEquals
import org.junit.Test

class EngineModuleSmokeTest {
    @Test
    fun `given label engine module when info queried then returns expected module metadata`() {
        assertEquals("label-engine", EngineModuleInfo.MODULE_NAME)
        assertEquals(203, EngineModuleInfo.DEFAULT_DPI)
    }
}
