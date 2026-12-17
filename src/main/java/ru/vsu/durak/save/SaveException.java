package ru.vsu.durak.save;

/** Файл сохранения не читается, не пишется или повреждён. */
public class SaveException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public SaveException(String message, Throwable cause) {
        super(message, cause);
    }

    public SaveException(String message) {
        super(message);
    }
}
