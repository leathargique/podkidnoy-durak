package ru.vsu.durak.tournament;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.CompletionService;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorCompletionService;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

import ru.vsu.durak.Game;
import ru.vsu.durak.bot.Bot;
import ru.vsu.durak.bot.PlayerView;
import ru.vsu.durak.session.Action;
import ru.vsu.durak.session.Session;

/**
 * Турнир ботов. Партии независимы и считаются в пуле потоков; результаты собирает
 * только вызывающий поток, поэтому блокировки не нужны, а итог не зависит от числа потоков.
 * Один объект нельзя запускать из нескольких потоков одновременно.
 */
public class Tournament {
    private final TournamentConfig config;
    private final Map<Integer, GameResult> results = new TreeMap<>();

    public Tournament(TournamentConfig config) {
        this.config = config;
    }

    public TournamentConfig getConfig() {
        return config;
    }

    public Collection<GameResult> getResults() {
        return Collections.unmodifiableCollection(results.values());
    }

    public void addResult(GameResult result) {
        if (result.game() < 0 || result.game() >= config.games()
                || results.putIfAbsent(result.game(), result) != null) {
            throw new IllegalArgumentException("Неверный номер партии: " + result.game());
        }
    }

    public boolean isComplete() {
        return results.size() == config.games();
    }

    /** Играет партию с данным номером; годится и для повторного просмотра. */
    public static Session playGame(TournamentConfig config, int number) {
        Session session = new Session(config.bots().size(), config.gameSeed(number));
        Game game = session.getGame();
        while (!game.isFinished() && session.getJournal().size() < config.maxActions()) {
            int seat = session.currentPlayer();
            if (seat < 0) {
                session.apply(Action.finish());
                continue;
            }
            Bot bot = config.bots().get(config.participant(number, seat));
            List<Action> legal = session.legalActions();
            PlayerView view = PlayerView.of(game, seat);
            session.applyBot(random -> bot.choose(view, legal, random));
        }
        return session;
    }

    private GameResult result(int number) {
        Session session = playGame(config, number);
        Game game = session.getGame();
        int loser = game.getLoser() < 0 ? -1 : config.participant(number, game.getLoser());
        return new GameResult(number, loser, !game.isFinished(), session.getJournal().size());
    }

    /**
     * Доигрывает недостающие партии.
     *
     * @param threads    число потоков
     * @param every      через сколько партий вызывать checkpoint
     * @param checkpoint вызывается в текущем потоке; получает этот турнир
     */
    public void run(int threads, int every, Consumer<Tournament> checkpoint) throws InterruptedException {
        if (threads < 1 || every < 1) {
            throw new IllegalArgumentException("Число потоков и период сохранения должны быть положительными");
        }
        List<Integer> missing = new ArrayList<>();
        for (int i = 0; i < config.games(); i++) {
            if (!results.containsKey(i)) {
                missing.add(i);
            }
        }
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        try {
            CompletionService<GameResult> service = new ExecutorCompletionService<>(pool);
            for (int number : missing) {
                service.submit(() -> result(number));
            }
            for (int done = 1; done <= missing.size(); done++) {
                addResult(service.take().get());
                if (done % every == 0 || done == missing.size()) {
                    checkpoint.accept(this);
                }
            }
        } catch (ExecutionException e) {
            throw new IllegalStateException("Ошибка в партии: " + e.getCause(), e.getCause());
        } finally {
            pool.shutdownNow();
        }
    }

    /** Таблица результатов. */
    public String report() {
        StringBuilder out = new StringBuilder("Сыграно партий: " + results.size() + " из " + config.games() + "\n");
        long aborted = results.values().stream().filter(GameResult::aborted).count();
        long draws = results.values().stream().filter(r -> !r.aborted() && r.loser() < 0).count();
        out.append("Ничьих: ").append(draws).append(", прервано по лимиту: ").append(aborted).append('\n');
        out.append("Победа — партия закончилась не ничьей и участник не остался дураком.\n");
        out.append("| № | бот      | побед  | доля   | дурак  |\n");
        for (int i = 0; i < config.bots().size(); i++) {
            int participant = i;
            long lost = results.values().stream().filter(r -> r.loser() == participant).count();
            long won = results.size() - lost - draws - aborted;
            double total = Math.max(1, results.size());
            out.append(String.format("| %d | %-8s | %6d | %5.1f%% | %6d |%n",
                    i, config.bots().get(i).id(), won, 100 * won / total, lost));
        }
        return out.toString();
    }
}
