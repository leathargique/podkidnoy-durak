package ru.vsu.durak;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.vsu.durak.bot.Bots;
import ru.vsu.durak.tournament.TournamentStorage;
import ru.vsu.durak.tournament.Tournament;
import ru.vsu.durak.tournament.TournamentConfig;
import ru.vsu.durak.tournament.GameResult;

class TournamentTest {
    private static final TournamentConfig CONFIG = new TournamentConfig(
            List.of(Bots.RANDOM, Bots.GREEDY, Bots.COUNTING), 60, 5, 5000);

    @TempDir
    Path dir;

    private static Tournament finished(int threads) throws InterruptedException {
        Tournament tournament = new Tournament(CONFIG);
        tournament.run(threads, 20, t -> { });
        return tournament;
    }

    @Test
    void allGamesArePlayed() throws InterruptedException {
        Tournament tournament = finished(4);
        assertTrue(tournament.isComplete());
        assertEquals(60, tournament.getResults().size());
    }

    @Test
    void resultDoesNotDependOnThreadCount() throws InterruptedException {
        assertEquals(List.copyOf(finished(1).getResults()), List.copyOf(finished(8).getResults()));
    }

    @Test
    void checkpointIsCalledPeriodically() throws InterruptedException {
        List<Integer> sizes = new ArrayList<>();
        new Tournament(CONFIG).run(2, 25, t -> sizes.add(t.getResults().size()));
        assertEquals(List.of(25, 50, 60), sizes);
    }

    @Test
    void savedTournamentIsRestored() throws InterruptedException {
        Path file = dir.resolve("t.json");
        Tournament original = finished(2);
        TournamentStorage.save(file, original);
        Tournament restored = TournamentStorage.load(file);
        assertEquals(CONFIG, restored.getConfig());
        assertEquals(List.copyOf(original.getResults()), List.copyOf(restored.getResults()));
    }

    @Test
    void seatsRotateOnSameDeal() {
        assertEquals(CONFIG.gameSeed(0), CONFIG.gameSeed(2));
        assertEquals(0, CONFIG.participant(0, 0));
        assertEquals(1, CONFIG.participant(1, 0));
        assertEquals(2, CONFIG.participant(2, 0));
    }

    @Test
    void duplicateResultIsRejected() {
        Tournament tournament = new Tournament(CONFIG);
        tournament.addResult(new GameResult(0, 1, false, 10));
        assertThrows(IllegalArgumentException.class,
                () -> tournament.addResult(new GameResult(0, 2, false, 10)));
    }

    @Test
    void oneParticipantIsNotEnough() {
        assertThrows(IllegalArgumentException.class,
                () -> new TournamentConfig(List.of(Bots.RANDOM), 10, 1, 100));
    }
}
