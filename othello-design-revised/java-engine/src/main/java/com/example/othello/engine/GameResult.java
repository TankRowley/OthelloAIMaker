package com.example.othello.engine;

import com.example.othello.domain.PlayerColor;

import java.util.Objects;

/** 対局終了時にJavaが確定する正式結果です。 */
public record GameResult(
        Winner winner,
        ResultType resultType,
        PlayerColor faultPlayer,
        int blackCount,
        int whiteCount,
        int discDifference,
        EndReason endReason,
        int totalMoves,
        int totalEvents) {

    public GameResult {
        Objects.requireNonNull(winner, "winner");
        Objects.requireNonNull(resultType, "resultType");
        Objects.requireNonNull(endReason, "endReason");
        if (blackCount < 0 || whiteCount < 0 || blackCount + whiteCount > 64) {
            throw new IllegalArgumentException("Invalid disc counts");
        }
        if (discDifference != blackCount - whiteCount) {
            throw new IllegalArgumentException("discDifference must equal blackCount - whiteCount");
        }
        if (totalMoves < 0 || totalEvents < totalMoves) {
            throw new IllegalArgumentException("Invalid move/event counts");
        }
        if (resultType == ResultType.ABORTED && winner != Winner.NONE) {
            throw new IllegalArgumentException("An aborted game cannot have a winner");
        }
        if (resultType == ResultType.FORFEIT && faultPlayer == null) {
            throw new IllegalArgumentException("A forfeit must identify the fault player");
        }
    }

    public enum Winner { BLACK, WHITE, DRAW, NONE }

    public enum ResultType { BOARD_RESULT, FORFEIT, ABORTED }

    public enum EndReason {
        NORMAL,
        ILLEGAL_MOVE,
        TIMEOUT,
        PROCESS_ERROR,
        COMMUNICATION_ERROR,
        AI_INTERNAL_ERROR,
        MODEL_LOAD_ERROR,
        MODEL_VERSION_ERROR,
        INITIALIZATION_ERROR,
        JAVA_INTERNAL_ERROR,
        LOG_WRITE_ERROR,
        MANUAL_STOP
    }
}
