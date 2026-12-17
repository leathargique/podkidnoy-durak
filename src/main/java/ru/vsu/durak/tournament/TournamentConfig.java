package ru.vsu.durak.tournament;

import java.util.List;

import ru.vsu.durak.bot.Bots;

/** Параметры турнира. Они вместе с номером партии полностью определяют её ход. */
public record TournamentConfig(List<Bots> bots, int games, long seed, int maxActions) {
    public TournamentConfig {
        bots = List.copyOf(bots);
        if (bots.size() < 2 || bots.size() > 5) {
            throw new IllegalArgumentException("Участников должно быть от 2 до 5");
        }
        if (games < 1 || maxActions < 1) {
            throw new IllegalArgumentException("Число партий и лимит ходов должны быть положительными");
        }
    }

    /**
     * Участник, сидящий на месте seat в партии game. Каждый расклад играется
     * столько раз, сколько участников, со сдвигом мест — это уравнивает карты.
     */
    public int participant(int game, int seat) {
        return (seat + game) % bots.size();
    }

    public long gameSeed(int game) {
        return seed + game / bots.size();
    }
}
