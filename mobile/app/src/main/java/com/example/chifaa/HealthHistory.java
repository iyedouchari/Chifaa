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

final class HealthHistory extends Screen {
    static final class Entry {
        final String date;
        final List<String> labels;
        final Integer ordinal;
        Entry(String date, List<String> labels, Integer ordinal) {
            this.date = date;
            this.labels = labels;
            this.ordinal = ordinal;
        }
        Integer count() { return labels == null ? null : labels.size(); }
        String title() { return date(date) + (ordinal == null ? "" : " · Bilan " + ordinal); }
        String total() {
            if (labels == null) return "Nombre indisponible";
            return labels.size() + (labels.size() > 1 ? " effets" : " effet");
        }
        String summary() {
            if (labels == null) return "Données sur les effets indisponibles.";
            return labels.isEmpty() ? "Aucun effet enregistré (sélection vide)." : String.join(" · ",labels);
        }
    }

    static List<Entry> entries(JSONArray history, Map<String,String> catalogue) {
        List<JSONObject> items = rows(history);
        items.sort(Comparator.comparing(row -> row.optString("date")));
        Map<String,Integer> totals = new HashMap<>(), seen = new HashMap<>();
        for (JSONObject item : items) totals.merge(item.optString("date"),1,Integer::sum);
        List<Entry> result = new ArrayList<>();
        for (JSONObject item : items) {
            String day = item.optString("date");
            int n = seen.merge(day,1,Integer::sum);
            JSONArray effects = item.optJSONArray("effects");
            List<String> names = null;
            if (effects != null) {
                names = new ArrayList<>();
                for (int i = 0; i < effects.length(); i++) {
                    Object raw = effects.opt(i);
                    if (!(raw instanceof String) || ((String)raw).trim().isEmpty()) { names = null; break; }
                    String code = (String)raw;
                    names.add(catalogue.getOrDefault(code,"Libellé indisponible (code " + code + ")"));
                }
            }
            result.add(new Entry(day, names, totals.get(day) > 1 ? n : null));
        }
        return result;
    }

    HealthHistory(MainActivity a) { super(a); }

    void show(JSONArray history, Map<String,String> labels) {
        if (history == null) { a.text("Historique indisponible."); return; }
        List<Entry> items = entries(history, labels);
        if (items.isEmpty()) { a.text(s(R.string.empty_history)); return; }
        LinearLayout chart = surface(root);
        caption(chart,s(R.string.chart),true);
        HorizontalScrollView scroll = new HorizontalScrollView(a.local);
        scroll.setHorizontalScrollBarEnabled(true);
        scroll.setScrollBarSize(a.px(R.dimen.scroll_indicator));
        scroll.setFillViewport(true);
        chart.addView(scroll,-1,-2);
        LinearLayout graph = new ScrollRow(a.local);
        scroll.addView(graph,-2,-2);
        graph.setGravity(Gravity.BOTTOM);
        graph.setPadding(0,a.px(R.dimen.icon_gap),0,a.px(R.dimen.control_gap));
        Paint measure = new Paint(Paint.ANTI_ALIAS_FLAG);
        measure.setTextSize(a.px(R.dimen.chart_label));
        boolean numbered = items.stream().anyMatch(item -> item.ordinal != null);
        int column = Math.max(a.px(R.dimen.chart_column),
                (int) Math.ceil(measure.measureText(numbered ? "Bilan 00" : "00/00")) + a.px(R.dimen.icon_gap));
        int max = 0;
        for (Entry item : items) if (item.count() != null) max = Math.max(max, item.count());
        for (Entry item : items) {
            LinearLayout bar = a.line(graph);
            bar.setOrientation(LinearLayout.VERTICAL);
            bar.setGravity(Gravity.CENTER_HORIZONTAL);
            bar.setMinimumWidth(column);
            Integer count = item.count();
            caption(bar,count == null ? "N/D" : count.toString(),true).setGravity(Gravity.CENTER);
            View color = new View(a.local);
            color.setBackground(a.round(count == null ? Color.GRAY : a.accent,8));
            int height = a.px(R.dimen.chart_baseline);
            if (count != null) height += a.px(R.dimen.chart_height) * count / Math.max(1,max);
            bar.addView(color,a.px(R.dimen.chart_bar),height);
            TextView day = caption(bar,first(date(item.date),5),false);
            a.font(day, R.dimen.chart_label);
            day.setGravity(Gravity.CENTER);
            if (numbered) {
                TextView order = caption(bar,item.ordinal == null ? "" : "Bilan " + item.ordinal,false);
                a.font(order, R.dimen.chart_label);
                order.setGravity(Gravity.CENTER);
            }
            bar.setContentDescription(item.title() + ", " + item.total());
            bar.setOnClickListener(v -> showDetails(item));
        }
        if (items.stream().anyMatch(i -> i.labels == null)) caption(chart,"N/D = données indisponibles",false);
        Collections.reverse(items);
        for (Entry entry : items) {
            LinearLayout body = iconCard(root,R.drawable.ic_heart);
            String prefix = entry == items.get(0) ? tr("Dernier bilan · ","آخر تقييم · ") : tr("Bilan du ","تقييم ");
            caption(body,prefix + entry.title(),true);
            caption(body,entry.summary(),false);
            View card = (View) body.getParent();
            card.setOnClickListener(v -> showDetails(entry));
        }
    }

    void showDetails(Entry entry) {
        new AlertDialog.Builder(a).setTitle(tr("Détail du bilan","تفاصيل التقييم"))
                .setMessage(entry.title() + "\n" + entry.total() + "\n" + entry.summary())
                .setPositiveButton(android.R.string.ok,null).show();
    }
}
