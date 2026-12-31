package com.example.chifaa;

import android.graphics.Color;
import android.view.View;
import androidx.core.view.OneShotPreDrawListener;
import android.widget.*;
import com.example.chifaa.data.ChifaaApi;
import org.json.*;
import java.util.*;
import static com.example.chifaa.data.PatientRepository.rows;
import static com.example.chifaa.Json.*;

final class Chat extends Screen {
    final Portal portal;
    String id = "", draft = "";
    List<JSONObject> threads = Collections.emptyList();

    List<JSONObject> sheets = Collections.emptyList();

    Chat(Portal portal) { super(portal.a); this.portal = portal; }

    void open() {
        id = draft = "";
        sheets = Collections.emptyList();
        start(portal::home, s(R.string.chat));
        portal.tabs(-1);
        call("/chat", null);
    }

    void call(String path, JSONObject body) {
        String method = body == null ? "GET" : path.endsWith("/rating") ? "PUT" : "POST";
        a.run(() -> a.api.request(path, method, body, a.token), response -> {
            threads = rows(response.optJSONArray("items"));
            if (path.equals("/chat") && body != null) id = response.optString("session_id");
            if (path.endsWith("/messages")) {
                draft = "";
                resolveSheets();
            } else if (path.endsWith("/rating")) render(true);
            else render();
        }, error -> {
            a.failure(error);
            if (a.patient != null && portal.patient.health && !(error instanceof ChifaaApi.ApiFailure))
                a.link(s(R.string.retry), () -> call(path, body));
        });
    }

    void list() {
        draft = id = "";
        sheets = Collections.emptyList();
        render();
    }

    private JSONObject currentThread() {
        for (JSONObject thread : threads) {
            if (id.equals(thread.optString("session_id"))) return thread;
        }
        return null;
    }

    private void resolveSheets() {
        JSONObject current = currentThread();
        sheets = Collections.emptyList();
        String question = "";
        if (current != null) for (JSONObject message : rows(current.optJSONArray("messages"))) {
            if ("User".equals(message.optString("sender_role"))) {
                question = value(message,"message_text");
            } else if (CompanionReply.needsLibrary(question,message)) {
                // Only retry the lookup if necessary. Sending a second POST would duplicate the message.
                a.run(() -> a.repository.list("/library", a.token), result -> {
                    if (!result.offline) sheets = result.items;
                    render();
                }, error -> render());
                return;
            }
        }
        render();
    }

    void render() { render(false); }

    private void render(boolean keepPosition) {
        JSONObject current = currentThread();
        LinearLayout messages = root.findViewById(R.id.messages);
        int previousY = a.scroll.getScrollY();
        if (current == null || messages == null) {
            Runnable back = current == null ? portal::home : this::list;
            start(back, s(R.string.chat));
            portal.tabs(-1);
            note(tr("Aucun diagnostic ni posologie.","لا تشخيص ولا تحديد للجرعات."));
        }
        if (current == null) {
            a.add(root,R.layout.chat_greeting);
            a.go(s(R.string.new_chat), () -> call("/chat", json()));
            for (JSONObject row : threads) {
                LinearLayout panel = a.panel();
                a.title(panel, first(row.optString("started_at"),16).replace('T',' '), R.dimen.body);
                List<JSONObject> preview = rows(row.optJSONArray("messages"));
                a.text(panel, preview.isEmpty() ? s(R.string.new_chat) : first(value(preview.get(0),"message_text"),60));
                panel.setOnClickListener(v -> { id = row.optString("session_id"); resolveSheets(); });
            }
            return;
        }
        // Keep the composer and its focus when a reply arrives.
        if (messages == null) {
            View view = a.add(root, R.layout.chat);
            messages = view.findViewById(R.id.messages);
            EditText input = view.findViewById(R.id.draft);
            Button send = view.findViewById(R.id.send);
            a.button(send, true, () -> call("/chat/" + id + "/messages", json("message_text", draft.trim())));
            send.setEnabled(!draft.trim().isEmpty());
            a.watch(input, () -> {
                draft = input.getText().toString();
                send.setEnabled(!draft.trim().isEmpty());
            });
        } else {
            messages.removeAllViews();
        }
        EditText input = root.findViewById(R.id.draft);
        if (!input.getText().toString().equals(draft)) input.setText(draft);
        List<JSONObject> history = rows(current.optJSONArray("messages"));
        String question = "";
        View lastReply = null;
        for (JSONObject message : history) {
            boolean user = "User".equals(message.optString("sender_role"));
            if (user) question = value(message,"message_text");
            int index = messages.getChildCount();
            bubble(messages,message,question);
            if (!user) lastReply = messages.getChildAt(index);
        }
        if (history.isEmpty()) return;
        // Wait for the new bubbles to have real bounds. Keep long answers readable from the start.
        View last = lastReply != null ? lastReply : messages.getChildAt(messages.getChildCount() - 1);
        OneShotPreDrawListener.add(last, () -> {
            int bottom = root.getHeight() - a.scroll.getHeight();
            android.graphics.Rect bounds = new android.graphics.Rect();
            last.getDrawingRect(bounds);
            root.offsetDescendantRectToMyCoords(last, bounds);
            a.scroll.scrollTo(0, keepPosition ? previousY : Math.min(bottom, bounds.top));
        });
    }

    void bubble(LinearLayout thread, JSONObject message, String question) {
        boolean user = "User".equals(message.optString("sender_role"));
        CompanionReply reply = user ? null : CompanionReply.resolve(question,message,sheets);
        boolean distress = message.optBoolean("distress_flag");
        LinearLayout box = a.add(thread, R.layout.panel);
        box.setBackground(a.round(user ? a.accent : distress ? 0xffffeddc : Color.WHITE, 18));
        LinearLayout.LayoutParams params = (LinearLayout.LayoutParams) box.getLayoutParams();
        if (user) params.setMarginStart(a.dp(32)); else params.setMarginEnd(a.dp(32));
        String messageText = user ? value(message, "message_text") : reply.text;
        if (!user && reply.demo) a.text(box,s(R.string.fiction)).setTextColor(a.accent);
        if (!messageText.isEmpty()) {
            TextView body = a.text(box,messageText);
            if (user) body.setTextColor(Color.WHITE);
            body.setTextIsSelectable(true);
        }
        if (user) return;
        if (distress || (messageText.isEmpty() && reply.destination == CompanionReply.Destination.NONE)) {
            if (distress && !messageText.contains("urgences")) a.text(box,tr("Si vous êtes en danger immédiat, contactez les urgences locales ou demandez à une personne de confiance de rester avec vous.",
                    "إذا كنت في خطر فوري فاتصلي بالطوارئ المحلية أو اطلبي من شخص موثوق البقاء معك."));
            if (messageText.isEmpty()) a.text(box,s(R.string.orientation));
            a.action(box,s(R.string.directory),false,() -> portal.findService("Psychological",this::render));
        } else {
            showSource(box,reply,question);
        }
        rating(thread,message);
    }

    void showSource(LinearLayout box, CompanionReply reply, String question) {
        switch (reply.destination) {
            case PROFILE:
                if (CompanionReply.asks(question,"langue","اللغة")) {
                    a.text(box,tr("Sur l’accueil, touchez le bouton de langue en haut à droite.",
                            "من الصفحة الرئيسية اضغطي زر اللغة في الأعلى."));
                    a.action(box,tr("Changer la langue","تغيير اللغة"),false,portal.patient::language);
                } else {
                    a.text(box,tr("Ouvrez « Mon profil » puis « Modifier mon profil ».",
                            "افتحي ملفي الشخصي ثم تعديل الملف."));
                    a.action(box,s(R.string.profile_title),false,portal::profile);
                }
                return;
            case HEALTH:
                a.text(box,CompanionReply.asks(question,"anciens","historique")
                        ? tr("Mon espace santé → Historique : retrouvez vos anciens bilans.","مساحتي الصحية ← السجل لمراجعة تقييماتك السابقة.")
                        : tr("Mon espace santé → Ajouter un bilan : enregistrez vos effets secondaires et parlez-en à votre équipe soignante.",
                             "مساحتي الصحية ← إضافة تقييم لتسجيل الآثار الجانبية ومناقشتها مع فريقك الطبي."));
                a.action(box,s(R.string.space),false,portal::healthSpace);
                return;
            case PRIVACY:
                int step = CompanionReply.asks(question,"exporter") ? R.string.export_data
                        : CompanionReply.asks(question,"supprimer","حذف") ? R.string.delete_account : R.string.consents_title;
                a.text(box,s(R.string.privacy) + " → " + s(step));
                a.action(box,s(R.string.privacy),false,portal::dataSettings);
                return;
            case CARE:
                a.text(box,tr("Pour un diagnostic ou une décision sur votre traitement, contactez votre équipe soignante.",
                        "للتشخيص أو اتخاذ قرار بشأن علاجك تواصلي مع فريقك الطبي."));
                a.action(box,s(R.string.directory),false,portal::directory);
                return;
            case DIRECTORY:
                String category = CompanionReply.serviceCategory(question);
                String service = label(category,Browse.TYPES,R.array.public_categories);
                a.text(box,tr("Annuaire → « " + service + " ». Filtrez ensuite par gouvernorat.",
                        "الدليل ← " + service + ". اختاري الولاية."));
                a.action(box,s(R.string.directory),true,() -> portal.findService(category,this::render));
                return;
            case LIBRARY:
                if (CompanionReply.asks(question,"fatiguee","fatigue","epuisement","nausees","nausee","متعبة","الغثيان")) {
                    a.text(box,tr("Vous pouvez noter cet effet dans votre bilan et en parler à votre équipe soignante.",
                            "يمكنك تسجيل هذا الأثر في تقييمك ومناقشته مع فريقك الطبي."));
                    a.action(box,s(R.string.space),false,portal::healthSpace);
                }
                if (CompanionReply.asks(question,"douleur","douleurs","الالم"))
                    a.text(box,tr("Je ne peux pas déterminer la cause de vos douleurs. Contactez votre équipe soignante.",
                            "لا أستطيع تحديد سبب الألم. تواصلي مع فريقك الطبي."));
                if (CompanionReply.asks(question,"enfants","grossesse","enceinte","fertilite","الخصوبة","الحمل")) {
                    a.text(box,tr("Discutez de votre situation avec un spécialiste de la fertilité.",
                            "ناقشي وضعك مع مختص في الخصوبة."));
                    a.action(box,tr("Annuaire · Fertilité","الدليل · الخصوبة"),false,
                            () -> portal.findService("Fertility",this::render));
                }
                if (CompanionReply.asks(question,"cheveux","alopecie","الشعر"))
                    a.action(box,tr("Prothèses et perruques","الأطراف الاصطناعية والشعر المستعار"),false,
                            () -> portal.findService("Prosthetics and wigs",this::render));
                if (reply.contentId.isEmpty()) {
                    String topic = CompanionReply.lookup(question);
                    if (topic.isEmpty()) a.text(box,s(R.string.fallback));
                    else {
                        a.text(box,tr("Aucune fiche validée trouvée sur ce sujet. Pour une information adaptée à votre situation, consultez votre équipe soignante.",
                                "لم أجد بطاقة معتمدة حول الموضوع. استشيري فريقك الطبي للحصول على معلومات تناسب حالتك."));
                        a.action(box,s(R.string.library),false,() -> portal.browseSheets(topic,this::render));
                    }
                    a.action(box,s(R.string.directory),false,portal::directory);
                    return;
                }
                TextView source = a.text(box,s(R.string.source) + " · " + (reply.reference.isEmpty()
                        ? tr("Consulter la référence dans la fiche","راجعي المرجع في البطاقة") : reply.reference));
                source.setTextIsSelectable(true);
                source.setTextColor(a.accent);
                a.action(box, tr("Ouvrir la fiche","افتحي البطاقة"), false,
                        () -> portal.sheet(reply.contentId, this::render));
                return;
            case NONE:
                a.action(box,s(R.string.directory),false,portal::directory);
        }
    }

    void rating(LinearLayout thread, JSONObject message) {
        a.text(thread, s(R.string.rate));
        LinearLayout stars = a.line(thread);
        int score = message.optInt("user_feedback");
        for (int i = 1; i <= 5; i++) {
            int n = i;
            ImageButton star = a.add(stars,R.layout.rating_star);
            star.setImageResource(n <= score ? R.drawable.star_full : R.drawable.star_outline);
            star.setContentDescription(tr("Note " + n + " sur 5","تقييم " + n + " من 5"));
            star.setSelected(n == score);
            star.setOnClickListener(v -> call("/chat/" + id + "/rating",
                    json("message_id",message.optString("message_id"),"user_feedback",n)));
        }
    }
}
