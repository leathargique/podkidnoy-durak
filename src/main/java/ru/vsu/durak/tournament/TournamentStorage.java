package ru.vsu.durak.tournament;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import ru.vsu.durak.bot.Bots;
import ru.vsu.durak.json.Json;
import ru.vsu.durak.save.JsonFiles;
import ru.vsu.durak.save.SaveException;

/** Состояние турнира в JSON: параметры и готовые результаты. */
public final class TournamentStorage {
    private static final String FORMAT = "durak-tournament";

    private TournamentStorage() {
    }

    public static void save(Path path, Tournament tournament) {
        TournamentConfig config = tournament.getConfig();
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("format", FORMAT);
        root.put("version", 1);
        root.put("bots", config.bots().stream().map(Bots::id).toList());
        root.put("games", config.games());
        root.put("seed", config.seed());
        root.put("maxActions", config.maxActions());
        List<Object> results = new ArrayList<>();
        for (GameResult r : tournament.getResults()) {
            Map<String, Object> json = new LinkedHashMap<>();
            json.put("game", r.game());
            json.put("loser", r.loser());
            json.put("aborted", r.aborted());
            json.put("actions", r.actions());
            results.add(json);
        }
        root.put("results", results);
        JsonFiles.write(path, root);
    }

    public static Tournament load(Path path) {
        try {
            Map<String, Object> root = Json.asObject(JsonFiles.read(path));
            if (!FORMAT.equals(Json.getString(root, "format")) || Json.getInt(root, "version") != 1) {
                throw new SaveException("Неизвестный формат файла: " + path);
            }
            List<Bots> bots = Json.asList(Json.get(root, "bots")).stream()
                    .map(name -> Bots.byName((String) name)).toList();
            Tournament tournament = new Tournament(new TournamentConfig(bots, Json.getInt(root, "games"),
                    Json.getLong(root, "seed"), Json.getInt(root, "maxActions")));
            for (Object item : Json.asList(Json.get(root, "results"))) {
                Map<String, Object> r = Json.asObject(item);
                tournament.addResult(new GameResult(Json.getInt(r, "game"), Json.getInt(r, "loser"),
                        Json.getBoolean(r, "aborted"), Json.getInt(r, "actions")));
            }
            return tournament;
        } catch (SaveException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new SaveException("Некорректный файл турнира " + path + ": " + e.getMessage(), e);
        }
    }
}