package com.example.othello.bridge.dto;

import com.example.othello.engine.GameResult;

public record AiGameOverRequest(
        String protocolVersion,
        String type,
        String requestId,
        String gameId,
        GameResult.Winner winner,
        GameResult.ResultType resultType,
        GameResult.EndReason endReason,
        int blackCount,
        int whiteCount) {

    public static AiGameOverRequest create(
            String protocolVersion, String requestId, String gameId, GameResult result) {
        return new AiGameOverRequest(
                protocolVersion, "game_over", requestId, gameId,
                result.winner(), result.resultType(), result.endReason(),
                result.blackCount(), result.whiteCount());
    }
}
