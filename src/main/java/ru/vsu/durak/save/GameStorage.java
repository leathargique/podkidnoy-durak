package ru.vsu.durak.save;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import ru.vsu.durak.Card;
import ru.vsu.durak.Game;
import ru.vsu.durak.Rank;
import ru.vsu.durak.Suit;
import ru.vsu.durak.TablePair;
import ru.vsu.durak.json.Json;
import ru.vsu.durak.session.Action;
import ru.vsu.durak.session.Session;

/**
 * Сохранение партии: зерно + журнал (по ним восстанавливается всё, включая порядок колоды
 * и состояние генератора) и снимок позиции для проверки целостности.
 */
public final class GameStorage {
    private static final String FORMAT = "durak-game";
    private static final int VERSION = 1;

    /** Партия и типы участников ("human", "greedy", ...). */
    public record SavedGame(Session session, List<String> players) { }

    private GameStorage() {
    }

    public static void save(Path path, Session session, List<String> players) {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("format", FORMAT);
        root.put("version", VERSION);
        root.put("seed", session.getGame().getSeed());
        root.put("players", new ArrayList<>(players));
        List<Object> journal = new ArrayList<>();
        for (Session.Entry entry : session.getJournal()) {
            journal.add(entryToJson(entry));
        }
        root.put("journal", journal);
        root.put("state", snapshot(session));
        JsonFiles.write(path, root);
    }

    public static SavedGame load(Path path) {
        try {
            Map<String, Object> root = Json.asObject(JsonFiles.read(path));
            if (!FORMAT.equals(Json.getString(root, "format")) || Json.getInt(root, "version") != VERSION) {
                throw new SaveException("Неизвестный формат файла: " + path);
            }
            List<String> players = new ArrayList<>();
            for (Object name : Json.asList(Json.get(root, "players"))) {
                players.add((String) name);
            }
            Session session = new Session(players.size(), Json.getLong(root, "seed"));
            for (Object item : Json.asList(Json.get(root, "journal"))) {
                session.apply(entryFromJson(Json.asObject(item)));
            }
            // Сравниваем после прогона через JSON, чтобы типы чисел совпадали.
            Object actual = Json.parse(Json.write(snapshot(session)));
            if (!actual.equals(Json.get(root, "state"))) {
                throw new SaveException("Повтор журнала не совпал с сохранённой позицией: " + path);
            }
            return new SavedGame(session, players);
        } catch (SaveException e) {
            throw e;
        } catch (RuntimeException e) {
            // Неверные типы, несуществующая карта, недопустимый ход в журнале и т.п.
            throw new SaveException("Некорректное сохранение " + path + ": " + e.getMessage(), e);
        }
    }

    /** Всё, что видно через публичный интерфейс игры. */
    public static Map<String, Object> snapshot(Session session) {
        Game game = session.getGame();
        Map<String, Object> state = new LinkedHashMap<>();
        state.put("trump", cardToString(game.getTrumpCard()));
        state.put("attacker", game.getAttacker());
        state.put("defender", game.getDefender());
        state.put("takeDeclared", game.isTakeDeclared());
        state.put("attackLimit", game.getAttackLimit());
        state.put("finished", game.isFinished());
        state.put("loser", game.getLoser());
        state.put("deckSize", game.getDeckSize());
        state.put("discardSize", game.getDiscardSize());
        List<Object> hands = new ArrayList<>();
        List<Object> passed = new ArrayList<>();
        for (int i = 0; i < game.getPlayerCount(); i++) {
            hands.add(game.getPlayer(i).getHand().stream().map(GameStorage::cardToString).toList());
            passed.add(session.hasPassed(i));
        }
        state.put("hands", hands);
        List<Object> table = new ArrayList<>();
        for (TablePair pair : game.getTable()) {
            Map<String, Object> json = new LinkedHashMap<>();
            json.put("attack", cardToString(pair.getAttack()));
            json.put("defense", cardToString(pair.getDefense()));
            table.add(json);
        }
        state.put("table", table);
        state.put("passed", passed);
        return state;
    }

    private static Map<String, Object> entryToJson(Session.Entry entry) {
        Action action = entry.action();
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("type", action.type().name());
        json.put("player", action.player());
        json.put("card", cardToString(action.card()));
        json.put("target", cardToString(action.target()));
        json.put("random", entry.usedRandom());
        return json;
    }

    private static Session.Entry entryFromJson(Map<String, Object> json) {
        Action action = new Action(Action.Type.valueOf(Json.getString(json, "type")),
                Json.getInt(json, "player"),
                cardFromJson(Json.get(json, "card")),
                cardFromJson(Json.get(json, "target")));
        return new Session.Entry(action, Json.getBoolean(json, "random"));
    }

    private static String cardToString(Card card) {
        return card == null ? null : card.getSuit().name() + ":" + card.getRank().name();
    }

    private static Card cardFromJson(Object value) {
        if (value == null) {
            return null;
        }
        String[] parts = ((String) value).split(":");
        if (parts.length != 2) {
            throw new SaveException("Неверная карта: " + value);
        }
        return new Card(Suit.valueOf(parts[0]), Rank.valueOf(parts[1]));
    }
}