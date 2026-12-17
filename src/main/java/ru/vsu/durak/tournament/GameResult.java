package ru.vsu.durak.tournament;

/** Итог партии: loser — номер участника или -1 (ничья либо прервана по лимиту). */
public record GameResult(int game, int loser, boolean aborted, int actions) { }
