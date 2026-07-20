package com.example.othello.engine;

import com.example.othello.domain.Board;
import com.example.othello.domain.Disc;
import com.example.othello.domain.Move;
import com.example.othello.domain.PlayerColor;
import com.example.othello.domain.Position;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Files;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SharedRuleCasesTest {
    @TestFactory
    Stream<DynamicTest> javaReadsTheSharedRuleCases() throws IOException {
        JsonNode cases = new ObjectMapper().readTree(sharedCases().toFile()).path("cases");
        return java.util.stream.StreamSupport.stream(cases.spliterator(), false)
                .map(testCase -> DynamicTest.dynamicTest(
                        testCase.path("caseId").asText(), () -> verify(testCase)));
    }

    private void verify(JsonNode testCase) {
        String caseType = testCase.path("caseType").asText();
        if ("OPENING_REPLAY".equals(caseType)) {
            verifyOpeningReplay(testCase);
            return;
        }

        Board board = Board.fromRows(stringList(testCase.path("boardBefore")));
        PlayerColor player = PlayerColor.valueOf(testCase.path("player").asText());
        RuleEngine rules = new RuleEngine();
        switch (caseType) {
            case "LEGAL_MOVES" -> verifyLegalMoves(testCase, board, player, rules);
            case "APPLY_MOVE" -> verifyApplyMove(testCase, board, player, rules);
            case "PASS" -> verifyPass(testCase, board, player, rules);
            case "GAME_OVER" -> verifyGameOver(testCase, board, player);
            default -> throw new AssertionError(
                    "Unknown shared caseType: " + caseType);
        }
    }

    private void verifyLegalMoves(
            JsonNode testCase, Board board, PlayerColor player, RuleEngine rules) {
        assertEquals(
                stringList(testCase.path("expectedLegalMoves")),
                rules.legalMoves(board, player).stream().map(Position::coordinate).toList());
        assertCountsIfPresent(testCase, board);
        assertBooleanIfPresent(testCase, "expectedGameOver", rules.isGameOverCandidate(board));
    }

    private void verifyApplyMove(
            JsonNode testCase, Board board, PlayerColor player, RuleEngine rules) {
        if (testCase.path("expectedLegalMoves").isArray()) {
            assertEquals(
                    stringList(testCase.path("expectedLegalMoves")),
                    rules.legalMoves(board, player).stream().map(Position::coordinate).toList());
        }
        Position position = Position.parse(testCase.path("move").asText());
        boolean expectedLegal = !testCase.has("expectedMoveLegal")
                || testCase.path("expectedMoveLegal").asBoolean();
        if (!expectedLegal) {
            assertTrue(rules.createMove(board, player, position).isEmpty());
            return;
        }

        Move move = rules.createMove(board, player, position).orElseThrow();
        assertEquals(
                stringList(testCase.path("expectedFlippedPositions")),
                move.flippedPositions().stream().map(Position::coordinate).toList());
        GameEngine game = new GameEngine(board, player);
        game.applyMove(position);
        assertEquals(stringList(testCase.path("expectedBoardAfter")), game.board().toRows());
        assertTextIfPresent(testCase, "expectedNextPlayer", game.currentPlayer().name());
        assertCountsIfPresent(testCase, game.board());
        assertBooleanIfPresent(testCase, "expectedGameOver", game.isGameOver());
    }

    private void verifyPass(
            JsonNode testCase, Board board, PlayerColor player, RuleEngine rules) {
        assertTrue(rules.legalMoves(board, player).isEmpty());
        GameEngine game = new GameEngine(board, player);
        game.pass();
        assertEquals(board, game.board());
        assertTextIfPresent(testCase, "expectedNextPlayer", game.currentPlayer().name());
        assertBooleanIfPresent(testCase, "expectedPass", true);
        assertBooleanIfPresent(testCase, "expectedGameOver", game.isGameOver());
        assertCountsIfPresent(testCase, game.board());
    }

    private void verifyGameOver(JsonNode testCase, Board board, PlayerColor player) {
        GameEngine game = new GameEngine(board, player);
        int passLimit = 2;
        while (!game.isGameOver() && game.legalMoves().isEmpty() && passLimit-- > 0) {
            game.pass();
        }
        assertTrue(game.isGameOver());
        assertBooleanIfPresent(testCase, "expectedGameOver", true);
        assertCountsIfPresent(testCase, game.board());
        if (testCase.hasNonNull("expectedWinner")) {
            assertEquals(testCase.path("expectedWinner").asText(), game.result().winner().name());
        }
    }

    private void verifyOpeningReplay(JsonNode testCase) {
        GameEngine game = new GameEngine();
        for (String coordinate : stringList(testCase.path("moveSequence"))) {
            while (!game.isGameOver() && game.legalMoves().isEmpty()) {
                game.pass();
            }
            assertFalse(game.isGameOver());
            game.applyMove(Position.parse(coordinate));
        }
        assertEquals(stringList(testCase.path("expectedBoardAfter")), game.board().toRows());
        assertTextIfPresent(testCase, "expectedNextPlayer", game.currentPlayer().name());
        assertCountsIfPresent(testCase, game.board());
        if (testCase.has("expectedMoveCount")) {
            assertEquals(testCase.path("expectedMoveCount").asInt(), game.moveNumber());
        }
    }

    private void assertCountsIfPresent(JsonNode testCase, Board board) {
        if (testCase.has("expectedBlackCount")) {
            assertEquals(testCase.path("expectedBlackCount").asLong(), board.count(Disc.BLACK));
        }
        if (testCase.has("expectedWhiteCount")) {
            assertEquals(testCase.path("expectedWhiteCount").asLong(), board.count(Disc.WHITE));
        }
    }

    private void assertTextIfPresent(JsonNode testCase, String field, String actual) {
        if (testCase.hasNonNull(field)) {
            assertEquals(testCase.path(field).asText(), actual);
        }
    }

    private void assertBooleanIfPresent(JsonNode testCase, String field, boolean actual) {
        if (testCase.has(field)) {
            assertEquals(testCase.path(field).asBoolean(), actual);
        }
    }

    private Path sharedCases() {
        Path formalCases = Path.of("..", "shared-tests", "rule-cases.json");
        return Files.exists(formalCases)
                ? formalCases
                : Path.of("..", "shared-tests", "rule-cases.example.json");
    }

    private List<String> stringList(JsonNode array) {
        return java.util.stream.StreamSupport.stream(array.spliterator(), false)
                .map(JsonNode::asText)
                .toList();
    }
}
