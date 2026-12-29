package io.github.origincheck;

import java.util.List;

/** Runs on a plain JVM: java -cp <classes>;<org.json> io.github.origincheck.OriginListTest */
public final class OriginListTest {
    public static void main(String[] args) throws Exception {
        String json = "{\"version\":1,\"apps\":[{\"package\":\"com.example.a\",\"text\":\"说明\",\"text_en\":\"Note\"},{\"package\":\"com.example.b\",\"text\":\"只有中文\"}]}";
        List<OriginCheck.Match> zh = OriginList.parse(json, true), en = OriginList.parse(json, false);
        check(zh.size() == 2 && zh.get(0).packageName.equals("com.example.a") && zh.get(0).text.equals("说明"));
        check(en.get(0).text.equals("Note") && en.get(1).text.equals("只有中文"));
        check(OriginList.parse("{\"version\":1,\"apps\":[]}", true).isEmpty());
        try { OriginList.parse("{}", true); throw new AssertionError("a broken list was accepted"); }
        catch (org.json.JSONException expected) { }
        System.out.println("ok");
    }
    private static void check(boolean ok) { if (!ok) throw new AssertionError(); }
}
