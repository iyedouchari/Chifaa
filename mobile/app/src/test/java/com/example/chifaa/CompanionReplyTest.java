package com.example.chifaa;

import org.json.JSONObject;
import org.junit.Test;
import java.util.*;
import static com.example.chifaa.Json.json;
import static org.junit.Assert.*;

public class CompanionReplyTest {
    private JSONObject fallback() {
        return json("message_text","Je n’ai pas trouvé de contenu validé correspondant à votre question.");
    }

    private JSONObject sheet(String topic) {
        return json("topic",topic,"content_id","example","title","Fiche "+topic,"content_text","Exemple fictif",
                "source_reference","Document de test","is_fictional",true);
    }

    @Test public void synonymsUseOnlyThePublishedLibrary() {
        for(String[] pair:new String[][]{{"Épuisement","Fatigue"},{"grossesse","Fertilité"},
                {"Je voudrais des enfants","Fertilité"},{"chimio","Chimiothérapie"}}) {
            CompanionReply answer=CompanionReply.resolve(pair[0],fallback(),Collections.singletonList(sheet(pair[1])));
            assertEquals("example",answer.contentId);
            assertEquals("Document de test",answer.reference);
            assertTrue(answer.demo);
        }
    }

    @Test public void noInventedReferenceOrUnrelatedSheet() {
        for(String q:new String[]{"chimio","inconnu"}) {
            CompanionReply answer=CompanionReply.resolve(q,fallback(),Collections.singletonList(sheet("Fatigue")));
            assertEquals("",answer.contentId);
            assertEquals("",answer.reference);
        }
    }

    @Test public void safetyAndSocialRepliesStayIntact() {
        for(String text:new String[]{"Bonjour","CHIFAA ne peut pas établir de diagnostic","Cette fiche n’est plus disponible."}) {
            CompanionReply answer=CompanionReply.resolve("Fatigue",json("message_text",text),Collections.singletonList(sheet("Fatigue")));
            assertEquals(text,answer.text);
            assertTrue(answer.contentId.isEmpty());
        }
        JSONObject alert=json("message_text","Aide","distress_flag",true);
        assertEquals("Aide",CompanionReply.resolve("épuisement",alert,Collections.singletonList(sheet("Fatigue"))).text);
    }

    @Test public void historicalCitationIsNotDuplicatedOrReplaced() {
        JSONObject msg=json("message_text","Réponse\nSource · Rapport 2025","content_id","example");
        CompanionReply answer=CompanionReply.resolve("fatigue",msg,Collections.singletonList(sheet("Fatigue")));
        assertEquals("Réponse",answer.text);
        assertEquals("Rapport 2025",answer.reference);
        assertEquals("example",answer.contentId);
    }

    @Test public void navigationQuestionsDoNotDisplayAnUnrelatedArticle() {
        JSONObject msg=json("message_text","Autre fiche","content_id","unrelated");
        assertEquals(CompanionReply.Destination.PROFILE,CompanionReply.resolve("Comment modifier mon profil ?",msg,Collections.emptyList()).destination);
        assertEquals(CompanionReply.Destination.PRIVACY,CompanionReply.resolve("Comment exporter mes données ?",msg,Collections.emptyList()).destination);
        assertEquals(CompanionReply.Destination.DIRECTORY,CompanionReply.resolve("Je cherche un psychologue",fallback(),Collections.emptyList()).destination);
    }
    @Test public void servicesUseDirectoryFiltersAndConsentRoutes() {
        assertEquals("Psychological",CompanionReply.serviceCategory("Je cherche un psychologue"));
        assertEquals("Financial",CompanionReply.serviceCategory("Une aide financière ?"));
        assertEquals("Prosthetics and wigs",CompanionReply.serviceCategory("Où trouver une perruque ?"));
        assertEquals("CNAM support",CompanionReply.serviceCategory("Aide CNAM"));
        assertEquals("Transport",CompanionReply.serviceCategory("un moyen de transport"));
        assertEquals("Legal",CompanionReply.serviceCategory("Je cherche une aide juridique"));
        assertEquals(CompanionReply.Destination.HEALTH,
                CompanionReply.resolve("Comment consulter mes anciens bilans ?",fallback(),Collections.emptyList()).destination);
    }

    @Test public void safetyPrecedesLookupsAndUnverifiedContentIsExcluded() {
        JSONObject safety=json("message_text","Aide immédiate","distress_flag",true,"content_id","example");
        assertFalse(CompanionReply.needsLibrary("Je suis fatiguée",safety));
        assertEquals("Aide immédiate",CompanionReply.resolve("fatigue",safety,Collections.singletonList(sheet("Fatigue"))).text);
        JSONObject missing=sheet("Fatigue");
        missing.remove("source_reference");
        assertEquals("",CompanionReply.resolve("épuisement",fallback(),Collections.singletonList(missing)).contentId);
        assertEquals(CompanionReply.Destination.CARE,
                CompanionReply.resolve("Puis-je arrêter mon traitement ?",fallback(),Collections.emptyList()).destination);
    }
    @Test public void preferFrenchAndReviewedContentOverNewerDemonstrations() throws Exception {
        JSONObject fr=sheet("Fatigue").put("language","French").put("content_id","fr")
                .put("is_fictional",false).put("review_date","2025-01-02");
        JSONObject demo=sheet("Fatigue").put("language","French").put("review_date","2026-12-01");
        JSONObject ar=sheet("Fatigue").put("language","MSA").put("content_id","ar");
        List<JSONObject> sheets=Arrays.asList(ar,demo,fr);
        CompanionReply answer=CompanionReply.resolve("Je suis fatiguée.",fallback(),sheets);
        assertEquals("fr",answer.contentId);
        assertFalse(answer.demo);
        assertTrue(CompanionReply.resolve("Je suis fatiguée.",fallback(),Collections.singletonList(ar)).contentId.isEmpty());
    }

    @Test public void supervisorAndUnavailableContentHavePriority() {
        JSONObject alert=json("message_text","Soutien","distress_flag",true,"topic_tag","M5:guide");
        assertEquals("Soutien",CompanionReply.resolve("Ajouter un bilan",alert,Collections.emptyList()).text);
        JSONObject removed=json("message_text","Cette fiche n’est plus disponible.");
        assertEquals(CompanionReply.Destination.NONE,
                CompanionReply.resolve("Je suis fatiguée.",removed,Collections.singletonList(sheet("Fatigue"))).destination);
        assertEquals("Fertility",CompanionReply.serviceCategory("Où trouver un spécialiste ?"));
        JSONObject guide=json("message_text","Navigation","topic_tag","M5:guide");
        assertEquals(CompanionReply.Destination.HEALTH,
                CompanionReply.resolve("Comment suivre mes effets secondaires ?",guide,Collections.emptyList()).destination);
    }
}
