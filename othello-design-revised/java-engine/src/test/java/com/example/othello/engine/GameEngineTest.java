package com.example.othello.engine;

import com.example.othello.domain.Board;
import com.example.othello.domain.PlayerColor;
import com.example.othello.domain.Position;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GameEngineTest {
    @Test
    void moveChangesCountersAndTurnButIllegalMoveChangesNothing() {
        GameEngine game = new GameEngine();

        assertThrows(IllegalArgumentException.class, () -> game.applyMove(Position.parse("A1")));
        assertEquals(0, game.eventIndex());
        assertEquals(0, game.moveNumber());

        game.applyMove(Position.parse("D3"));
        assertEquals(PlayerColor.WHITE, game.currentPlayer());
        assertEquals(1, game.eventIndex());
        assertEquals(1, game.moveNumber());
        assertEquals(0, game.consecutivePasses());
        assertEquals("...B....", game.board().toRows().get(2));
    }

    @Test
    void passDoesNotChangeBoardAndOnlyIncrementsEventCounter() {
        Board board = Board.fromRows(List.of(
                ".BWWWWWW", "WWWWWWWW", "WWWWWWWW", "WWWWWWWW",
                "WWWWWWWW", "WWWWWWWW", "WWWWWWWW", "WWWWWWWW"));
        GameEngine game = new GameEngine(board, PlayerColor.BLACK);

        game.pass();

        assertEquals(board, game.board());
        assertEquals(PlayerColor.WHITE, game.currentPlayer());
        assertEquals(1, game.eventIndex());
        assertEquals(0, game.moveNumber());
        assertFalse(game.isGameOver());
        assertThrows(IllegalStateException.class, game::pass);
    }

    @Test
    void twoConsecutivePassesEndTheGame() {
        Board board = Board.fromRows(List.of(
                "B.......", "........", "........", "........",
                "........", "........", "........", ".......W"));
        GameEngine game = new GameEngine(board, PlayerColor.BLACK);

        game.pass();
        game.pass();

        assertTrue(game.isGameOver());
        GameResult result = game.result();
        assertEquals(GameResult.Winner.DRAW, result.winner());
        assertEquals(2, result.totalEvents());
        assertEquals(0, result.totalMoves());
    }

    @Test
    void fullBoardEndsImmediatelyAndProducesBoardResult() {
        GameEngine game = new GameEngine(Board.fromRows(List.of(
                "BWBWBWBW", "WBWBWBWB", "BWBWBWBW", "WBWBWBWB",
                "BWBWBWBW", "WBWBWBWB", "BWBWBWBW", "WBWBWBWB")), PlayerColor.BLACK);

        assertTrue(game.isGameOver());
        GameResult result = game.result();
        assertEquals(GameResult.Winner.DRAW, result.winner());
        assertEquals(32, result.blackCount());
        assertEquals(32, result.whiteCount());
    }

    @Test
    void forfeitAndAbortedResultsFollowWinnerRules() {
        GameEngine forfeited = new GameEngine();
        assertEquals(GameResult.Winner.WHITE, forfeited.abnormalResult(
                GameResult.ResultType.FORFEIT,
                GameResult.EndReason.TIMEOUT,
                PlayerColor.BLACK).winner());

        GameEngine aborted = new GameEngine();
        assertEquals(GameResult.Winner.NONE, aborted.abnormalResult(
                GameResult.ResultType.ABORTED,
                GameResult.EndReason.INITIALIZATION_ERROR,
                null).winner());
    }
}
