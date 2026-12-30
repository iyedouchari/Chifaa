package com.example.chifaa;

import org.json.*;
import org.junit.*;
import java.util.*;
import static org.junit.Assert.*;
import static com.example.chifaa.Json.*;
import com.example.chifaa.data.PatientRepository;

public class WorkflowTest {
    @Test public void publicationRoleAndQueue() {
        JSONObject draft = json("approval_status","Draft");
        assertEquals(Arrays.asList("edit","submit"),Workspace.editorialActions("content",draft));
        assertTrue(Workspace.editorialActions("clinical",draft).isEmpty());
        JSONObject submitted = json("approval_status","Draft","queue","review");
        assertEquals(Arrays.asList("approve"),Workspace.editorialActions("clinical",submitted));
        assertTrue(Workspace.editorialActions("content",submitted).isEmpty());
        JSONObject approved = json("approval_status","Clinically approved");
        assertEquals(Arrays.asList("retire"),Workspace.editorialActions("clinical",approved));
        assertEquals(Arrays.asList("version"),Workspace.editorialActions("content",approved));
        assertTrue(Workspace.editorialActions("data",approved).isEmpty());
    }

    @Test public void historyIncludesParentsAndRevisions() {
        JSONObject initial = json("content_id","A");
        JSONObject second = json("content_id","B","previous_id","A");
        JSONObject third = json("content_id","C","previous_id","B");
        assertEquals(Arrays.asList(initial,third,second),Workspace.history(
                Arrays.asList(initial,third,second,json("content_id","D")),third));
    }

    @Test public void activeConsentRequiresCurrentVersion() {
        List<JSONObject> records = Arrays.asList(json("consent_purpose","Health data","consent_status","Given","consent_version","2"));
        assertTrue(PatientGraph.granted(records,"Health data","2"));
        assertFalse(PatientGraph.granted(records,"Health data","3"));
        assertFalse(PatientGraph.granted(records,"Service use","2"));
    }

    @Test public void quotedCsv() throws Exception {
        JSONObject data = json("items",new JSONArray().put("un, deux"));
        assertEquals("section,json\r\n\"items\",\"[\"\"un, deux\"\"]\"",Privacy.exportText(data,"CSV"));
        assertTrue(new JSONObject(Privacy.exportText(data,"JSON")).has("items"));
    }
}
