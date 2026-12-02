package org.cis120.electiongame;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Reads the JSON fields written into a campaign save without executing save contents. */
final class HistoryJson {
    private final String text;
    private int at;

    private HistoryJson(String text) { this.text = text; }

    static Map<String,Object> read(String text) {
        HistoryJson reader = new HistoryJson(text);
        Object root = reader.value(0);
        reader.space();
        if (!(root instanceof Map) || reader.at != text.length()) throw reader.invalid();
        return object(root);
    }

    @SuppressWarnings("unchecked")
    static Map<String,Object> object(Object value) {
        return value instanceof Map ? (Map<String,Object>)value : java.util.Collections.emptyMap();
    }

    static List<?> list(Object value) {
        return value instanceof List ? (List<?>)value : java.util.Collections.emptyList();
    }

    private Object value(int depth) {
        space();
        if (depth > 64 || at >= text.length()) throw invalid();
        char c = text.charAt(at);
        if (c == '"') return string();
        if (c == '{') {
            at++;
            Map<String,Object> values = new LinkedHashMap<>();
            if (take('}')) return values;
            do {
                space();
                String key = string();
                if (!take(':')) throw invalid();
                values.put(key, value(depth + 1));
            } while (take(','));
            if (!take('}')) throw invalid();
            return values;
        }
        if (c == '[') {
            at++;
            List<Object> values = new ArrayList<>();
            if (take(']')) return values;
            do { values.add(value(depth + 1)); } while (take(','));
            if (!take(']')) throw invalid();
            return values;
        }
        int start = at;
        while (at < text.length() && ",]} \t\r\n".indexOf(text.charAt(at)) < 0) at++;
        String token = text.substring(start, at);
        if ("null".equals(token)) return null;
        if ("true".equals(token)) return true;
        if ("false".equals(token)) return false;
        try {
            if (token.indexOf('.') >= 0 || token.indexOf('e') >= 0 || token.indexOf('E') >= 0)
                return Double.valueOf(token);
            return Long.valueOf(token);
        } catch (NumberFormatException ex) { throw invalid(); }
    }

    private String string() {
        if (at >= text.length() || text.charAt(at++) != '"') throw invalid();
        StringBuilder out = new StringBuilder();
        while (at < text.length()) {
            char c = text.charAt(at++);
            if (c == '"') return out.toString();
            if (c < 32) throw invalid();
            if (c == '\\') {
                if (at == text.length()) throw invalid();
                c = text.charAt(at++);
                int index = "\"\\/bfnrt".indexOf(c);
                if (index >= 0) c = "\"\\/\b\f\n\r\t".charAt(index);
                else if (c == 'u' && at + 4 <= text.length()) {
                    c = (char)Integer.parseInt(text.substring(at, at + 4), 16);
                    at += 4;
                } else throw invalid();
            }
            out.append(c);
        }
        throw invalid();
    }

    private void space() {
        while (at < text.length() && Character.isWhitespace(text.charAt(at))) at++;
    }

    private boolean take(char wanted) {
        space();
        if (at == text.length() || text.charAt(at) != wanted) return false;
        at++;
        return true;
    }

    private IllegalArgumentException invalid() {
        return new IllegalArgumentException("Invalid match history at character " + at);
    }
}
