package org.example;

public class JsonUtil {
    public static String extractJson(String raw) {
        int start = raw.indexOf("{");
        int end = raw.lastIndexOf("}");
        if (start == -1 || end == -1 || start>end ) {
            return null;
        }
        return raw.substring(start,end+1);
    }
}
