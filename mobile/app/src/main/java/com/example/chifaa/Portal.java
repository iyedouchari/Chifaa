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
    void browseSheets(Runnable back) { library.open("", back); }
    void healthSpace() { space.load(); }
    void dataSettings() { privacy.open(); }
    void findService(String category, Runnable back) { directory.open("", category, back); }
    void directory() { directory.open(); }
    private static final class QuizQuestion {
        final String question;
        final String[] options;
        final int correctIndex;

        QuizQuestion(String question, String[] options, int correctIndex) {
            this.question = question;
            this.options = options;
            this.correctIndex = correctIndex;
        }
    }

    private QuizQuestion[] quizQuestions() {
        return new QuizQuestion[]{
            new QuizQuestion(
                "Qu'est-ce que le cancer du sein ?",
                new String[]{
                    "Une infection du tissu mammaire",
                    "Une multiplication incontrôlée de cellules anormales dans le sein",
                    "Une maladie qui touche uniquement les femmes âgées",
                    "Une inflammation temporaire du sein"
                },
                1
            ),
            new QuizQuestion(
                "Quel est l'un des signes les plus fréquents du cancer du sein ?",
                new String[]{
                    "Une douleur à la tête",
                    "Une boule ou une masse dans le sein",
                    "Une douleur au genou",
                    "Une perte de vision"
                },
                1
            ),
            new QuizQuestion(
                "Une boule découverte dans le sein signifie-t-elle toujours qu'il s'agit d'un cancer ?",
                new String[]{
                    "Oui, dans tous les cas",
                    "Non, aucune boule ne peut être cancéreuse",
                    "Oui, si elle est indolore",
                    "Non, la plupart des masses mammaires sont bénignes"
                },
                3
            ),
            new QuizQuestion(
                "Quel changement de la peau du sein peut être un signe d'alerte ?",
                new String[]{
                    "Une peau qui ressemble à une peau d'orange",
                    "Une peau légèrement bronzée",
                    "Une peau plus sèche en hiver",
                    "Une peau qui transpire"
                },
                0
            ),
            new QuizQuestion(
                "Les hommes peuvent-ils développer un cancer du sein ?",
                new String[]{
                    "Non, jamais",
                    "Oui, mais c'est rare",
                    "Oui, aussi fréquemment que les femmes",
                    "Seulement avant l'âge de 20 ans"
                },
                1
            ),
            new QuizQuestion(
                "Quel examen est principalement utilisé pour le dépistage du cancer du sein ?",
                new String[]{
                    "La radiographie pulmonaire",
                    "La mammographie",
                    "L'électrocardiogramme",
                    "L'analyse d'urine"
                },
                1
            ),
            new QuizQuestion(
                "Quel est l'objectif principal du dépistage du cancer du sein ?",
                new String[]{
                    "Détecter la maladie à un stade précoce, avant l'apparition des symptômes",
                    "Éviter toutes les maladies mammaires",
                    "Remplacer les consultations médicales",
                    "Déterminer le groupe sanguin"
                },
                0
            ),
            new QuizQuestion(
                "Lequel de ces facteurs peut augmenter le risque de cancer du sein ?",
                new String[]{
                    "La consommation d'alcool",
                    "La consommation d'eau",
                    "La lecture quotidienne",
                    "Le port de vêtements amples"
                },
                0
            ),
            new QuizQuestion(
                "Comment évolue généralement le risque de cancer du sein avec l'âge ?",
                new String[]{
                    "Il diminue toujours avec l'âge",
                    "Il augmente généralement avec l'âge",
                    "Il reste identique toute la vie",
                    "Il disparaît après 50 ans"
                },
                1
            ),
            new QuizQuestion(
                "Les antécédents familiaux de cancer du sein peuvent-ils influencer le risque ?",
                new String[]{
                    "Non, ils n'ont aucune influence",
                    "Oui, ils peuvent augmenter le risque",
                    "Seulement chez les hommes",
                    "Uniquement chez les personnes de moins de 20 ans"
                },
                1
            ),
            new QuizQuestion(
                "Les mutations des gènes BRCA1 et BRCA2 peuvent-elles augmenter le risque de cancer du sein ?",
                new String[]{
                    "Non, ces gènes n'ont aucun rapport avec le cancer",
                    "Oui, certaines mutations augmentent considérablement le risque",
                    "Elles provoquent uniquement des maladies cardiaques",
                    "Elles empêchent le développement des cellules cancéreuses"
                },
                1
            ),
            new QuizQuestion(
                "Un écoulement inhabituel du mamelon, surtout s'il est sanglant, doit-il être examiné ?",
                new String[]{
                    "Non, c'est toujours normal",
                    "Oui, il nécessite une évaluation médicale",
                    "Seulement s'il provoque une douleur",
                    "Uniquement après 70 ans"
                },
                1
            ),
            new QuizQuestion(
                "Quelle est la différence entre le dépistage et le diagnostic ?",
                new String[]{
                    "Il n'y a aucune différence",
                    "Le dépistage recherche une maladie chez une personne sans symptômes, tandis que le diagnostic cherche à confirmer une suspicion",
                    "Le diagnostic est réalisé uniquement à domicile",
                    "Le dépistage confirme toujours la présence d'un cancer"
                },
                1
            ),
            new QuizQuestion(
                "À quoi sert une biopsie mammaire ?",
                new String[]{
                    "À mesurer la tension artérielle",
                    "À prélever un échantillon de tissu pour l'analyser",
                    "À éliminer directement toutes les cellules cancéreuses",
                    "À mesurer la taille du sein"
                },
                1
            ),
            new QuizQuestion(
                "Que signifie le terme « métastase » ?",
                new String[]{
                    "Une disparition spontanée du cancer",
                    "Une propagation des cellules cancéreuses vers d'autres parties du corps",
                    "Une infection bactérienne",
                    "Une réaction allergique"
                },
                1
            ),
            new QuizQuestion(
                "Quel est le principe de la radiothérapie ?",
                new String[]{
                    "Utiliser des rayonnements pour détruire les cellules cancéreuses",
                    "Utiliser uniquement des antibiotiques",
                    "Remplacer le sang du patient",
                    "Renforcer les muscles du sein"
                },
                0
            ),
            new QuizQuestion(
                "Quel est l'objectif principal de la chimiothérapie ?",
                new String[]{
                    "Détruire ou ralentir la multiplication des cellules cancéreuses à l'aide de médicaments",
                    "Traiter uniquement les infections",
                    "Améliorer la vision",
                    "Remplacer la mammographie"
                },
                0
            ),
            new QuizQuestion(
                "L'activité physique régulière peut-elle contribuer à réduire le risque de cancer du sein ?",
                new String[]{
                    "Non, elle n'a aucun effet",
                    "Oui, elle peut contribuer à réduire le risque",
                    "Oui, elle garantit une protection totale",
                    "Seulement chez les adolescentes"
                },
                1
            ),
            new QuizQuestion(
                "Pourquoi est-il important de connaître l'apparence habituelle de ses seins ?",
                new String[]{
                    "Pour reconnaître plus facilement tout changement inhabituel",
                    "Pour éviter les consultations médicales",
                    "Pour remplacer les examens de dépistage",
                    "Pour déterminer son âge biologique"
                },
                0
            ),
            new QuizQuestion(
                "Que faut-il faire lorsqu'on découvre une nouvelle boule dans le sein, même sans douleur ?",
                new String[]{
                    "Attendre plusieurs mois sans rien faire",
                    "Masser fortement la zone concernée",
                    "Prendre uniquement des vitamines",
                    "Consulter un professionnel de santé"
                },
                3
            ),
            new QuizQuestion(
                "Quelle partie du sein est principalement constituée de lobules et de canaux qui produisent et transportent le lait ?",
                new String[]{
                    "Le tissu mammaire glandulaire",
                    "Les côtes",
                    "Les muscles du bras",
                    "La peau du ventre"
                },
                0
            ),
            new QuizQuestion(
                "Quel est le type de cancer du sein le plus fréquent ?",
                new String[]{
                    "Le carcinome canalaire",
                    "Le cancer des os",
                    "Le cancer du cerveau",
                    "Le cancer de la peau"
                },
                0
            ),
            new QuizQuestion(
                "Le cancer du sein peut-il se développer sans provoquer de douleur ?",
                new String[]{
                    "Non, il provoque toujours une douleur intense",
                    "Oui, il peut être indolore, surtout au début",
                    "Seulement chez les femmes âgées",
                    "Uniquement pendant la grossesse"
                },
                1
            ),
            new QuizQuestion(
                "À quel âge le dépistage du cancer du sein est-il généralement proposé tous les deux ans dans le programme organisé en France aux femmes à risque moyen ?",
                new String[]{
                    "Entre 20 et 25 ans",
                    "Entre 30 et 35 ans",
                    "Entre 50 et 74 ans",
                    "Après 80 ans uniquement"
                },
                2
            ),
            new QuizQuestion(
                "Quel comportement contribue à réduire le risque de cancer du sein ?",
                new String[]{
                    "Limiter la consommation d'alcool",
                    "Augmenter la consommation de tabac",
                    "Éviter toute activité physique",
                    "Consommer régulièrement des boissons sucrées"
                },
                0
            ),
            new QuizQuestion(
                "Le port d'un soutien-gorge à armatures provoque-t-il le cancer du sein ?",
                new String[]{
                    "Oui, systématiquement",
                    "Oui, après plusieurs années",
                    "Non, aucune preuve scientifique fiable ne démontre ce lien",
                    "Seulement chez les femmes de plus de 40 ans"
                },
                2
            ),
            new QuizQuestion(
                "Une mammographie normale signifie-t-elle qu'une femme ne développera jamais de cancer du sein ?",
                new String[]{
                    "Oui, elle garantit une protection permanente",
                    "Non, elle ne garantit pas l'absence future de cancer",
                    "Oui, pendant au moins 20 ans",
                    "Non, car la mammographie ne sert jamais au dépistage"
                },
                1
            ),
            new QuizQuestion(
                "Pourquoi peut-on réaliser une échographie mammaire ?",
                new String[]{
                    "Pour examiner plus précisément certaines anomalies du sein",
                    "Pour mesurer la température du corps",
                    "Pour remplacer systématiquement la biopsie",
                    "Pour examiner les poumons"
                },
                0
            ),
            new QuizQuestion(
                "Quel est le rôle de l'analyse anatomopathologique après une biopsie ?",
                new String[]{
                    "Identifier la nature des cellules prélevées et rechercher la présence éventuelle de cellules cancéreuses",
                    "Mesurer le taux de sucre dans le sang",
                    "Déterminer la taille des os",
                    "Mesurer la pression artérielle"
                },
                0
            ),
            new QuizQuestion(
                "Pourquoi les médecins recherchent-ils les récepteurs hormonaux dans certaines tumeurs du sein ?",
                new String[]{
                    "Pour savoir si la tumeur peut répondre à un traitement hormonal",
                    "Pour déterminer la couleur des yeux",
                    "Pour mesurer la température de la tumeur",
                    "Pour connaître le groupe sanguin"
                },
                0
            ),
            new QuizQuestion(
                "Quel est le rôle de la chirurgie dans le traitement du cancer du sein ?",
                new String[]{
                    "Empêcher définitivement toute autre maladie",
                    "Traiter uniquement les douleurs musculaires",
                    "Remplacer tous les autres traitements dans chaque cas",
                    "Retirer la tumeur ou une partie du sein, selon la situation"
                },
                3
            ),
            new QuizQuestion(
                "Qu'est-ce qu'une mastectomie ?",
                new String[]{
                    "Une opération visant à retirer une partie ou la totalité du sein",
                    "Un examen radiologique du cœur",
                    "Une analyse de sang",
                    "Une séance de chimiothérapie"
                },
                0
            ),
            new QuizQuestion(
                "Toutes les patientes atteintes d'un cancer du sein ont-elles besoin de chimiothérapie ?",
                new String[]{
                    "Oui, sans exception",
                    "Non, le traitement dépend du type et du stade du cancer, ainsi que d'autres caractéristiques",
                    "Oui, uniquement après une chirurgie",
                    "Non, la chimiothérapie n'est jamais utilisée"
                },
                1
            ),
            new QuizQuestion(
                "Quel est l'objectif de l'hormonothérapie dans certains cancers du sein ?",
                new String[]{
                    "Bloquer l'action ou la production de certaines hormones qui favorisent la croissance tumorale",
                    "Augmenter systématiquement la production d'œstrogènes",
                    "Remplacer la chirurgie dans tous les cas",
                    "Traiter les infections bactériennes"
                },
                0
            ),
            new QuizQuestion(
                "Pourquoi certaines patientes reçoivent-elles une thérapie ciblée ?",
                new String[]{
                    "Pour agir sur des caractéristiques spécifiques des cellules cancéreuses",
                    "Pour renforcer uniquement les cheveux",
                    "Pour remplacer tous les examens médicaux",
                    "Pour traiter les fractures osseuses"
                },
                0
            ),
            new QuizQuestion(
                "La perte de cheveux est-elle un effet secondaire possible de certains traitements contre le cancer du sein ?",
                new String[]{
                    "Oui, notamment avec certaines chimiothérapies",
                    "Non, aucun traitement ne peut provoquer cela",
                    "Oui, mais uniquement après une radiographie",
                    "Non, elle est toujours liée à l'âge"
                },
                0
            ),
            new QuizQuestion(
                "Pourquoi le suivi médical reste-t-il important après le traitement du cancer du sein ?",
                new String[]{
                    "Pour surveiller la santé de la patiente, détecter une éventuelle récidive et gérer les effets à long terme",
                    "Pour éviter toute activité physique",
                    "Pour supprimer le besoin de consulter un médecin à l'avenir",
                    "Pour garantir qu'aucune autre maladie ne se développera"
                },
                0
            ),
            new QuizQuestion(
                "Quel rôle peut jouer le soutien psychologique chez une personne atteinte d'un cancer du sein ?",
                new String[]{
                    "Il peut aider à gérer les émotions, le stress et les difficultés liées à la maladie",
                    "Il remplace tous les traitements médicaux",
                    "Il accélère toujours la disparition de la tumeur",
                    "Il est inutile pendant et après le traitement"
                },
                0
            ),
            new QuizQuestion(
                "Une femme ayant des antécédents familiaux de cancer du sein devrait-elle en parler à son médecin ?",
                new String[]{
                    "Non, cela ne change jamais rien",
                    "Oui, pour évaluer son risque et discuter d'un suivi adapté",
                    "Seulement si elle présente déjà une douleur",
                    "Uniquement après avoir développé un cancer"
                },
                1
            ),
            new QuizQuestion(
                "Quelle affirmation concernant le cancer du sein est correcte ?",
                new String[]{
                    "Le cancer du sein touche uniquement les femmes âgées",
                    "Tous les cancers du sein évoluent de la même manière",
                    "Un diagnostic précoce peut améliorer les chances de traitement et de survie",
                    "Une personne atteinte d'un cancer du sein ne peut jamais guérir"
                },
                2
            )
        };
    }

    void quiz() {
        quizStep(quizQuestions(), 0, 0, 0);
    }

    private void quizStep(QuizQuestion[] questions, int index, int[] counts) {
        quizStep(questions, index, counts[0], counts[1]);
    }

    private void quizStep(QuizQuestion[] questions, int index, int correctCount, int wrongCount) {
        if (index >= questions.length) {
            quizResult(questions, correctCount, wrongCount);
            return;
        }
        QuizQuestion current = questions[index];
        start(this::home, current.question);
        tabs(-1);
        a.text(tr(
                "Question " + (index + 1) + " / " + questions.length,
                "السؤال " + (index + 1) + " / " + questions.length
        ));
        TextView score = a.text(tr(
                "Bonnes réponses : " + correctCount + "  |  Mauvaises réponses : " + wrongCount,
                "صحيحة: " + correctCount + "  |  خاطئة: " + wrongCount
        ));
        TextView result = a.text("");
        boolean isLast = index == questions.length - 1;
        int[] counts = {correctCount, wrongCount};
        boolean[] answered = {false};
        Button next = a.go(
                isLast ? tr("Voir le résultat", "عرض النتيجة") : tr("Question suivante", "السؤال التالي"),
                () -> quizStep(questions, index + 1, counts)
        );
        next.setVisibility(View.GONE);
        String[] options = current.options;
        for (int i = 0; i < options.length; i++) {
            final int choice = i;
            a.link(options[i], () -> {
                if (answered[0]) return;
                answered[0] = true;
                boolean correct = choice == current.correctIndex;
                if (correct) {
                    counts[0]++;
                    result.setText(tr("Bravo !", "إجابة صحيحة!"));
                } else {
                    counts[1]++;
                    result.setText(tr(
                            "Incorrect. Bonne réponse : " + options[current.correctIndex],
                            "إجابة خاطئة. الإجابة الصحيحة: " + options[current.correctIndex]
                    ));
                }
                score.setText(tr(
                        "Bonnes réponses : " + counts[0] + "  |  Mauvaises réponses : " + counts[1],
                        "صحيحة: " + counts[0] + "  |  خاطئة: " + counts[1]
                ));
                next.setVisibility(View.VISIBLE);
            });
        }
        next.bringToFront();
    }

    private void quizResult(QuizQuestion[] questions, int correctCount, int wrongCount) {
        start(this::home, tr("Résultat du quiz", "نتيجة المسابقة"));
        tabs(-1);
        a.text(tr("Bonnes réponses : " + correctCount, "الإجابات الصحيحة: " + correctCount));
        a.text(tr("Mauvaises réponses : " + wrongCount, "الإجابات الخاطئة: " + wrongCount));
        a.text(tr(
                "Score : " + correctCount + " / " + questions.length,
                "النتيجة: " + correctCount + " / " + questions.length
        ));
        a.go(tr("Recommencer", "إعادة المحاولة"), this::quiz);
        Button open = a.link(s(R.string.library), library::open);
        open.setContentDescription(tr("Ouvrir la bibliothèque", "افتحي المكتبة"));
    }
}
