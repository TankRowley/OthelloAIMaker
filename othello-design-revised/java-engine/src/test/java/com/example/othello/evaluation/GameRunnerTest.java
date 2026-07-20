package com.example.othello.evaluation;

import com.example.othello.domain.Board;
import com.example.othello.domain.TurnContext;
import com.example.othello.engine.GameResult;
import com.example.othello.logging.GameEvent;
import com.example.othello.player.MoveSelection;
import com.example.othello.player.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GameRunnerTest {
    @Test
    void twoDeterministicPlayersCompleteAJavaManagedGame() {
        GameRunner.Outcome outcome = new GameRunner().run(
                "game-1", "eval-1", "pair-1", Board.initial(),
                com.example.othello.domain.PlayerColor.BLACK, 0,
                new FirstLegalPlayer("black"), new FirstLegalPlayer("white"), 1000);

        assertEquals(GameResult.ResultType.BOARD_RESULT, outcome.result().resultType());
        assertEquals(GameResult.EndReason.NORMAL, outcome.result().endReason());
        assertFalse(outcome.events().isEmpty());
        assertEquals(outcome.result().totalEvents(), outcome.events().size());
        assertTrue(outcome.events().stream().allMatch(event ->
                event.eventType() == GameEvent.EventType.PASS
                        || event.legalMoves().contains(event.move())));
    }

    @Test
    void unsuccessfulPlayerSelectionBecomesAForfeit() {
        Player timeout = new Player() {
            @Override
            public MoveSelection selectMove(TurnContext context) {
                return MoveSelection.failure(MoveSelection.Status.TIMEOUT, "JAVA_WAIT_TIMEOUT", "late", 1100);
            }

            @Override public String getParticipantId() { return "timeout"; }
            @Override public String getDisplayName() { return "Timeout"; }
        };

        GameRunner.Outcome outcome = new GameRunner().run(
                "game-1", "eval-1", "pair-1", Board.initial(),
                com.example.othello.domain.PlayerColor.BLACK, 0,
                timeout, new FirstLegalPlayer("white"), 1000);

        assertEquals(GameResult.ResultType.FORFEIT, outcome.result().resultType());
        assertEquals(GameResult.EndReason.TIMEOUT, outcome.result().endReason());
        assertEquals(GameResult.Winner.WHITE, outcome.result().winner());
        assertEquals("JAVA_WAIT_TIMEOUT", outcome.failure().errorCode());
        assertEquals(com.example.othello.domain.PlayerColor.BLACK, outcome.failure().faultPlayer());
        assertEquals(1100L, outcome.failure().javaObservedTimeMs());
        assertEquals(1000L, outcome.failure().timeLimitMs());
    }

    private static final class FirstLegalPlayer implements Player {
        private final String id;

        private FirstLegalPlayer(String id) {
            this.id = id;
        }

        @Override
        public MoveSelection selectMove(TurnContext context) {
            return MoveSelection.success(context.legalMoves().getFirst());
        }

        @Override public String getParticipantId() { return id; }
        @Override public String getDisplayName() { return id; }
    }
}
