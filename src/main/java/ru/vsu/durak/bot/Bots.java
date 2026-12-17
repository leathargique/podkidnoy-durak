package ru.vsu.durak.bot;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Random;

import ru.vsu.durak.Card;
import ru.vsu.durak.Rank;
import ru.vsu.durak.Suit;
import ru.vsu.durak.session.Action;

/** Встроенные боты. */
public enum Bots implements Bot {
    /** Случайный допустимый ход. */
    RANDOM {
        @Override
        public Action choose(PlayerView view, List<Action> legal, Random random) {
            return legal.get(random.nextInt(legal.size()));
        }
    },

    /** Ходит и отбивается самой дешёвой картой; козыри не подкидывает, пока есть колода. */
    GREEDY {
        @Override
        public Action choose(PlayerView view, List<Action> legal, Random random) {
            Optional<Action> best = cheapest(view.trump(), legal);
            if (best.isEmpty()) {
                return legal.get(0);
            }
            if (has(legal, Action.Type.PASS) && view.deckSize() > 0
                    && best.get().card().getSuit() == view.trump()) {
                return find(legal, Action.Type.PASS);
            }
            return best.get();
        }
    },

    /**
     * Помнит отбой и взятые карты. Атакует так, чтобы защитнику было труднее отбиться:
     * сравнивает цену своей карты с числом ещё не вышедших карт, которые её бьют.
     */
    COUNTING {
        @Override
        public Action choose(PlayerView view, List<Action> legal, Random random) {
            if (!has(legal, Action.Type.ATTACK)) {
                return GREEDY.choose(view, legal, random);
            }
            List<Card> unseen = unseen(view);
            Action best = legal.stream()
                    .filter(a -> a.type() == Action.Type.ATTACK)
                    .min(Comparator.comparingDouble(a -> attackScore(view, unseen, a.card())))
                    .orElseThrow();
            if (has(legal, Action.Type.PASS) && view.deckSize() > 0
                    && best.card().getSuit() == view.trump()) {
                return find(legal, Action.Type.PASS);
            }
            return best;
        }
    };

    private static final double BEATER_WEIGHT = 0.5;
    private static final double KNOWN_BEATER_PENALTY = 5;

    /** Карты, местонахождение которых игроку неизвестно. */
    private static List<Card> unseen(PlayerView view) {
        List<Card> result = new ArrayList<>();
        for (Suit suit : Suit.values()) {
            for (Rank rank : Rank.values()) {
                Card card = new Card(suit, rank);
                if (!view.hand().contains(card) && !view.memory().discard().contains(card)
                        && view.memory().held().stream().noneMatch(h -> h.contains(card))) {
                    result.add(card);
                }
            }
        }
        return result;
    }

    /** Чем меньше, тем выгоднее атаковать этой картой. */
    private static double attackScore(PlayerView view, List<Card> unseen, Card card) {
        long beaters = unseen.stream().filter(c -> c.beats(card, view.trump())).count();
        boolean known = view.memory().held().get(view.defender()).stream()
                .anyMatch(c -> c.beats(card, view.trump()));
        return cost(view.trump(), card) + BEATER_WEIGHT * beaters + (known ? KNOWN_BEATER_PENALTY : 0);
    }

    private static int cost(Suit trump, Card card) {
        return card.getRank().ordinal() + (card.getSuit() == trump ? 9 : 0);
    }


   public static Bots byName(String name) {
        try {
            return valueOf(name.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Неизвестный бот: " + name + " (random, greedy, counting)");
        }
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    private static Optional<Action> cheapest(Suit trump, List<Action> legal) {
        return legal.stream()
                .filter(a -> a.card() != null)
                .min(Comparator.comparingInt(a -> cost(trump, a.card())));
    }

    private static boolean has(List<Action> legal, Action.Type type) {
        return legal.stream().anyMatch(a -> a.type() == type);
    }

    private static Action find(List<Action> legal, Action.Type type) {
        return legal.stream().filter(a -> a.type() == type).findFirst().orElseThrow();
    }
}