package ru.vsu.durak.json;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class Json {
    private static final int MAX_DEPTH = 100;

    private final String text;
    private int pos;

    private Json(String text) {
        this.text = text;
    }

    public static Object parse(String text) {
        Json parser = new Json(text);
        Object value = parser.value(0);
        parser.skipSpaces();
        if (parser.pos < text.length()) {
            throw parser.error("лишние символы после значения");
        }
        return value;
    }

    public static String write(Object value) {
        StringBuilder out = new StringBuilder();
        writeValue(out, value, 0);
        return out.append('\n').toString();
    }

    public static Map<String, Object> asObject(Object value) {
        if (value instanceof Map) {
            return (Map<String, Object>) value;
        }
        throw new JsonException("Ожидался объект, получено: " + value);
    }

    public static List<Object> asList(Object value) {
        if (value instanceof List) {
            return (List<Object>) value;
        }
        throw new JsonException("Ожидался массив, получено: " + value);
    }

    public static Object get(Map<String, Object> object, String key) {
        if (!object.containsKey(key)) {
            throw new JsonException("Нет поля \"" + key + "\"");
        }
        return object.get(key);
    }

    public static String getString(Map<String, Object> object, String key) {
        Object value = get(object, key);
        if (value instanceof String) {
            return (String) value;
        }
        throw new JsonException("Поле \"" + key + "\" должно быть строкой");
    }

    public static long getLong(Map<String, Object> object, String key) {
        Object value = get(object, key);
        if (value instanceof Long) {
            return (Long) value;
        }
        throw new JsonException("Поле \"" + key + "\" должно быть целым числом");
    }

    public static int getInt(Map<String, Object> object, String key) {
        long value = getLong(object, key);
        if (value < Integer.MIN_VALUE || value > Integer.MAX_VALUE) {
            throw new JsonException("Поле \"" + key + "\" вне диапазона int");
        }
        return (int) value;
    }

    public static boolean getBoolean(Map<String, Object> object, String key) {
        Object value = get(object, key);
        if (value instanceof Boolean) {
            return (Boolean) value;
        }
        throw new JsonException("Поле \"" + key + "\" должно быть true или false");
    }



    private Object value(int depth) {
        if (depth > MAX_DEPTH) {
            throw error("слишком глубокая вложенность");
        }
        skipSpaces();
        if (pos >= text.length()) {
            throw error("неожиданный конец");
        }
        char c = text.charAt(pos);
        if (c == '{') {
            pos++;
            Map<String, Object> map = new LinkedHashMap<>();
            if (!tryConsume('}')) {
                do {
                    skipSpaces();
                    String key = string();
                    expect(':');
                    if (map.containsKey(key)) {
                        throw error("повторяющийся ключ " + key);
                    }
                    map.put(key, value(depth + 1));
                } while (tryConsume(','));
                expect('}');
            }
            return map;
        }
        if (c == '[') {
            pos++;
            List<Object> list = new ArrayList<>();
            if (!tryConsume(']')) {
                do {
                    list.add(value(depth + 1));
                } while (tryConsume(','));
                expect(']');
            }
            return list;
        }
        if (c == '"') {
            return string();
        }
        if (text.startsWith("true", pos)) {
            pos += 4;
            return Boolean.TRUE;
        }
        if (text.startsWith("false", pos)) {
            pos += 5;
            return Boolean.FALSE;
        }
        if (text.startsWith("null", pos)) {
            pos += 4;
            return null;
        }
        return number();
    }

    private String string() {
        if (pos >= text.length() || text.charAt(pos) != '"') {
            throw error("ожидалась строка");
        }
        pos++;
        StringBuilder out = new StringBuilder();
        while (pos < text.length()) {
            char c = text.charAt(pos++);
            if (c == '"') {
                return out.toString();
            }
            if (c < 0x20) {
                throw error("управляющий символ в строке");
            }
            if (c != '\\') {
                out.append(c);
                continue;
            }
            if (pos >= text.length()) {
                break;
            }
            char escaped = text.charAt(pos++);
            switch (escaped) {
                case '"', '\\', '/' -> out.append(escaped);
                case 'b' -> out.append('\b');
                case 'f' -> out.append('\f');
                case 'n' -> out.append('\n');
                case 'r' -> out.append('\r');
                case 't' -> out.append('\t');
                case 'u' -> {
                    if (pos + 4 > text.length()) {
                        throw error("неполный \\u");
                    }
                    try {
                        out.append((char) Integer.parseInt(text.substring(pos, pos + 4), 16));
                    } catch (NumberFormatException e) {
                        throw error("неверный \\u");
                    }
                    pos += 4;
                }
                default -> throw error("неизвестная escape-последовательность");
            }
        }
        throw error("незакрытая строка");
    }

    private Object number() {
        int start = pos;
        while (pos < text.length() && "+-.eE0123456789".indexOf(text.charAt(pos)) >= 0) {
            pos++;
        }
        String token = text.substring(start, pos);
        if (!token.matches("-?(0|[1-9]\\d*)(\\.\\d+)?([eE][+-]?\\d+)?")) {
            throw error("неверное значение");
        }
        try {
            if (token.matches("-?\\d+")) {
                return Long.parseLong(token);
            }
            return Double.parseDouble(token);
        } catch (NumberFormatException e) {
            throw error("слишком большое число");
        }
    }

    private void skipSpaces() {
        while (pos < text.length() && " \t\r\n".indexOf(text.charAt(pos)) >= 0) {
            pos++;
        }
    }

    private boolean tryConsume(char expected) {
        skipSpaces();
        if (pos < text.length() && text.charAt(pos) == expected) {
            pos++;
            return true;
        }
        return false;
    }

    private void expect(char expected) {
        if (!tryConsume(expected)) {
            throw error("ожидался символ " + expected);
        }
    }

    private JsonException error(String message) {
        return new JsonException("JSON, позиция " + pos + ": " + message);
    }

    private static void writeValue(StringBuilder out, Object value, int indent) {
        if (value == null || value instanceof Boolean || value instanceof Number) {
            out.append(value);
        } else if (value instanceof String s) {
            writeString(out, s);
        } else if (value instanceof Map<?, ?> map) {
            out.append('{');
            String separator = "";
            for (Map.Entry<?, ?> e : map.entrySet()) {
                out.append(separator);
                newLine(out, indent + 1);
                writeString(out, (String) e.getKey());
                out.append(": ");
                writeValue(out, e.getValue(), indent + 1);
                separator = ",";
            }
            if (!map.isEmpty()) {
                newLine(out, indent);
            }
            out.append('}');
        } else if (value instanceof List<?> list) {
            out.append('[');
            String separator = "";
            for (Object item : list) {
                out.append(separator);
                newLine(out, indent + 1);
                writeValue(out, item, indent + 1);
                separator = ",";
            }
            if (!list.isEmpty()) {
                newLine(out, indent);
            }
            out.append(']');
        } else {
            throw new JsonException("Неподдерживаемый тип: " + value.getClass());
        }
    }

    private static void newLine(StringBuilder out, int indent) {
        out.append('\n').append("  ".repeat(indent));
    }

    private static void writeString(StringBuilder out, String s) {
        out.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '"' || c == '\\') {
                out.append('\\').append(c);
            } else if (c == '\n') {
                out.append("\\n");
            } else if (c < 0x20) {
                out.append(String.format("\\u%04x", (int) c));
            } else {
                out.append(c);
            }
        }
        out.append('"');
    }
}
