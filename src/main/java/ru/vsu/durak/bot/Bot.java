package ru.vsu.durak.bot;

import java.util.List;
import java.util.Random;

import ru.vsu.durak.session.Action;

/** Стратегия. Не хранит состояния, поэтому безопасна для параллельных партий. */
public interface Bot {
    /**
     * @param view   видимая игроку информация
     * @param legal  непустой список допустимых решений
     * @param random случайность только отсюда
     * @return один из элементов legal
     */
    Action choose(PlayerView view, List<Action> legal, Random random);
}
