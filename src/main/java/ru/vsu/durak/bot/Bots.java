package ru.vsu.durak.bot;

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

    /** Бережёт старшие карты: в начале партии не подкидывает крупное и лучше возьмёт. */
    CAUTIOUS {
        @Override
        public Action choose(PlayerView view, List<Action> legal, Random random) {
            Optional<Action> best = cheapest(view.trump(), legal);
            if (best.isEmpty()) {
                return legal.get(0);
            }
            Card card = best.get().card();
            boolean early = view.deckSize() > 6;
            boolean high = card.getRank().ordinal() >= Rank.JACK.ordinal();
            boolean trump = card.getSuit() == view.trump();
            if (has(legal, Action.Type.PASS) && early && (high || trump)) {
                return find(legal, Action.Type.PASS);
            }
            if (has(legal, Action.Type.TAKE) && early && high && trump) {
                return find(legal, Action.Type.TAKE);
            }
            return best.get();
        }
    };

    public static Bots byName(String name) {
        try {
            return valueOf(name.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Неизвестный бот: " + name + " (random, greedy, cautious)");
        }
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    private static Optional<Action> cheapest(Suit trump, List<Action> legal) {
        return legal.stream()
                .filter(a -> a.card() != null)
                .min(Comparator.comparingInt(a -> a.card().getRank().ordinal()
                        + (a.card().getSuit() == trump ? 100 : 0)));
    }

    private static boolean has(List<Action> legal, Action.Type type) {
        return legal.stream().anyMatch(a -> a.type() == type);
    }

    private static Action find(List<Action> legal, Action.Type type) {
        return legal.stream().filter(a -> a.type() == type).findFirst().orElseThrow();
    }
}