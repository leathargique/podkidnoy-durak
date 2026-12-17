package ru.vsu.durak.cli;

import java.io.BufferedReader;
import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import ru.vsu.durak.bot.Bots;
import ru.vsu.durak.save.GameStorage;
import ru.vsu.durak.session.Session;
import ru.vsu.durak.tournament.Tournament;
import ru.vsu.durak.tournament.TournamentConfig;
import ru.vsu.durak.tournament.TournamentStorage;

/** Точка входа. */
public final class Main {
    private static final String USAGE = """
            play   [--players human,greedy] [--seed N] [--save файл]
            load   <файл>
            replay <файл>
            tournament [--bots random,greedy,counting] [--games 1000] [--threads N] [--seed N] [--out файл]
            resume <турнир.json> [--threads N]
            export <турнир.json> <номер партии> <партия.json>""";

    private Main() {
    }

    public static void main(String[] args) {
        PrintStream out = new PrintStream(new FileOutputStream(FileDescriptor.out), true, StandardCharsets.UTF_8);
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
        try {
            run(args, in, out);
        } catch (RuntimeException e) {
            out.println("Ошибка: " + e.getMessage());
            System.exit(1);
        }
    }

    private static void run(String[] args, BufferedReader in, PrintStream out) {
        String command = args.length == 0 ? "play" : args[0];
        switch (command) {
            case "play" -> {
                Map<String, String> options = options(args, 1);
                List<String> players = List.of(options.getOrDefault("players", "human,greedy").split(","));
                long seed = options.containsKey("seed")
                        ? Long.parseLong(options.get("seed")) : System.nanoTime();
                Path save = options.containsKey("save") ? Path.of(options.get("save")) : null;
                new ConsoleGame(new Session(players.size(), seed), players, save, in, out).run();
            }
            case "load" -> {
                Path path = Path.of(argument(args, 1));
                GameStorage.SavedGame saved = GameStorage.load(path);
                new ConsoleGame(saved.session(), saved.players(), path, in, out).run();
            }
            case "replay" -> replay(Path.of(argument(args, 1)), out);
            case "tournament" -> {
                Map<String, String> options = options(args, 1);
                List<Bots> bots = Arrays.stream(options.getOrDefault("bots", "random,greedy,counting").split(","))
                        .map(Bots::byName).toList();
                Tournament tournament = new Tournament(new TournamentConfig(bots,
                        Integer.parseInt(options.getOrDefault("games", "1000")),
                        Long.parseLong(options.getOrDefault("seed", "1")), 5000));
                Path file = options.containsKey("out") ? Path.of(options.get("out")) : null;
                runTournament(tournament, threads(options), file, out);
            }
            case "resume" -> {
                Path file = Path.of(argument(args, 1));
                runTournament(TournamentStorage.load(file), threads(options(args, 2)), file, out);
            }
            case "export" -> {
                TournamentConfig config = TournamentStorage.load(Path.of(argument(args, 1))).getConfig();
                int number = Integer.parseInt(argument(args, 2));
                if (number < 0 || number >= config.games()) {
                    throw new IllegalArgumentException("Номер партии от 0 до " + (config.games() - 1));
                }
                List<String> seats = new ArrayList<>();
                for (int seat = 0; seat < config.bots().size(); seat++) {
                    seats.add(config.bots().get(config.participant(number, seat)).id());
                }
                GameStorage.save(Path.of(argument(args, 3)), Tournament.playGame(config, number), seats);
            }
            default -> out.println(USAGE);
        }
    }

    private static void replay(Path path, PrintStream out) {
        GameStorage.SavedGame saved = GameStorage.load(path);
        Session copy = new Session(saved.players().size(), saved.session().getGame().getSeed());
        copy.getGame().getEventLog().forEach(e -> out.println(EventPrinter.describe(e)));
        for (Session.Entry entry : saved.session().getJournal()) {
            copy.apply(entry).forEach(e -> out.println(EventPrinter.describe(e)));
        }
    }

    private static void runTournament(Tournament tournament, int threads, Path file, PrintStream out) {
        try {
            tournament.run(threads, 100, t -> {
                if (file != null) {
                    TournamentStorage.save(file, t);
                }
            });
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        out.print(tournament.report());
    }

    private static int threads(Map<String, String> options) {
        return options.containsKey("threads")
                ? Integer.parseInt(options.get("threads")) : Runtime.getRuntime().availableProcessors();
    }

    private static String argument(String[] args, int index) {
        if (index >= args.length) {
            throw new IllegalArgumentException("Не хватает аргумента\n" + USAGE);
        }
        return args[index];
    }

    private static Map<String, String> options(String[] args, int from) {
        Map<String, String> result = new HashMap<>();
        for (int i = from; i < args.length; i += 2) {
            if (!args[i].startsWith("--")) {
                throw new IllegalArgumentException("Ожидался параметр вида --имя: " + args[i]);
            }
            result.put(args[i].substring(2), argument(args, i + 1));
        }
        return result;
    }
}
