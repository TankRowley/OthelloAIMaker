package com.example.othello.player;

import com.example.othello.domain.Position;

import java.util.List;

/**
 * プレイヤーの着手結果です。通信固有の例外を対局層へ漏らさないため、異常も値として表します。
 */
public record MoveSelection(
        Status status,
        Position position,
        String errorCode,
        String message,
        String requestId,
        Double qValue,
        String selectionMode,
        Double epsilon,
        Long aiThinkingTimeMs,
        long javaObservedTimeMs,
        String rawLine,
        Integer processExitCode,
        List<String> stderrTail) {

    public MoveSelection {
        if (status == null) {
            throw new IllegalArgumentException("status is required");
        }
        if (status == Status.SUCCESS && position == null) {
            throw new IllegalArgumentException("A successful selection requires a position");
        }
        if (status != Status.SUCCESS && position != null) {
            throw new IllegalArgumentException("An unsuccessful selection cannot contain a position");
        }
        if (qValue != null && !Double.isFinite(qValue)) {
            throw new IllegalArgumentException("qValue must be finite");
        }
        if (epsilon != null && (!Double.isFinite(epsilon) || epsilon < 0.0 || epsilon > 1.0)) {
            throw new IllegalArgumentException("epsilon must be finite and between 0 and 1");
        }
        if (aiThinkingTimeMs != null && aiThinkingTimeMs < 0) {
            throw new IllegalArgumentException("aiThinkingTimeMs must be non-negative");
        }
        if (javaObservedTimeMs < 0) {
            throw new IllegalArgumentException("javaObservedTimeMs must be non-negative");
        }
        stderrTail = stderrTail == null ? List.of() : List.copyOf(stderrTail);
    }

    public static MoveSelection success(Position position) {
        return new MoveSelection(
                Status.SUCCESS, position, null, null, null,
                null, null, null, null, 0, null, null, List.of());
    }

    public static MoveSelection failure(Status status, String errorCode, String message, long observedTimeMs) {
        if (status == Status.SUCCESS) {
            throw new IllegalArgumentException("Use success() for a successful selection");
        }
        return new MoveSelection(
                status, null, errorCode, message, null,
                null, null, null, null, observedTimeMs, null, null, List.of());
    }

    public static MoveSelection failure(
            Status status,
            String errorCode,
            String message,
            String requestId,
            long observedTimeMs,
            String rawLine,
            Integer processExitCode,
            List<String> stderrTail) {
        if (status == Status.SUCCESS) {
            throw new IllegalArgumentException("Use success() for a successful selection");
        }
        return new MoveSelection(
                status, null, errorCode, message, requestId,
                null, null, null, null, observedTimeMs,
                rawLine, processExitCode, stderrTail);
    }

    public enum Status {
        SUCCESS,
        TIMEOUT,
        PROCESS_ERROR,
        PROTOCOL_ERROR,
        AI_INTERNAL_ERROR
    }
}
