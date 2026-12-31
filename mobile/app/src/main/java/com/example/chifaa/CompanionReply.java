package com.example.chifaa;

import org.json.JSONObject;
import java.util.Collections;
import java.util.List;

import static com.example.chifaa.Json.value;

final class CompanionReply {
    enum Destination { LIBRARY, DIRECTORY, PROFILE, HEALTH, PRIVACY, CARE, NONE }

    // Search concepts, never sample medical answers. Only published sheets supply content.
    private static final String[][] TOPICS = {
        {"fatigue", "fatiguee", "epuisement", "fatiguees", "epuise", "epuiser", "epuisee", "التعب", "متعبة"},
        {"fertilite", "grossesse", "enfants", "enceinte", "الخصوبة", "الحمل"},
        {"chimiotherapie", "chimio", "العلاج الكيميائي"},
        {"radiotherapie", "rayons", "العلاج الاشعاعي"},
        {"hormonotherapie", "العلاج الهرموني"},
        {"nausees", "nausee", "الغثيان"},
        {"douleur", "douleurs", "الالم"},
        {"cheveux", "alopecie", "الشعر"},
        {"nutrition", "alimentation", "manger", "التغذية"},
        {"sommeil", "dormir", "insomnie", "النوم"},
        {"consultation", "rendez vous", "موعد"},
        {"effets secondaires", "effets indesirables", "الاثار الجانبية"},
        {"diagnostic", "diagnostique", "التشخيص"},
        {"traitements possibles","types de traitements", "traitements du cancer", "انواع العلاج"},
        {"types de cancer", "types du cancer", "types de cancer du sein"},
        {"stades du cancer", "stades du cancer du sein", "stade du cancer"},
        {"cancer du sein", "سرطان الثدي"}
    };

    final String text, reference, contentId;
    final Destination destination;
    final boolean demo;

    private CompanionReply(String text, String reference, String contentId, Destination destination, boolean demo) {
        this.text = text;
        this.reference = reference;
        this.contentId = contentId;
        this.destination = destination;
        this.demo = demo;
    }

    private static boolean has(String words, String... phrases) {
        for (String phrase : phrases) if (words.contains(" " + phrase + " ")) return true;
        return false;
    }

    static boolean asks(String question, String... keys) {
        return has(" " + String.join(" ", Browse.words(question)) + " ", keys);
    }

    private static String[] concept(String question) {
        String words = " " + String.join(" ", Browse.words(question)) + " ";
        for (String[] topic : TOPICS) if (has(words,topic)) return topic;
        return null;
    }

    static String lookup(String question) {
        String[] topic = concept(question);
        return topic == null ? "" : topic[0];
    }

    private static boolean relevant(JSONObject sheet, String[] topic) {
        String fields = value(sheet,"topic") + " " + value(sheet,"title");
        return has(" " + String.join(" ", Browse.words(fields)) + " ", topic);
    }

    private static final String CITATION = "\nSource · ";

    static boolean needsLibrary(String question, JSONObject message) {
        if (message.optBoolean("distress_flag")) return false;
        String text = value(message,"message_text").trim();
        if (value(message,"content_id").isEmpty())
            return (noMatch(text) || "M5:search".equals(value(message,"topic_tag"))) && concept(question) != null;
        return concept(question) != null || !text.contains(CITATION);
    }

    private static boolean noMatch(String response) {
        return response.startsWith("Je n’ai pas trouvé de contenu validé")
                || response.startsWith("Je n'ai pas trouvé de contenu validé");
    }

    static String serviceCategory(String question) {
        String words = " " + String.join(" ", Browse.words(question)) + " ";
        if (has(words,"specialiste","مختص")) return "Fertility";
        if (has(words,"psychologue","psy","soutien psychologique","طبيب نفسي")) return "Psychological";
        if (has(words,"aide financiere","argent","مساعدة مالية")) return "Financial";
        if (has(words,"aide juridique","مساعدة قانونية")) return "Legal";
        if (has(words,"perruque","prothese","شعر مستعار")) return "Prosthetics and wigs";
        if (has(words,"cnam")) return "CNAM support";
        if (has(words,"transport","نقل")) return "Transport";
        if (has(words,"association","جمعية")) return "Peers";
        return "";
    }

    static CompanionReply resolve(String question, JSONObject message, List<JSONObject> sheets) {
        String text = value(message,"message_text").trim();
        String id = value(message,"content_id");
        // Safety, refusal, social and withdrawn-content replies must stay intact.
        String intent = value(message,"topic_tag");
        boolean navigation = "M5:guide".equals(intent) || "M5:unmatched".equals(intent) || "M5:search".equals(intent);
        if (message.optBoolean("distress_flag") || (id.isEmpty() && !noMatch(text) && !navigation))
            return new CompanionReply(text,"","",Destination.NONE,false);

        String words = " " + String.join(" ", Browse.words(question)) + " ";
        if (has(words,"arreter mon traitement","arreter le traitement","quel medicament","quelle dose",
                "ai je un cancer","j ai un cancer","هل لدي سرطان","ايقاف العلاج"))
            return guide(Destination.CARE);
        if (has(words,"modifier mon profil","changer la langue","mon profil","تغيير اللغة","ملفي الشخصي"))
            return guide(Destination.PROFILE);
        if (has(words,"suivre mes effets secondaires","ajouter un bilan","anciens bilans","historique des bilans","nouveau bilan","اضافة تقييم"))
            return guide(Destination.HEALTH);
        if (has(words,"consentement","consentements","exporter mes donnees","supprimer mon compte","حذف حسابي"))
            return guide(Destination.PRIVACY);
        if (!serviceCategory(question).isEmpty())
            return guide(Destination.DIRECTORY);

        String[] topic = concept(question);
        JSONObject linked = null;
        for (JSONObject sheet : sheets) {
            if (!id.isEmpty() && id.equals(value(sheet,"content_id"))) { linked = sheet; break; }
        }
        if (topic != null && (linked == null || !relevant(linked,topic))) {
            JSONObject match = null;
            boolean arabic = question.matches("(?s).*\\p{IsArabic}.*");
            for (JSONObject sheet : sheets) {
                String language = value(sheet,"language");
                if (!language.isEmpty() && (arabic ? "French".equals(language) : !"French".equals(language))) continue;
                if (!relevant(sheet,topic) || value(sheet,"source_reference").trim().isEmpty()
                        || value(sheet,"content_id").isEmpty() || value(sheet,"content_text").trim().isEmpty()) continue;
                if (match == null || (match.optBoolean("is_fictional") && !sheet.optBoolean("is_fictional"))
                        || (match.optBoolean("is_fictional")==sheet.optBoolean("is_fictional")
                        && value(sheet,"review_date").compareTo(value(match,"review_date")) > 0))
                    match = sheet;
            }
            if (match != null && (id.isEmpty() || linked != null)) {
                return new CompanionReply(value(match,"title") + "\n" + value(match,"content_text"),
                        value(match,"source_reference"),value(match,"content_id"),Destination.LIBRARY,
                        match.optBoolean("is_fictional"));
            }
            if (linked != null) return guide(Destination.LIBRARY);
        }
        if (id.isEmpty()) return guide(Destination.LIBRARY);

        // The current API embeds the citation in the answer. Older messages can lack it.
        int at = text.lastIndexOf(CITATION);
        String source = at < 0 ? "" : text.substring(at + CITATION.length()).trim();
        if (source.isEmpty()) source = value(linked,"source_reference").trim();
        if (at >= 0) text = text.substring(0,at);
        return new CompanionReply(text,source,id,Destination.LIBRARY,false);
    }

    private static CompanionReply guide(Destination destination) {
        return new CompanionReply("","","",destination,false);
    }
}
