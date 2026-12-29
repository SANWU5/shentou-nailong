package io.github.origincheck;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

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
        Set<String> none = new HashSet<>(), root = RootCheck.parsePackages("package:com.example.a\r\nnoise\npackage:com.other\n");
        check(root.size() == 2 && root.contains("com.example.a"));
        Map<String, Boolean> modules = new HashMap<>();
        modules.put("com.example.b", true); modules.put("com.other", true);
        List<OriginCheck.Match> all = OriginCheck.merge(zh, none, root, modules, "com.self");
        check(all.size() == 2);                                              // com.other is not listed, so it is not returned
        check(all.get(0).installed && all.get(0).hidden && !all.get(0).module);
        check(!all.get(1).installed && all.get(1).module && all.get(1).moduleEnabled);
        modules.put("com.example.b", false);
        check(!OriginCheck.merge(zh, none, root, modules, "com.self").get(1).moduleEnabled);
        check(!OriginCheck.merge(zh, root, root, null, "com.self").get(0).hidden);
        check(OriginCheck.merge(zh, none, null, null, "com.self").isEmpty());
        check(OriginCheck.merge(zh, none, root, null, "com.example.a").isEmpty());   // never itself
        System.out.println("ok");
    }
    private static void check(boolean ok) { if (!ok) throw new AssertionError(); }
}
