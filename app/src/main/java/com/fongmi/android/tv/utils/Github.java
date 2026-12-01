package com.fongmi.android.tv.utils;

public class Github {

    public static final String REPO = "u83XtNuWpQcS/TVBox-mobile";
    public static final String URL = "https://github.com/" + REPO + "/releases/latest/download";

    public static String getJson(String flavor) {
        return URL + "/" + flavor + ".json";
    }

    public static String getApk(String flavor, String abi) {
        String device = "leanback".equals(flavor) ? "tv" : flavor;
        return URL + "/TVBox-" + device + "-" + abi + ".apk";
    }
}
