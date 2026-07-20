package com.example.othello.cui;

import com.example.othello.domain.Board;
import com.example.othello.domain.Position;

import java.util.List;
import java.util.stream.Collectors;

/** 盤面と座標を、学習時にも追いやすい固定形式で描画します。 */
public final class BoardRenderer {
    public String render(Board board) {
        StringBuilder result = new StringBuilder("    A B C D E F G H\n");
        List<String> rows = board.toRows();
        for (int row = 0; row < Board.SIZE; row++) {
            result.append("%d | ".formatted(row + 1));
            for (int column = 0; column < Board.SIZE; column++) {
                result.append(rows.get(row).charAt(column));
                if (column < Board.SIZE - 1) {
                    result.append(' ');
                }
            }
            result.append(" | %d%n".formatted(row + 1));
        }
        result.append("    A B C D E F G H");
        return result.toString();
    }

    public String renderLegalMoves(List<Position> legalMoves) {
        return legalMoves.stream()
                .map(Position::coordinate)
                .collect(Collectors.joining(", "));
    }
}
