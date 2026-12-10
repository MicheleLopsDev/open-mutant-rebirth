package io.github.michelelopsdev.openmutant.vm

import kotlin.test.Test
import kotlin.test.assertEquals

class EngineInfoTest {
    @Test
    fun `il nome del motore è quello del progetto`() {
        assertEquals("Open Mutant Rebirth", EngineInfo.NAME)
    }
}
