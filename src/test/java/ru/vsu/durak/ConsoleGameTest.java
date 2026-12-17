package ru.vsu.durak;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.vsu.durak.save.GameStorage;
import ru.vsu.durak.session.Session;
import ru.vsu.durak.cli.ConsoleGame;

class ConsoleGameTest {

    @TempDir
    Path dir;

    private static String play(Session session, List<String> players, String input) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        new ConsoleGame(session, players, null, new BufferedReader(new StringReader(input)),
                new PrintStream(bytes, true, StandardCharsets.UTF_8)).run();
        return bytes.toString(StandardCharsets.UTF_8);
    }

    @Test
    void wrongInputIsAskedAgain() {
        String output = play(new Session(2, 1), List.of("human", "human"), "\nabc\n99\nq\n");
        assertTrue(output.contains("Введите число"));
    }

    @Test
    void humanCanSaveFromConsole() {
        Path file = dir.resolve("console.json");
        Session session = new Session(2, 1);
        play(session, List.of("human", "greedy"), "1\nsave " + file + "\nq\n");
        assertEquals(GameStorage.snapshot(session),
                GameStorage.snapshot(GameStorage.load(file).session()));
    }

    @Test
    void botsFinishGameWithoutInput() {
        Session session = new Session(2, 1);
        play(session, List.of("greedy", "counting"), "");
        assertTrue(session.getGame().isFinished());
    }
}
