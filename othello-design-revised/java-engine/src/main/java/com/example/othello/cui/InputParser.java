package com.example.othello.cui;

import com.example.othello.domain.Position;

import java.util.Optional;

/** CUI文字列を盤面座標へ安全に変換します。 */
public final class InputParser {
    public Optional<Position> parsePosition(String input) {
        if (input == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(Position.parse(input));
        } catch (IllegalArgumentException ignored) {
            return Optional.empty();
        }
    }
}
