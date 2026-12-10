package app.cuaderno.planner;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.text.style.StrikethroughSpan;
import android.text.style.StyleSpan;
import android.widget.RemoteViews;
import android.widget.RemoteViewsService;
import org.json.JSONArray;
import org.json.JSONObject;

/** Lista de tareas del widget (cada fila se puede tocar para marcarla como hecha). */
public class WidgetService extends RemoteViewsService {
    @Override
    public RemoteViewsFactory onGetViewFactory(Intent intent) {
        return new Factory(getApplicationContext());
    }

    static class Factory implements RemoteViewsFactory {
        private final Context ctx;
        private JSONArray items = new JSONArray();

        Factory(Context c) { ctx = c; }

        @Override public void onCreate() { load(); }
        @Override public void onDataSetChanged() { load(); }
        @Override public void onDestroy() {}
        @Override public int getCount() { return items.length(); }
        @Override public RemoteViews getLoadingView() { return null; }
        @Override public int getViewTypeCount() { return 1; }
        @Override public boolean hasStableIds() { return false; }
        @Override public long getItemId(int i) { return i; }

        private void load() {
            items = new JSONArray();
            try {
                android.content.SharedPreferences sp = ctx.getSharedPreferences(TodayWidgetProvider.PREFS, Context.MODE_PRIVATE);
                if (!TodayWidgetProvider.isFresh(sp)) return;
                items = new JSONArray(sp.getString("items", "[]"));
            } catch (Exception e) { items = new JSONArray(); }
        }

        @Override
        public RemoteViews getViewAt(int pos) {
            RemoteViews v = new RemoteViews(ctx.getPackageName(), R.layout.widget_item);
            try {
                JSONObject o = items.getJSONObject(pos);
                boolean todo = "todo".equals(o.optString("t")), done = o.optBoolean("d"), bold = o.optBoolean("b");
                String mark = todo ? (done ? "☑ " : "☐ ") : "bullet".equals(o.optString("t")) ? "◆ " : "";
                SpannableStringBuilder sb = new SpannableStringBuilder();
                sb.append(mark).append(o.optString("s"));
                int end = sb.length();
                if (bold) {
                    sb.setSpan(new StyleSpan(Typeface.BOLD), 0, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    sb.setSpan(new ForegroundColorSpan(Color.parseColor("#4B1FA8")), 0, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                }
                if (done) {
                    sb.setSpan(new StrikethroughSpan(), 0, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    sb.setSpan(new ForegroundColorSpan(Color.parseColor("#999999")), 0, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                }
                String ln = o.optString("ln");
                if (!ln.isEmpty()) {
                    int s = sb.length();
                    sb.append("  ● ").append(ln);
                    int col = Color.GRAY;
                    try { col = Color.parseColor(o.optString("c", "#888888")); } catch (Exception e) {}
                    sb.setSpan(new ForegroundColorSpan(col), s, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    sb.setSpan(new RelativeSizeSpan(0.8f), s, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                }
                v.setTextViewText(R.id.i_text, sb);
                if (todo) {
                    Intent fill = new Intent();
                    fill.putExtra("k", o.optString("k"));
                    fill.putExtra("id", o.optString("id"));
                    v.setOnClickFillInIntent(R.id.i_text, fill);
                }
            } catch (Exception e) { /* fila vacía */ }
            return v;
        }
    }
}
