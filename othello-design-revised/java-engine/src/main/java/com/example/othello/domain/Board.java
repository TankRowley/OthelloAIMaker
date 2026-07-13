package com.example.othello.domain;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * 8×8盤面を保持する値オブジェクトです。
 *
 * <p>盤面の変更は常に新しい {@code Board} を返します。これにより、AIへ渡した盤面コピーが
 * 対局進行中に変化する事故を防ぎます。合法性の判定は {@code RuleEngine} の責務です。</p>
 */
public final class Board {
    public static final int SIZE = Position.BOARD_SIZE;
    private static final List<String> INITIAL_ROWS = List.of(
            "........",
            "........",
            "........",
            "...WB...",
            "...BW...",
            "........",
            "........",
            "........");

    private final Disc[][] cells;

    private Board(Disc[][] cells) {
        this.cells = deepCopy(cells);
    }

    public static Board initial() {
        return fromRows(INITIAL_ROWS);
    }

    public static Board empty() {
        Disc[][] cells = new Disc[SIZE][SIZE];
        for (Disc[] row : cells) {
            Arrays.fill(row, Disc.EMPTY);
        }
        return new Board(cells);
    }

    public static Board fromRows(List<String> rows) {
        Objects.requireNonNull(rows, "rows");
        if (rows.size() != SIZE) {
            throw new IllegalArgumentException("Board must contain exactly 8 rows");
        }

        Disc[][] cells = new Disc[SIZE][SIZE];
        for (int row = 0; row < SIZE; row++) {
            String value = Objects.requireNonNull(rows.get(row), "row " + row);
            if (value.length() != SIZE) {
                throw new IllegalArgumentException("Each board row must contain exactly 8 characters");
            }
            for (int column = 0; column < SIZE; column++) {
                cells[row][column] = Disc.fromSymbol(value.charAt(column));
            }
        }
        return new Board(cells);
    }

    public Disc get(Position position) {
        Objects.requireNonNull(position, "position");
        return cells[position.row()][position.column()];
    }

    public Board apply(Move move) {
        Objects.requireNonNull(move, "move");
        if (get(move.position()) != Disc.EMPTY) {
            throw new IllegalArgumentException("Move destination is not empty: " + move.position());
        }

        Disc[][] changed = deepCopy(cells);
        Disc playerDisc = move.playerColor().disc();
        changed[move.position().row()][move.position().column()] = playerDisc;
        for (Position flipped : move.flippedPositions()) {
            changed[flipped.row()][flipped.column()] = playerDisc;
        }
        return new Board(changed);
    }

    public Board copy() {
        return new Board(cells);
    }

    public long count(Disc disc) {
        Objects.requireNonNull(disc, "disc");
        return Arrays.stream(cells)
                .flatMap(Arrays::stream)
                .filter(disc::equals)
                .count();
    }

    public int emptyCount() {
        return Math.toIntExact(count(Disc.EMPTY));
    }

    public boolean isFull() {
        return emptyCount() == 0;
    }

    public List<String> toRows() {
        return Arrays.stream(cells)
                .map(row -> {
                    StringBuilder builder = new StringBuilder(SIZE);
                    Arrays.stream(row).forEach(disc -> builder.append(disc.symbol()));
                    return builder.toString();
                })
                .toList();
    }

    private static Disc[][] deepCopy(Disc[][] source) {
        Disc[][] result = new Disc[SIZE][SIZE];
        for (int row = 0; row < SIZE; row++) {
            result[row] = Arrays.copyOf(source[row], SIZE);
        }
        return result;
    }

    @Override
    public boolean equals(Object object) {
        return object instanceof Board other && Arrays.deepEquals(cells, other.cells);
    }

    @Override
    public int hashCode() {
        return Arrays.deepHashCode(cells);
    }

    @Override
    public String toString() {
        return String.join(System.lineSeparator(), toRows());
    }
}
