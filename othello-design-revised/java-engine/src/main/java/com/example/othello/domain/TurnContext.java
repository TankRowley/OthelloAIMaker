package com.example.othello.domain;

import java.util.List;
import java.util.Objects;

/** プレイヤーへ渡す、変更不能な現在手番の情報です。 */
public record TurnContext(
        String gameId,
        int eventIndex,
        Board board,
        PlayerColor currentPlayer,
        List<Position> legalMoves,
        long timeLimitMs) {

    public TurnContext {
        if (gameId == null || gameId.isBlank()) {
            throw new IllegalArgumentException("gameId must not be blank");
        }
        if (eventIndex < 0) {
            throw new IllegalArgumentException("eventIndex must be non-negative");
        }
        Objects.requireNonNull(board, "board");
        Objects.requireNonNull(currentPlayer, "currentPlayer");
        Objects.requireNonNull(legalMoves, "legalMoves");
        if (timeLimitMs <= 0) {
            throw new IllegalArgumentException("timeLimitMs must be positive");
        }
        board = board.copy();
        legalMoves = legalMoves.stream().sorted().toList();
    }
}
