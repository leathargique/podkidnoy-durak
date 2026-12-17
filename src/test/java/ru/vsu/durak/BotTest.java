package ru.vsu.durak;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;
import ru.vsu.durak.session.Action;
import ru.vsu.durak.session.Session;
import ru.vsu.durak.bot.Bots;
import ru.vsu.durak.bot.CardMemory;
import ru.vsu.durak.bot.PlayerView;

class BotsTest {
    private final Card target = new Card(Suit.SPADES, Rank.SIX);
    private final Card spadeSeven = new Card(Suit.SPADES, Rank.SEVEN);
    private final Card spadeAce = new Card(Suit.SPADES, Rank.ACE);
    private final Card trumpSix = new Card(Suit.HEARTS, Rank.SIX);

    private static PlayerView view() {
        Session session = new Session(2, 1);
        return new PlayerView(List.of(), Suit.HEARTS, 10, 1, CardMemory.of(session.getGame()));
    }

    private Action greedyDefense(Card... options) {
        List<Action> legal = new java.util.ArrayList<>();
        for (Card card : options) {
            legal.add(Action.defend(1, target, card));
        }
        legal.add(Action.take(1));
        return Bots.GREEDY.choose(view(), legal, new Random(1));
    }

    @Test
    void greedyBeatsWithSmallestCard() {
        assertEquals(spadeSeven, greedyDefense(spadeAce, spadeSeven).card());
    }

    @Test
    void greedySavesTrumps() {
        assertEquals(spadeAce, greedyDefense(trumpSix, spadeAce).card());
    }

    @Test
    void greedyTakesWhenItCannotBeat() {
        assertEquals(Action.Type.TAKE, greedyDefense().type());
    }

    @Test
    void everyBotChoosesLegalActionsUntilGameEnds() {
        for (Bots bot : Bots.values()) {
            Session session = new Session(3, 4);
            for (int i = 0; i < 2000 && !session.getGame().isFinished(); i++) {
                int player = session.currentPlayer();
                if (player < 0) {
                    session.apply(Action.finish());
                    continue;
                }
                List<Action> legal = session.legalActions();
                Action choice = bot.choose(PlayerView.of(session.getGame(), player), legal, new Random(i));
                assertTrue(legal.contains(choice));
                session.apply(choice);
            }
            assertTrue(session.getGame().isFinished(), bot.id());
        }
    }

    @Test
    void memoryRemembersTakenCards() {
        Session session = new Session(2, 7);
        Action attack = session.legalActions().get(0);
        session.apply(attack);
        int defender = session.getGame().getDefender();
        session.apply(Action.take(defender));
        while (!session.getGame().getTable().isEmpty()) {
            List<Action> legal = session.legalActions();
            session.apply(legal.get(legal.size() - 1));
        }
        assertTrue(CardMemory.of(session.getGame()).held().get(defender).contains(attack.card()));
    }

    @Test
    void memoryRemembersDiscard() {
        Session session = new Session(2, 7);
        while (session.getGame().getDiscardSize() == 0 && !session.getGame().isFinished()) {
            session.apply(session.legalActions().get(0));
        }
        assertEquals(session.getGame().getDiscardSize(),
                CardMemory.of(session.getGame()).discard().size());
    }

    @Test
    void unknownBotNameIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> Bots.byName("genius"));
    }
}
