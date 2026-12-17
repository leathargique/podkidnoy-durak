package ru.vsu.durak;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import ru.vsu.durak.json.Json;
import ru.vsu.durak.json.JsonException;


class JsonTest {

    @Test
    void nestedStructureSurvivesRoundTrip() {
        Object value = Map.of("list", List.of(1L, true, "x"), "object", Map.of("a", 2L));
        assertEquals(value, Json.parse(Json.write(value)));
    }

    @Test
    void specialCharactersAreEscaped() {
        String text = "кавычка \" слэш \\ перенос\n таб\t масть ♠";
        assertEquals(text, Json.parse(Json.write(text)));
    }

    @Test
    void longNumbersKeepPrecision() {
        assertEquals(Long.MIN_VALUE, Json.parse(Json.write(Long.MIN_VALUE)));
        assertEquals(Long.MAX_VALUE, Json.parse(Json.write(Long.MAX_VALUE)));
    }

    @Test
    void brokenTextIsRejected() {
        for (String bad : List.of("", "{", "[1,]", "01", "\"x", "{} {}", "tru")) {
            assertThrows(JsonException.class, () -> Json.parse(bad), bad);
        }
    }

    @Test
    void duplicateKeysAreRejected() {
        assertThrows(JsonException.class, () -> Json.parse("{\"a\":1,\"a\":2}"));
    }

    @Test
    void wrongFieldTypeIsReported() {
        Map<String, Object> object = Json.asObject(Json.parse("{\"n\":\"1\"}"));
        assertThrows(JsonException.class, () -> Json.getInt(object, "n"));
        assertThrows(JsonException.class, () -> Json.getString(object, "missing"));
    }
}
