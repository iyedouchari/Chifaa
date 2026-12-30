package com.example.chifaa;

import org.json.*;
import org.junit.*;
import java.util.*;
import static org.junit.Assert.*;
import static com.example.chifaa.Json.*;
import com.example.chifaa.data.PatientRepository;

public class HealthEntryTest {
    @Test public void countsPerCheckinNotPerDay() throws Exception {
        JSONArray history = new JSONArray()
                .put(json("date","2026-02-10","effects",new JSONArray().put("X").put("Y")))
                .put(json("date","2026-02-09","effects",new JSONArray()))
                .put(json("date","2026-02-10","effects",new JSONArray().put("X")))
                .put(json("date","2026-02-11","effects",JSONObject.NULL))
                .put(json("date","2026-02-12"))
                .put(json("date","2026-02-13","effects",new JSONArray().put(JSONObject.NULL)));
        List<HealthHistory.Entry> entries = HealthHistory.entries(history,Collections.singletonMap("X","Effet X"));
        List<Integer> totals = new ArrayList<>();
        for (HealthHistory.Entry entry : entries) totals.add(entry.count());
        assertEquals(Arrays.asList(0,2,1,null,null,null),totals);
        assertEquals("09/02/2026",entries.get(0).title());
        assertEquals("10/02/2026 · Bilan 1",entries.get(1).title());
        assertEquals("10/02/2026 · Bilan 2",entries.get(2).title());
        assertTrue(entries.get(1).summary().contains("code Y"));
        assertEquals("Effet X",entries.get(2).summary());
        assertNotEquals(entries.get(0).summary(),entries.get(3).summary());
    }

    @Test public void leapDayAndFutureDates() {
        assertFalse(HealthSpace.validDay("2024-02-30"));
        assertTrue(HealthSpace.validDay("2024-02-29"));
        assertFalse(HealthSpace.validDay("2999-01-01"));
    }
}
