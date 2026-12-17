package ru.vsu.durak;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.vsu.durak.session.Session;
import ru.vsu.durak.save.GameStorage;
import ru.vsu.durak.save.SaveException;

class GameStorageTest {
    private static final List<String> PLAYERS = List.of("human", "greedy");

    @TempDir
    Path dir;

    private static Session played(int moves) {
        Session session = new Session(2, 7);
        for (int i = 0; i < moves; i++) {
            session.apply(session.legalActions().get(0));
        }
        return session;
    }

    private Path savedFile() {
        Path file = dir.resolve("game.json");
        GameStorage.save(file, played(5), PLAYERS);
        return file;
    }

    private void assertBroken(String from, String to) throws IOException {
        Path file = savedFile();
        Files.writeString(file, Files.readString(file).replace(from, to));
        assertThrows(SaveException.class, () -> GameStorage.load(file));
    }

    @Test
    void loadRestoresPositionAndPlayers() {
        GameStorage.SavedGame saved = GameStorage.load(savedFile());
        assertEquals(PLAYERS, saved.players());
        assertEquals(GameStorage.snapshot(played(5)), GameStorage.snapshot(saved.session()));
    }

    @Test
    void loadRestoresJournal() {
        assertEquals(played(5).getJournal(), GameStorage.load(savedFile()).session().getJournal());
    }

    @Test
    void savingOverwritesPreviousFile() {
        Path file = savedFile();
        GameStorage.save(file, played(1), PLAYERS);
        assertEquals(1, GameStorage.load(file).session().getJournal().size());
    }

    @Test
    void missingFileIsReported() {
        assertThrows(SaveException.class, () -> GameStorage.load(dir.resolve("missing.json")));
    }

    @Test
    void changedSeedIsDetected() throws IOException {
        assertBroken("\"seed\": 7", "\"seed\": 8");
    }

    @Test
    void foreignFormatIsRejected() throws IOException {
        assertBroken("durak-game", "other");
    }

    @Test
    void unknownCardIsRejected() throws IOException {
        assertBroken("SPADES", "STARS");
    }
}
