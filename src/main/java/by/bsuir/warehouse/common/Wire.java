package by.bsuir.warehouse.common;

import java.net.URLDecoder;
import java.net.URLEncoder;
import java.io.UnsupportedEncodingException;
import java.util.LinkedHashMap;
import java.util.Map;

/** One UTF-8 line per request/response. Values are URL-encoded to preserve tabs/newlines. */
public final class Wire {
    private Wire() {}

    public static String encode(Map<String, String> fields) {
        StringBuilder out = new StringBuilder();
        fields.forEach((key, value) -> {
            if (out.length() > 0) out.append('&');
            out.append(escape(key))
               .append('=')
               .append(escape(value == null ? "" : value));
        });
        return out.toString();
    }

    public static Map<String, String> decode(String line) {
        Map<String, String> result = new LinkedHashMap<>();
        if (line == null || line.trim().isEmpty()) return result;
        for (String pair : line.split("&")) {
            String[] parts = pair.split("=", 2);
            if (parts.length != 2) throw new IllegalArgumentException("Неверный формат запроса");
            result.put(unescape(parts[0]),unescape(parts[1]));
        }
        return result;
    }

    public static Map<String, String> map(String... values) {
        if (values.length % 2 != 0) throw new IllegalArgumentException("Нечётное число полей");
        Map<String, String> result = new LinkedHashMap<>();
        for (int i = 0; i < values.length; i += 2) result.put(values[i], values[i + 1]);
        return result;
    }

    private static String escape(String text) {
        try { return URLEncoder.encode(text,"UTF-8"); }
        catch (UnsupportedEncodingException e) { throw new IllegalStateException(e); }
    }
    private static String unescape(String text) {
        try { return URLDecoder.decode(text,"UTF-8"); }
        catch (UnsupportedEncodingException e) { throw new IllegalStateException(e); }
    }
}
