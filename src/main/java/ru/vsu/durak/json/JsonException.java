package ru.vsu.durak.json;

/** Ошибка разбора или неожиданная структура JSON. */
public class JsonException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public JsonException(String message) {
        super(message);
    }
}
