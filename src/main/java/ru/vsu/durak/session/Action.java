package ru.vsu.durak.session;

import ru.vsu.durak.Card;

/**
 * Решение участника. Для FINISH player = -1; target — карта, которую бьют (только DEFEND).
 */
public record Action(Type type, int player, Card card, Card target) {
    public enum Type { ATTACK, DEFEND, TAKE, PASS, FINISH }

    public static Action attack(int player, Card card) {
        return new Action(Type.ATTACK, player, card, null);
    }

    public static Action defend(int player, Card target, Card card) {
        return new Action(Type.DEFEND, player, card, target);
    }

    public static Action take(int player) {
        return new Action(Type.TAKE, player, null, null);
    }

    public static Action pass(int player) {
        return new Action(Type.PASS, player, null, null);
    }

    public static Action finish() {
        return new Action(Type.FINISH, -1, null, null);
    }
}