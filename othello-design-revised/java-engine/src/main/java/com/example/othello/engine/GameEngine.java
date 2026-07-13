package com.example.othello.engine;

import com.example.othello.domain.Board;
import com.example.othello.domain.Disc;
import com.example.othello.domain.Move;
import com.example.othello.domain.PlayerColor;
import com.example.othello.domain.Position;
import com.example.othello.domain.TurnContext;

import java.util.List;
import java.util.Objects;

/**
 * 1局の正式状態を管理します。
 *
 * <p>MOVE/PASSの適用点をこのクラスに集約し、不正な操作では状態を一切変更しません。</p>
 */
public final class GameEngine {
    private final RuleEngine ruleEngine;
    private Board board;
    private PlayerColor currentPlayer;
    private int consecutivePasses;
    private int eventIndex;
    private int moveNumber;
    private boolean gameOver;

    public GameEngine() {
        this(Board.initial(), PlayerColor.BLACK, new RuleEngine());
    }

    public GameEngine(Board board, PlayerColor currentPlayer) {
        this(board, currentPlayer, new RuleEngine(), 0);
    }

    public GameEngine(Board board, PlayerColor currentPlayer, RuleEngine ruleEngine) {
        this(board, currentPlayer, ruleEngine, 0);
    }

    public GameEngine(
            Board board,
            PlayerColor currentPlayer,
            RuleEngine ruleEngine,
            int initialMoveCount) {
        if (initialMoveCount < 0 || initialMoveCount > 60) {
            throw new IllegalArgumentException("initialMoveCount must be between 0 and 60");
        }
        this.board = Objects.requireNonNull(board, "board").copy();
        this.currentPlayer = Objects.requireNonNull(currentPlayer, "currentPlayer");
        this.ruleEngine = Objects.requireNonNull(ruleEngine, "ruleEngine");
        this.moveNumber = initialMoveCount;
        this.eventIndex = initialMoveCount;
        this.gameOver = board.isFull();
    }

    public List<Position> legalMoves() {
        return gameOver ? List.of() : ruleEngine.legalMoves(board, currentPlayer);
    }

    public Move applyMove(Position position) {
        ensureActive();
        Move move = ruleEngine.createMove(board, currentPlayer, position)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Illegal move for " + currentPlayer + ": " + position));

        board = board.apply(move);
        moveNumber++;
        eventIndex++;
        consecutivePasses = 0;
        currentPlayer = currentPlayer.opposite();
        gameOver = board.isFull();
        return move;
    }

    public void pass() {
        ensureActive();
        if (!ruleEngine.canPass(board, currentPlayer)) {
            throw new IllegalStateException("Cannot pass while a legal move exists");
        }

        consecutivePasses++;
        eventIndex++;
        currentPlayer = currentPlayer.opposite();
        gameOver = consecutivePasses >= 2 || board.isFull();
    }

    public TurnContext turnContext(String gameId, long timeLimitMs) {
        ensureActive();
        return new TurnContext(gameId, eventIndex, board, currentPlayer, legalMoves(), timeLimitMs);
    }

    public GameResult result() {
        if (!gameOver) {
            throw new IllegalStateException("The game has not ended");
        }
        int black = Math.toIntExact(board.count(Disc.BLACK));
        int white = Math.toIntExact(board.count(Disc.WHITE));
        GameResult.Winner winner = black == white
                ? GameResult.Winner.DRAW
                : black > white ? GameResult.Winner.BLACK : GameResult.Winner.WHITE;
        return new GameResult(
                winner,
                GameResult.ResultType.BOARD_RESULT,
                null,
                black,
                white,
                black - white,
                GameResult.EndReason.NORMAL,
                moveNumber,
                eventIndex);
    }

    public GameResult abnormalResult(
            GameResult.ResultType resultType,
            GameResult.EndReason endReason,
            PlayerColor faultPlayer) {
        if (resultType == GameResult.ResultType.BOARD_RESULT) {
            throw new IllegalArgumentException("Use result() for a board result");
        }
        int black = Math.toIntExact(board.count(Disc.BLACK));
        int white = Math.toIntExact(board.count(Disc.WHITE));
        GameResult.Winner winner = resultType == GameResult.ResultType.ABORTED
                ? GameResult.Winner.NONE
                : faultPlayer == PlayerColor.BLACK
                        ? GameResult.Winner.WHITE
                        : GameResult.Winner.BLACK;
        gameOver = true;
        return new GameResult(
                winner, resultType, faultPlayer, black, white, black - white,
                endReason, moveNumber, eventIndex);
    }

    public Board board() {
        return board.copy();
    }

    public PlayerColor currentPlayer() {
        return currentPlayer;
    }

    public int consecutivePasses() {
        return consecutivePasses;
    }

    public int eventIndex() {
        return eventIndex;
    }

    public int moveNumber() {
        return moveNumber;
    }

    public boolean isGameOver() {
        return gameOver;
    }

    private void ensureActive() {
        if (gameOver) {
            throw new IllegalStateException("The game has already ended");
        }
    }
}
