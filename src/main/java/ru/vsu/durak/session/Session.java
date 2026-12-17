package ru.vsu.durak.session;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.function.Function;

import ru.vsu.durak.Game;
import ru.vsu.durak.Card;
import ru.vsu.durak.GameEvent;
import ru.vsu.durak.IllegalMoveException;

/**
 * Надстройка над {@link Game}: очерёдность решений и журнал.
 * Всё состояние однозначно определяется числом игроков, зерном и журналом.
 */
public class Session {
    /** Запись журнала. usedRandom: перед ходом из генератора партии взято одно число для бота. */
    public record Entry(Action action, boolean usedRandom) { }

    private final Game game;
    private final List<Entry> journal = new ArrayList<>();
    private final boolean[] passed;

    public Session(int playerCount, long seed) {
        game = new Game(playerCount, seed);
        passed = new boolean[playerCount];
    }

    public Game getGame() {
        return game;
    }

    public List<Entry> getJournal() {
        return Collections.unmodifiableList(journal);
    }

    public boolean hasPassed(int player) {
        return passed[player];
    }

    /** Все допустимые сейчас решения (пусто, если партия окончена). */
    public List<Action> legalActions() {
        List<Action> result = new ArrayList<>();
        if (game.isFinished()) {
            return result;
        }
        if (game.getTable().isEmpty()) {
            addAttacks(result, game.getAttacker());
            return result;
        }
        if (!game.isTakeDeclared() && !game.getUnbeatenCards().isEmpty()) {
            int defender = game.getDefender();
            for (Card target : game.getUnbeatenCards()) {
                for (Card card : game.getDefenseCandidates(target)) {
                    result.add(Action.defend(defender, target, card));
                }
            }
            result.add(Action.take(defender));
            return result;
        }
        // Подкидывание: атакующий, затем по кругу все, кроме защитника.
        int count = game.getPlayerCount();
        for (int step = 0; step < count; step++) {
            int player = (game.getAttacker() + step) % count;
            if (player != game.getDefender() && !passed[player]) {
                addAttacks(result, player);
                if (!result.isEmpty()) {
                    result.add(Action.pass(player));
                    return result;
                }
            }
        }
        result.add(Action.finish());
        return result;
    }

    /** Кто принимает следующее решение; -1 — партия окончена или пора завершать ход. */
    public int currentPlayer() {
        List<Action> legal = legalActions();
        return legal.isEmpty() ? -1 : legal.get(0).player();
    }

        /**
     * Применяет решение человека или системы.
     *
     * @throws IllegalMoveException если сейчас такое решение недопустимо
     */
    public List<GameEvent> apply(Action action) {
        return apply(new Entry(action, false));
    }

    /**
     * Ход бота. Из единственного генератора партии берётся ровно одно число, и бот получает
     * производный генератор — поэтому при повторе журнала генератор приходит в то же состояние.
     */
    public List<GameEvent> applyBot(Function<Random, Action> chooser) {
        Action action = chooser.apply(new Random(game.getRandom().nextLong()));
        return perform(action, true);
    }

    /** Повтор записи журнала (загрузка, просмотр партии). */
    public List<GameEvent> apply(Entry entry) {
        if (entry.usedRandom()) {
            game.getRandom().nextLong();
        }
        return perform(entry.action(), entry.usedRandom());
    }

    private List<GameEvent> perform(Action action, boolean usedRandom) {
        if (!legalActions().contains(action)) {
            throw new IllegalMoveException("Недопустимое сейчас действие: " + action);
        }
        List<GameEvent> events = switch (action.type()) {
            case ATTACK -> game.attack(action.player(), action.card());
            case DEFEND -> game.defend(action.target(), action.card());
            case TAKE -> game.take();
            case FINISH -> game.finishTurn();
            case PASS -> List.of();
        };
        if (action.type() == Action.Type.PASS) {
            passed[action.player()] = true;
        } else {
            // Стол изменился — все снова могут подкидывать.
            Arrays.fill(passed, false);
        }
        journal.add(new Entry(action, usedRandom));
        return events;
    }

    private void addAttacks(List<Action> result, int player) {
        for (Card card : game.getAttackCandidates(player)) {
            result.add(Action.attack(player, card));
        }
    }
}
