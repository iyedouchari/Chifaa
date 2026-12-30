package com.example.chifaa;

import android.app.*;
import android.content.*;
import android.graphics.*;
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

abstract class Screen {
    final MainActivity a;
    final LinearLayout root;
    final String[] regions = {"TN-11","TN-12","TN-13","TN-14","TN-21","TN-22","TN-23","TN-31",
            "TN-32","TN-33","TN-34","TN-41","TN-42","TN-43","TN-51","TN-52","TN-53","TN-61",
            "TN-71","TN-72","TN-73","TN-81","TN-82","TN-83"};
    final String[] languages = {"Darija","French","MSA","Mixed"};

    Screen(MainActivity activity) {
        a = activity;
        root = a.content;
    }

    String s(int id, Object... args) { return a.s(id, args); }
    String tr(String fr, String ar) { return a.ar ? ar : fr; }
    String[] array(int resource) { return a.array(resource); }
    String label(String code, String[] keys, int resource) {
        int i = Arrays.asList(keys).indexOf(code);
        String[] values = array(resource);
        return i < 0 || i >= values.length ? code : values[i];
    }

    JSONObject get(String path) throws Exception { return a.api.request(path, "GET", null, a.token); }
    JSONObject post(String path, JSONObject body) throws Exception { return a.api.request(path, "POST", body, a.token); }
    JSONObject put(String path, JSONObject body) throws Exception { return a.api.request(path, "PUT", body, a.token); }

    void start(Runnable back, String title) {
        a.page(back);
        if (back != null) a.back(back);
        if (!title.isEmpty()) a.heading(title);
    }

    static final int PINK = 0xfffbe0ea, MUTED = 0xff755e69;

    void section(Runnable back, String title) {
        a.page(back);
        Button up = a.link((a.ar ? "→ " : "← ") + s(R.string.back), back);
        up.setContentDescription(s(R.string.back));
        up.setBackgroundResource(android.R.color.transparent);
        a.font(up, R.dimen.secondary);
        up.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        up.setPadding(0,0,0,0);
        up.setMinimumWidth(0);
        up.setMinHeight(a.px(R.dimen.touch_min));
        up.setMinimumHeight(a.px(R.dimen.touch_min));
        up.setLayoutParams(new LinearLayout.LayoutParams(-2,-2));
        TextView heading = a.title(root,title, R.dimen.page_title);
        heading.setLayoutParams(new LinearLayout.LayoutParams(-1,-2));
        heading.setPadding(0,a.px(R.dimen.control_gap),0,a.px(R.dimen.section_gap));
    }

    LinearLayout chips(ViewGroup parent) {
        HorizontalScrollView strip = new HorizontalScrollView(a.local);
        strip.setHorizontalScrollBarEnabled(true);
        strip.setScrollBarSize(a.px(R.dimen.scroll_indicator));
        strip.setScrollBarStyle(View.SCROLLBARS_OUTSIDE_INSET);
        strip.setPadding(0,0,0,a.px(R.dimen.small_gap));
        parent.addView(strip, -1, -2);
        LinearLayout row = new ScrollRow(a.local);
        strip.addView(row,-2,-2);
        return row;
    }

    // Distribute spare width between complete items so the next label starts off-screen.
    static final class ScrollRow extends LinearLayout {
        ScrollRow(Context context) {
            super(context);
            setGravity(Gravity.CENTER_VERTICAL);
            setBaselineAligned(false);
        }

        @Override protected void onMeasure(int widthSpec, int heightSpec) {
            int viewport = MeasureSpec.getSize(widthSpec);
            if (viewport == 0) {
                super.onMeasure(widthSpec, heightSpec);
                return;
            }
            int start = 0;
            int used = 0;
            for (int i = 0; i < getChildCount(); i++) {
                View child = getChildAt(i);
                LayoutParams lp = (LayoutParams) child.getLayoutParams();
                lp.width = LayoutParams.WRAP_CONTENT;
                int gap = lp.getMarginEnd();
                int limit = Math.max(0, viewport - gap);
                child.measure(MeasureSpec.makeMeasureSpec(limit, MeasureSpec.AT_MOST), heightSpec);
                int width = child.getMeasuredWidth();
                if (i > start && used + width + gap > viewport) {
                    int spare = viewport - used;
                    for (int j = start; j < i; j++) {
                        int extra = spare / (i-j);
                        getChildAt(j).getLayoutParams().width += extra;
                        spare -= extra;
                    }
                    used = 0;
                    start = i;
                }
                lp.width = width;
                used += width + gap;
            }
            super.onMeasure(widthSpec, heightSpec);
        }
    }

    void chip(LinearLayout row, String name, boolean selected, Runnable click) {
        Button b = a.action(row,name,selected,click);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2,-2);
        lp.setMarginEnd(a.px(R.dimen.control_gap));
        b.setLayoutParams(lp);
        b.setBackground(a.round(selected ? a.accent : PINK, 24));
        b.setTextColor(selected ? Color.WHITE : a.accent);
        a.font(b, R.dimen.secondary);
        b.setTypeface(selected ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setMinHeight(a.px(R.dimen.touch_min));
        b.setMinimumHeight(a.px(R.dimen.touch_min));
        int horizontal = a.px(R.dimen.control_padding);
        int vertical = a.px(R.dimen.control_gap);
        b.setPadding(horizontal,vertical,horizontal,vertical);
        b.setSelected(selected);
        if (selected) b.post(() -> {
            HorizontalScrollView strip = (HorizontalScrollView) row.getParent();
            int start = a.ar ? b.getRight() - strip.getWidth() : b.getLeft();
            strip.scrollTo(start,0);
        });
    }

    LinearLayout surface(ViewGroup parent) {
        LinearLayout box = a.add(parent, R.layout.panel);
        box.setLayoutTransition(null);
        LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) box.getLayoutParams();
        lp.topMargin = a.px(R.dimen.card_gap);
        lp.bottomMargin = 0;
        return box;
    }

    LinearLayout iconCard(ViewGroup parent, int icon) {
        LinearLayout card = surface(parent);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.TOP);
        ImageView badge = new ImageView(a.local);
        badge.setImageResource(icon);
        badge.setColorFilter(a.accent);
        badge.setBackground(a.round(PINK,12));
        int inset = a.px(R.dimen.icon_padding);
        badge.setPadding(inset,inset,inset,inset);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(a.px(R.dimen.icon_size),a.px(R.dimen.icon_size));
        lp.setMarginEnd(a.px(R.dimen.icon_gap));
        card.addView(badge,lp);
        LinearLayout body = a.line(card);
        body.setOrientation(LinearLayout.VERTICAL);
        return body;
    }

    TextView caption(ViewGroup parent, String value, boolean bold) {
        TextView text = bold ? a.title(parent,value, R.dimen.card_title) : a.text(parent,value);
        text.setLayoutParams(new LinearLayout.LayoutParams(-1,-2));
        text.setLineSpacing(a.px(R.dimen.body_leading),1);
        if (!bold) {
            a.font(text, R.dimen.secondary);
            text.setTextColor(MUTED);
            text.setPadding(0,a.px(R.dimen.small_gap),0,0);
        }
        return text;
    }

    void note(String message) {
        LinearLayout panel = a.panel();
        panel.setBackground(a.round(MainActivity.BLUSH, 18));
        a.text(panel, message).setTextColor(0xff49192c);
    }

    void detail(ViewGroup group, String key, String value) {
        a.text(group, key).setTextColor(0xff785f6a);
        a.title(group, value.isEmpty() ? "?" : value, R.dimen.body);
    }

    static String input(EditText field) { return field.getText().toString().trim(); }
}
