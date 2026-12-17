package ru.vsu.durak;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import ru.vsu.durak.session.Action;
import ru.vsu.durak.session.Session;

class SessionTest {

    private static Session afterFirstAttack() {
        Session session = new Session(2, 7);
        session.apply(session.legalActions().get(0));
        return session;
    }

    @Test
    void attackerMakesFirstDecisionAndCannotPass() {
        Session session = new Session(3, 1);
        assertEquals(session.getGame().getAttacker(), session.currentPlayer());
        assertTrue(session.legalActions().stream().allMatch(a -> a.type() == Action.Type.ATTACK));
    }

    @Test
    void defenderAnswersAttackAndMayTake() {
        Session session = afterFirstAttack();
        int defender = session.getGame().getDefender();
        assertEquals(defender, session.currentPlayer());
        assertTrue(session.legalActions().contains(Action.take(defender)));
    }

    @Test
    void illegalActionIsRejectedAndNotRecorded() {
        Session session = new Session(2, 7);
        assertThrows(IllegalMoveException.class, () -> session.apply(Action.finish()));
        assertTrue(session.getJournal().isEmpty());
    }

    @Test
    void legalActionsAreRecordedInJournal() {
        Session session = afterFirstAttack();
        assertEquals(1, session.getJournal().size());
        assertFalse(session.getJournal().get(0).usedRandom());
    }

    @Test
    void botMoveIsMarkedAsUsingRandom() {
        Session session = new Session(2, 7);
        session.applyBot(random -> session.legalActions().get(0));
        assertTrue(session.getJournal().get(0).usedRandom());
    }

    @Test
    void replayOfJournalGivesSamePosition() {
        Session original = new Session(3, 11);
        for (int i = 0; i < 30 && !original.getGame().isFinished(); i++) {
            original.applyBot(random -> {
                var legal = original.legalActions();
                return legal.get(random.nextInt(legal.size()));
            });
        }
        Session copy = new Session(3, 11);
        original.getJournal().forEach(copy::apply);
        assertEquals(original.getGame().getEventLog().toString(), copy.getGame().getEventLog().toString());
        assertEquals(original.getGame().getRandom().nextLong(), copy.getGame().getRandom().nextLong());
    }
}
