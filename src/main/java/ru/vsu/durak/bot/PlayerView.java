package ru.vsu.durak.bot;

import java.util.List;

import ru.vsu.durak.Card;
import ru.vsu.durak.Game;
import ru.vsu.durak.Suit;

/** То, что игрок вправе видеть: чужие карты и колода боту недоступны. */
public record PlayerView(List<Card> hand, Suit trump, int deckSize, int defender, CardMemory memory) {
    public static PlayerView of(Game game, int player) {
        return new PlayerView(List.copyOf(game.getPlayer(player).getHand()),
                game.getTrumpSuit(), game.getDeckSize(),
                game.getDefender(), CardMemory.of(game));
    }
}
