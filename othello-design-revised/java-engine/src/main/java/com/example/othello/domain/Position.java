package com.example.othello.domain;

import java.util.Locale;
import java.util.Objects;

/**
 * 盤上の1マスを表します。
 * 内部座標は0始まり、外部座標は {@code A1} から {@code H8} です。
 */
public record Position(int column, int row) implements Comparable<Position> {
    public static final int BOARD_SIZE = 8;

    public Position {
        if (!isInside(column, row)) {
            throw new IllegalArgumentException(
                    "Position must be inside the board: column=" + column + ", row=" + row);
        }
    }

    public static Position parse(String coordinate) {
        Objects.requireNonNull(coordinate, "coordinate");
        String normalized = coordinate.trim().toUpperCase(Locale.ROOT);
        if (!normalized.matches("[A-H][1-8]")) {
            throw new IllegalArgumentException("Coordinate must be A1 through H8: " + coordinate);
        }
        return new Position(normalized.charAt(0) - 'A', normalized.charAt(1) - '1');
    }

    public static boolean isInside(int column, int row) {
        return column >= 0 && column < BOARD_SIZE && row >= 0 && row < BOARD_SIZE;
    }

    public String coordinate() {
        return "%c%d".formatted('A' + column, row + 1);
    }

    @Override
    public int compareTo(Position other) {
        int rowComparison = Integer.compare(row, other.row);
        return rowComparison != 0 ? rowComparison : Integer.compare(column, other.column);
    }

    @Override
    public String toString() {
        return coordinate();
    }
}
