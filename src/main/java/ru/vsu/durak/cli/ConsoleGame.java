package ru.vsu.durak.cli;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.PrintStream;
import java.io.UncheckedIOException;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;

import ru.vsu.durak.Game;
import ru.vsu.durak.GameEvent;
import ru.vsu.durak.TablePair;
import ru.vsu.durak.bot.Bots;
import ru.vsu.durak.bot.PlayerView;
import ru.vsu.durak.save.GameStorage;
import ru.vsu.durak.save.SaveException;
import ru.vsu.durak.session.Action;
import ru.vsu.durak.session.Session;

/** Партия в консоли: любые сочетания людей и ботов. */
public class ConsoleGame {
    public static final String HUMAN = "human";

    private final Session session;
    private final List<String> players;
    private final Path autosave;
    private final BufferedReader in;
    private final PrintStream out;
    private int lastHuman = -1;

    public ConsoleGame(Session session, List<String> players, Path autosave,
                       BufferedReader in, PrintStream out) {
        for (String player : players) {
            if (!HUMAN.equals(player)) {
                Bots.byName(player);
            }
        }
        this.session = session;
        this.players = List.copyOf(players);
        this.autosave = autosave;
        this.in = in;
        this.out = out;
    }

    public void run() {
        session.getGame().getEventLog().stream()
                .skip(session.getJournal().isEmpty() ? 0 : Integer.MAX_VALUE)
                .forEach(this::print);
        while (!session.getGame().isFinished()) {
            int current = session.currentPlayer();
            if (current < 0) {
                session.apply(Action.finish()).forEach(this::print);
            } else if (HUMAN.equals(players.get(current))) {
                Action action = ask(current);
                if (action == null) {
                    out.println("Выход из партии.");
                    return;
                }
                report(action);
                session.apply(action).forEach(this::print);
            } else {
                Bots bot = Bots.byName(players.get(current));
                List<Action> legal = session.legalActions();
                PlayerView view = PlayerView.of(session.getGame(), current);
                List<GameEvent> events = session.applyBot(random -> bot.choose(view, legal, random));
                report(session.getJournal().get(session.getJournal().size() - 1).action());
                events.forEach(this::print);
            }
            if (autosave != null) {
                save(autosave);
            }
        }
    }

    private void report(Action action) {
        if (action.type() == Action.Type.PASS) {
            out.println("Игрок " + action.player() + " не подкидывает");
        }
    }

    private void print(GameEvent event) {
        out.println(EventPrinter.describe(event));
    }

    /** Возвращает выбранное действие или null, если игрок выходит. */
    private Action ask(int player) {
        long humans = players.stream().filter(HUMAN::equals).count();
        if (humans > 1 && lastHuman != player) {
            out.println("\n".repeat(30) + "Передайте клавиатуру игроку " + player + " и нажмите Enter");
            if (readLine() == null) {
                return null;
            }
        }
        lastHuman = player;
        Game game = session.getGame();
        List<Action> legal = session.legalActions();
        out.println();
        out.println("Козырь " + game.getTrumpCard() + ", в колоде " + game.getDeckSize()
                + ", в отбое " + game.getDiscardSize());
        for (int i = 0; i < game.getPlayerCount(); i++) {
            out.println("  игрок " + i + " (" + players.get(i) + "): карт " + game.getPlayer(i).handSize());
        }
        out.println("Стол: " + game.getTable().stream().map(ConsoleGame::pair).collect(Collectors.joining("  ")));
        out.println("Ваша рука (игрок " + player + "): " + game.getPlayer(player).getHand());
        for (int i = 0; i < legal.size(); i++) {
            out.println("  " + (i + 1) + ") " + label(legal.get(i)));
        }
        while (true) {
            out.print("Номер хода, save <файл> или q: ");
            out.flush();
            String line = readLine();
            if (line == null || line.trim().equals("q")) {
                return null;
            }
            line = line.trim();
            if (line.startsWith("save ")) {
                try {
                    save(Path.of(line.substring(5).trim()));
                } catch (InvalidPathException e) {
                    out.println("Неверное имя файла");
                }
                continue;
            }
            try {
                int choice = Integer.parseInt(line);
                if (choice >= 1 && choice <= legal.size()) {
                    return legal.get(choice - 1);
                }
            } catch (NumberFormatException e) {
                // сообщение ниже
            }
            out.println("Введите число от 1 до " + legal.size());
        }
    }

    private void save(Path path) {
        try {
            GameStorage.save(path, session, players);
            if (!path.equals(autosave)) {
                out.println("Сохранено в " + path);
            }
        } catch (SaveException e) {
            out.println(e.getMessage());
        }
    }

    private String readLine() {
        try {
            return in.readLine();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String pair(TablePair pair) {
        return pair.getAttack() + (pair.isBeaten() ? "/" + pair.getDefense() : "/—");
    }

    private static String label(Action action) {
        return switch (action.type()) {
            case ATTACK -> "положить " + action.card();
            case DEFEND -> "побить " + action.target() + " картой " + action.card();
            case TAKE -> "взять";
            case PASS -> "пас";
            case FINISH -> "завершить ход";
        };
    }
}
