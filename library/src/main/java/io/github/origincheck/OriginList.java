package io.github.origincheck;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** The shared list: package names and what to tell the user. Plain data, no Android classes. */
final class OriginList {
    private OriginList() { }

    static List<OriginCheck.Match> parse(String json, boolean chinese) throws JSONException {
        JSONArray apps = new JSONObject(json).getJSONArray("apps");
        List<OriginCheck.Match> all = new ArrayList<>();
        for (int i = 0; i < apps.length(); i++) {
            JSONObject app = apps.getJSONObject(i);
            String text = app.getString("text"), english = app.optString("text_en", "");
            all.add(new OriginCheck.Match(app.getString("package"), chinese || english.isEmpty() ? text : english));
        }
        return Collections.unmodifiableList(all);
    }
}
