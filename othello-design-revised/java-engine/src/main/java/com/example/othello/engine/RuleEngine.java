package com.example.othello.engine;

import com.example.othello.domain.Board;
import com.example.othello.domain.Disc;
import com.example.othello.domain.Move;
import com.example.othello.domain.PlayerColor;
import com.example.othello.domain.Position;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** 盤面を変更せず、オセロの合法手と反転位置だけを計算します。 */
public final class RuleEngine {
    private static final int[][] DIRECTIONS = {
            {-1, -1}, {0, -1}, {1, -1},
            {-1, 0},            {1, 0},
            {-1, 1},  {0, 1},  {1, 1}
    };

    public List<Position> legalMoves(Board board, PlayerColor player) {
        Objects.requireNonNull(board, "board");
        Objects.requireNonNull(player, "player");

        List<Position> positions = new ArrayList<>();
        for (int row = 0; row < Board.SIZE; row++) {
            for (int column = 0; column < Board.SIZE; column++) {
                Position candidate = new Position(column, row);
                if (!flippedPositions(board, player, candidate).isEmpty()) {
                    positions.add(candidate);
                }
            }
        }
        return List.copyOf(positions);
    }

    public List<Position> flippedPositions(Board board, PlayerColor player, Position position) {
        Objects.requireNonNull(board, "board");
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(position, "position");
        if (board.get(position) != Disc.EMPTY) {
            return List.of();
        }

        List<Position> flipped = new ArrayList<>();
        for (int[] direction : DIRECTIONS) {
            flipped.addAll(flippedInDirection(board, player, position, direction[0], direction[1]));
        }
        return flipped.stream().sorted().toList();
    }

    public Optional<Move> createMove(Board board, PlayerColor player, Position position) {
        List<Position> flipped = flippedPositions(board, player, position);
        return flipped.isEmpty()
                ? Optional.empty()
                : Optional.of(new Move(player, position, flipped));
    }

    public boolean canPass(Board board, PlayerColor player) {
        return legalMoves(board, player).isEmpty();
    }

    public boolean isGameOverCandidate(Board board) {
        return board.isFull()
                || (canPass(board, PlayerColor.BLACK) && canPass(board, PlayerColor.WHITE));
    }

    private List<Position> flippedInDirection(
            Board board, PlayerColor player, Position origin, int columnStep, int rowStep) {
        List<Position> candidates = new ArrayList<>();
        int column = origin.column() + columnStep;
        int row = origin.row() + rowStep;
        Disc own = player.disc();
        Disc opponent = player.opposite().disc();

        while (Position.isInside(column, row)) {
            Position current = new Position(column, row);
            Disc disc = board.get(current);
            if (disc == opponent) {
                candidates.add(current);
            } else if (disc == own) {
                return candidates.isEmpty() ? List.of() : candidates;
            } else {
                return List.of();
            }
            column += columnStep;
            row += rowStep;
        }
        return List.of();
    }
}
