package com.example.othello.domain;

import java.util.List;
import java.util.Objects;

/** Javaのルールエンジンが検証した着手です。 */
public record Move(PlayerColor playerColor, Position position, List<Position> flippedPositions) {
    public Move {
        Objects.requireNonNull(playerColor, "playerColor");
        Objects.requireNonNull(position, "position");
        Objects.requireNonNull(flippedPositions, "flippedPositions");
        if (flippedPositions.isEmpty()) {
            throw new IllegalArgumentException("A legal move must flip at least one disc");
        }
        flippedPositions = flippedPositions.stream().sorted().toList();
    }
}
