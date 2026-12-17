package ru.vsu.durak.bot;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import ru.vsu.durak.Card;
import ru.vsu.durak.Game;
import ru.vsu.durak.GameEvent;

/**
 * Что помнит внимательный игрок. Строится только по открытым событиям партии,
 * поэтому после загрузки сохранения память восстанавливается сама.
 *
 * @param discard карты, ушедшие в отбой
 * @param held    для каждого игрока: карты, которые он у всех на виду забрал и ещё не сыграл
 */
public record CardMemory(Set<Card> discard, List<Set<Card>> held) {
    public static CardMemory of(Game game) {
        Set<Card> discard = new LinkedHashSet<>();
        List<Set<Card>> held = new ArrayList<>();
        for (int i = 0; i < game.getPlayerCount(); i++) {
            held.add(new LinkedHashSet<>());
        }
        List<Card> table = new ArrayList<>();
        for (GameEvent event : game.getEventLog()) {
            switch (event.getType()) {
                case ATTACK, DEFEND -> {
                    table.add(event.getCard());
                    held.get(event.getPlayer()).remove(event.getCard());
                }
                case BEAT -> {
                    discard.addAll(table);
                    table.clear();
                }
                case TOOK_CARDS -> {
                    held.get(event.getPlayer()).addAll(table);
                    table.clear();
                }
                default -> { }
            }
        }
        return new CardMemory(discard, held);
    }
}
