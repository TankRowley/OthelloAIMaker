package com.example.othello.engine;

import com.example.othello.domain.Board;
import com.example.othello.domain.Disc;
import com.example.othello.domain.Move;
import com.example.othello.domain.PlayerColor;
import com.example.othello.domain.Position;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RuleEngineTest {
    private final RuleEngine rules = new RuleEngine();

    @Test
    void initialLegalMovesUseCoordinateOrder() {
        assertEquals(
                List.of("D3", "C4", "F5", "E6"),
                rules.legalMoves(Board.initial(), PlayerColor.BLACK).stream()
                        .map(Position::coordinate).toList());
        assertEquals(
                List.of("E3", "F4", "C5", "D6"),
                rules.legalMoves(Board.initial(), PlayerColor.WHITE).stream()
                        .map(Position::coordinate).toList());
    }

    @Test
    void oneMoveCanFlipAllEightDirections() {
        Board board = Board.fromRows(List.of(
                "........",
                ".B.B.B..",
                "..WWW...",
                ".BW.WB..",
                "..WWW...",
                ".B.B.B..",
                "........",
                "........"));

        Move move = rules.createMove(board, PlayerColor.BLACK, Position.parse("D4")).orElseThrow();

        assertEquals(
                List.of("C3", "D3", "E3", "C4", "E4", "C5", "D5", "E5"),
                move.flippedPositions().stream().map(Position::coordinate).toList());
        Board changed = board.apply(move);
        assertEquals(17, changed.count(Disc.BLACK));
        assertEquals(0, changed.count(Disc.WHITE));
    }

    @Test
    void occupiedAndUnboundedLinesAreIllegal() {
        assertTrue(rules.createMove(Board.initial(), PlayerColor.BLACK, Position.parse("D4")).isEmpty());
        assertTrue(rules.flippedPositions(
                Board.fromRows(List.of(
                        "W.......", "........", "........", "........",
                        "........", "........", "........", "........")),
                PlayerColor.BLACK,
                Position.parse("B1")).isEmpty());
    }

    @Test
    void passAndGameOverCandidatesAreDerivedWithoutChangingBoard() {
        Board board = Board.fromRows(List.of(
                ".BWWWWWW", "WWWWWWWW", "WWWWWWWW", "WWWWWWWW",
                "WWWWWWWW", "WWWWWWWW", "WWWWWWWW", "WWWWWWWW"));

        assertTrue(rules.canPass(board, PlayerColor.BLACK));
        assertFalse(rules.canPass(board, PlayerColor.WHITE));
        assertFalse(rules.isGameOverCandidate(board));
        assertEquals(".BWWWWWW", board.toRows().getFirst());
    }
}
