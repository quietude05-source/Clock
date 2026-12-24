package com.adku.clock;

public class ReleaseTest {
    static void ok(boolean b, String what) { if (!b) throw new AssertionError(what); }
    static String json(String tag, String link) {
        return "{\"tag_name\":\"" + tag + "\",\"assets\":[{\"browser_download_url\":\"" + link + "\"}]}";
    }
    public static void main(String[] args) throws Exception {
        String good = Release.DOWNLOADS + "v1.5/Clock.apk";
        ok(Release.read(json("v1.5", good))[0].equals("1.5"), "tag");
        ok(Release.read(json("1.5", good.replace("/Clock/", "/clock/"))) != null, "case of repo name");
        ok(Release.read(json("v1.5", "https://example.com/Clock.apk")) == null, "other site");
        ok(Release.read(json("v1.5", "https://github.com/someone/Clock/releases/download/v1/Clock.apk")) == null, "other repo");
        ok(Release.read(json("v1.5", Release.DOWNLOADS + "v1.5/notes.txt")) == null, "not an apk");
        ok(Release.read(json("new-one", good)) == null, "unreadable tag");
        ok(Release.read("{\"tag_name\":\"v2\",\"assets\":[]}") == null, "no file");
        ok(Release.newer("1.5", "1.4") && Release.newer("1.10", "1.9") && Release.newer("2", "1.9"), "newer");
        ok(!Release.newer("1.4", "1.4") && !Release.newer("1.4.0", "1.4") && !Release.newer("1.3", "1.4"), "not newer");
        System.out.println("release checks passed");
    }
}
