package com.example.chifaa

import org.json.JSONArray
import org.junit.Assert.*
import org.junit.Test

class HealthEntryTest {
    @Test fun countsPerCheckinNotPerDay(){
        val values=healthEntries(JSONArray("""[
            {"date":"2026-02-10","effects":["X","Y"]},
            {"date":"2026-02-09","effects":[]},
            {"date":"2026-02-10","effects":["X"]},
            {"date":"2026-02-11","effects":null},
            {"date":"2026-02-12"},
            {"date":"2026-02-13","effects":[null]}
        ]"""),mapOf("X" to "Effet X"))
        assertEquals(listOf(0,2,1,null,null,null),values.map{it.count})
        assertEquals("09/02/2026",values.first().title)
        assertEquals("10/02/2026 · Bilan 1",values[1].title)
        assertEquals("10/02/2026 · Bilan 2",values[2].title)
        assertTrue(values[1].summary.contains("code Y"))
        assertEquals("Effet X",values[2].summary)
        assertNotEquals(values[0].summary,values[3].summary)
    }
}
