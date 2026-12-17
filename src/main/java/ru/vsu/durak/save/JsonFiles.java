package ru.vsu.durak.save;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

import ru.vsu.durak.json.Json;
import ru.vsu.durak.json.JsonException;

/** Чтение и безопасная запись JSON-файлов в UTF-8. */
public final class JsonFiles {
    private JsonFiles() {
    }

    /** Пишет во временный файл и переименовывает, чтобы сбой не испортил старое сохранение. */
    public static void write(Path path, Object value) {
        try {
            Path directory = path.toAbsolutePath().getParent();
            Files.createDirectories(directory);
            Path temp = Files.createTempFile(directory, "save", ".tmp");
            try {
                Files.writeString(temp, Json.write(value), StandardCharsets.UTF_8);
                try {
                    Files.move(temp, path, StandardCopyOption.ATOMIC_MOVE,
                            StandardCopyOption.REPLACE_EXISTING);
                } catch (AtomicMoveNotSupportedException e) {
                    Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
                }
            } finally {
                Files.deleteIfExists(temp);
            }
        } catch (IOException e) {
            throw new SaveException("Не удалось записать " + path + ": " + e, e);
        }
    }

    public static Object read(Path path) {
        try {
            return Json.parse(Files.readString(path, StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new SaveException("Не удалось прочитать " + path + ": " + e, e);
        } catch (JsonException e) {
            throw new SaveException("Повреждён файл " + path + ": " + e.getMessage(), e);
        }
    }
}
