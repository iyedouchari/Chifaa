package com.example.chifaa;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.view.*;
import android.widget.*;
import android.text.*;
import com.example.chifaa.data.*;
import org.json.*;
import java.util.*;
import static com.example.chifaa.data.PatientRepository.rows;
import static com.example.chifaa.Json.*;

final class Portal extends Screen {
    final PatientGraph patient;
    private final Browse library, directory;
    private Chat chat;
    private final Privacy privacy;
    private final HealthSpace space;

    Portal(PatientGraph patient) {
        super(patient.a);
        this.patient = patient;
        library = new Browse(this, true);
        directory = new Browse(this, false);
        chat = new Chat(this);
        privacy = new Privacy(patient);
        space = new HealthSpace(this);
    }

    void tabs(int selected) {
        String[] labels = a.ar ? new String[]{"الرئيسية","صحتي","المكتبة","الدليل","بياناتي"}
                : new String[]{"Accueil","Santé","Fiches","Annuaire","Données"};
        int[] icons = {R.drawable.ic_home, R.drawable.ic_heart, R.drawable.ic_library,
                R.drawable.ic_directory, R.drawable.ic_privacy};
        Runnable[] actions = {this::home, space::load, library::open, directory::open, privacy::open};
        a.tabs.setVisibility(View.VISIBLE);
        a.tabs.setPadding(0,a.dp(1),0,0);
        a.tabs.setBackgroundColor(0xfffbdde6);
        for (int i = 0; i < actions.length; i++) {
            if (i == 1 && !patient.health) continue;
            Button tab = a.action(a.tabs, labels[i], false, actions[i]);
            tab.setLayoutParams(new LinearLayout.LayoutParams(0,-1,1));
            int color = a.accent;
            tab.setBackgroundColor(Color.WHITE);
            tab.setTypeface(i == selected ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            tab.setMinHeight(a.px(R.dimen.nav_height));
            tab.setCompoundDrawablePadding(a.px(R.dimen.nav_gap));
            a.font(tab, R.dimen.nav_label);
            tab.setTextColor(color);
            tab.setLetterSpacing(0);
            tab.setPadding(0, a.px(R.dimen.nav_padding), 0, a.px(R.dimen.nav_padding));
            tab.setSingleLine(false);
            tab.setBreakStrategy(android.text.Layout.BREAK_STRATEGY_SIMPLE);
            tab.setMinimumWidth(0);
            Drawable icon = a.local.getDrawable(icons[i]).mutate();
            icon.setTint(color);
            icon.setBounds(0, 0, a.px(R.dimen.nav_icon), a.px(R.dimen.nav_icon));
            tab.setCompoundDrawables(null, icon, null, null);
            tab.setSelected(i == selected);
        }
    }

    void home() {
        a.page(null, R.dimen.home_side, R.dimen.home_top_gap, R.dimen.home_bottom_gap);
        if (!patient.health) clearHealth();
        tabs(0);
        String name = value(patient.profile, "display_name").trim();
        LinearLayout top = a.add(root, R.layout.home);
        GradientDrawable gradient = sunset();
        gradient.setCornerRadius(a.dp(24));
        top.setBackground(gradient);
        TextView greeting = top.findViewById(R.id.greeting);
        greeting.setText(name.isEmpty() ? s(R.string.home_title) : s(R.string.personal_welcome, name.split(" ")[0]));
        TextView motto = top.findViewById(R.id.motto);
        motto.setText(tr("Un petit pas à la fois. Votre chemin du jour, à votre rythme.",
                "خطوة صغيرة كل مرة. مسارك اليوم، على وتيرتك."));
        Button language = top.findViewById(R.id.locale);
        GradientDrawable border = a.round(Color.TRANSPARENT,24);
        border.setStroke(a.dp(1),0x99ffffff);
        language.setBackground(border);
        language.setOnClickListener(v -> patient.language());
        LinearLayout path = a.add(root, R.layout.journey_path);
        if (patient.health) tile(path,R.drawable.ic_heart, s(R.string.space),
                tr("Noter mon bilan du jour","تسجيل تقييم اليوم"), space::load);
        tile(path,R.drawable.ic_library, s(R.string.library), tr("Une fiche pour moi","بطاقة لي"), library::open);
        tile(path,R.drawable.ic_chat, s(R.string.chat), tr("Une question ?","لديك سؤال؟"), this::chat);
        tile(path,R.drawable.ic_directory, s(R.string.directory), tr("Trouver un soutien","البحث عن دعم"), directory::open);
        View pair = a.add(root, R.layout.home_pair);
        LinearLayout quiz = pair.findViewById(R.id.quiz);
        quiz.setBackground(sunset());
        quiz.setOnClickListener(v -> quiz());
        TextView title = a.title(quiz, tr("Quiz","مسابقة"), R.dimen.card_title);
        title.setTextColor(Color.WHITE);
        Drawable quizIcon = a.local.getDrawable(R.drawable.ic_quiz).mutate();
        quizIcon.setTint(Color.WHITE);
        title.setCompoundDrawablesRelativeWithIntrinsicBounds(quizIcon,null,null,null);
        title.setCompoundDrawablePadding(a.dp(6));
        TextView description = a.text(quiz,tr("Testez vos connaissances","تحدّي اليوم"));
        description.setTextColor(Color.WHITE);
        a.font(description, R.dimen.home_card_text);
        badge(quiz,tr("Jouer","ابدئي"),Color.WHITE);

        LinearLayout account = pair.findViewById(R.id.profile);
        account.setOnClickListener(v -> profile());
        LinearLayout line = a.line(account);
        TextView avatar = avatar(line, name, true);
        avatar.setContentDescription(s(R.string.profile_title));
        avatar.setOnClickListener(v -> profile());
        TextView profile = a.title(line,s(R.string.profile_title), R.dimen.secondary);
        profile.setPaddingRelative(a.dp(6),0,0,0);
        a.weight(profile);
        if (!name.isEmpty()) a.text(account,name);
        badge(account,tr("Voir mon profil","عرض ملفي"),MainActivity.BLUSH);
        int gap = a.px(R.dimen.home_body_gap);
        for (LinearLayout card : new LinearLayout[]{quiz, account}) {
            for (int i = 0; i < card.getChildCount(); i++) {
                LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) card.getChildAt(i).getLayoutParams();
                lp.topMargin = lp.bottomMargin = gap;
            }
        }
    }

    private TextView avatar(LinearLayout parent, String name, boolean compact) {
        name = name.trim();
        int diameter = a.dp(compact ? 40 : 88);
        int ink = compact ? MainActivity.ROSE : Color.WHITE;
        TextView view = a.title(parent, "", compact ? R.dimen.logo_title : R.dimen.profile_initial);
        view.setGravity(Gravity.CENTER);
        view.setTextColor(ink);
        view.setBackground(a.round(compact ? Color.TRANSPARENT : MainActivity.ROSE, 44));
        LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(diameter,diameter);
        size.gravity = Gravity.CENTER;
        view.setLayoutParams(size);
        if (name.isEmpty()) {
            Drawable icon = a.local.getDrawable(R.drawable.ic_profile).mutate();
            icon.setTint(ink);
            int side = a.dp(compact ? 26 : 38);
            int pad = (diameter-side)/2;
            view.setPadding(pad,0,pad,0);
            icon.setBounds(0,0,side,side);
            view.setCompoundDrawablesRelative(icon,null,null,null);
        } else {
            view.setText(name.substring(0,name.offsetByCodePoints(0,1)).toUpperCase(Locale.ROOT));
        }
        return view;
    }

    private GradientDrawable sunset() {
        GradientDrawable shape = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xff82113f,0xffd62969});
        shape.setCornerRadius(a.dp(20));
        return shape;
    }

    private void badge(LinearLayout box, String caption, int color) {
        TextView button = a.title(box,caption, R.dimen.small);
        button.setTextColor(MainActivity.ROSE);
        button.setPadding(0,a.px(R.dimen.control_gap),0,a.px(R.dimen.control_gap));
        button.setMinHeight(a.px(R.dimen.touch_min));
        button.setGravity(Gravity.CENTER);
        button.setBackground(a.round(color,22));
    }

    private void tile(LinearLayout path, int icon, String title, String hint, Runnable click) {
        LinearLayout line = a.add(path,R.layout.home_step);
        ImageView symbol = line.findViewById(R.id.symbol);
        symbol.setImageResource(icon);
        boolean dark = icon == R.drawable.ic_heart;
        symbol.setColorFilter(dark ? Color.WHITE : MainActivity.ROSE);
        GradientDrawable circle = a.round(dark ? MainActivity.ROSE : Color.WHITE,32);
        circle.setStroke(a.dp(2), MainActivity.ROSE);
        symbol.setBackground(circle);
        TextView caption = line.findViewById(R.id.caption);
        TextView subtitle = line.findViewById(R.id.hint);
        caption.setText(title);
        subtitle.setText(hint);
        line.setContentDescription(title);
        line.setOnClickListener(v -> click.run());
    }

    void profile() {
        start(this::home, "");
        JSONObject data = patient.profile;
        String name = value(data, "display_name");
        avatar(root, name, false);
        a.title(root, s(R.string.profile_title), R.dimen.page_title).setGravity(Gravity.CENTER);
        detail(a.panel(), s(R.string.display_name), name);
        detail(a.panel(), s(R.string.age_band), value(data,"age_band"));
        detail(a.panel(), s(R.string.governorate), label(value(data,"governorate"), regions, R.array.governorate_labels));
        detail(a.panel(), tr("Langue de conversation","لغة المحادثة"),
                label(value(data,"preferred_language"), languages, R.array.language_labels));
        a.go(s(R.string.edit_profile), () -> patient.edit(true));
        a.link(s(R.string.logout), a::logout);
    }

    void clearHealth() {
        space.data = space.profile = null;
        chat = new Chat(this);
    }

    void chat() {
        if (patient.health) chat.open();
        else {
            start(this::home, s(R.string.chat));
            tabs(-1);
            note(s(R.string.chat_consent));
            a.go(s(R.string.privacy), privacy::open);
        }
    }

    void sheet(String id, Runnable previous) { library.open(id, previous); }
    void browseSheets(String query, Runnable back) { library.open(query, back); }
    void healthSpace() { space.load(); }
    void dataSettings() { privacy.open(); }
    void findService(String category, Runnable back) { directory.open("", category, back); }
    void directory() { directory.open(); }
    void quiz() {
        start(this::home, tr("Où retrouver les sources d’une fiche ?", "أين تجدين مصادر البطاقات؟"));
        tabs(-1);
        TextView result = a.text("");
        Button open = a.go(s(R.string.library), library::open);
        open.setContentDescription(tr("Ouvrir la bibliothèque","افتحي المكتبة"));
        open.setVisibility(View.GONE);
        for (int id : new int[]{R.string.library, R.string.directory}) {
            a.link(s(id), () -> {
                boolean correct = id == R.string.library;
                result.setText(correct ? tr("Bravo ! La source figure sous le contenu de la fiche.","إجابة صحيحة")
                        : tr("Essayez encore.","حاولي مجددًا"));
                open.setVisibility(correct ? View.VISIBLE : View.GONE);
            });
        }
        open.bringToFront();
    }
}
