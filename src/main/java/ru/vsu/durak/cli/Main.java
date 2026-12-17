package ru.vsu.durak.cli;

import java.io.BufferedReader;
import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import ru.vsu.durak.save.GameStorage;
import ru.vsu.durak.session.Session;

/** Точка входа. */
public final class Main {
    private static final String USAGE = """
            play   [--players human,greedy] [--seed N] [--save файл]
            load   <файл>
            replay <файл>""";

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
