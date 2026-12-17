package ru.vsu.durak.cli;

import ru.vsu.durak.GameEvent;

/** Текстовое описание событий. */
final class EventPrinter {
    private EventPrinter() {
    }

    static String describe(GameEvent e) {
        String player = "Игрок " + e.getPlayer();
        return switch (e.getType()) {
            case TRUMP_REVEALED -> "Козырь: " + e.getCard();
            case DEAL -> player + " получает карты: " + e.getCount();
            case TURN_START -> "--- Ходит игрок " + e.getPlayer() + " под игрока " + e.getCount() + " ---";
            case ATTACK -> player + " кладёт " + e.getCard();
            case DEFEND -> player + " бьёт " + e.getOtherCard() + " картой " + e.getCard();
            case TAKE_DECLARED -> player + " берёт";
            case TOOK_CARDS -> player + " забрал карт: " + e.getCount();
            case BEAT -> "Бито, карт в отбой: " + e.getCount();
            case DRAW -> player + " добирает: " + e.getCount();
            case PLAYER_OUT -> player + " вышел из игры";
            case GAME_OVER -> e.getPlayer() < 0 ? "Ничья" : "Дурак — игрок " + e.getPlayer();
        };
    }
}
