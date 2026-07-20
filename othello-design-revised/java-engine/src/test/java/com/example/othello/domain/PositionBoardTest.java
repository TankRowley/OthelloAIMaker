package com.example.othello.domain;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PositionBoardTest {
    @Test
    void convertsBetweenInternalAndExternalCoordinates() {
        assertEquals(new Position(3, 2), Position.parse("d3"));
        assertEquals("H8", new Position(7, 7).coordinate());
        assertThrows(IllegalArgumentException.class, () -> Position.parse("I1"));
        assertThrows(IllegalArgumentException.class, () -> new Position(-1, 0));
    }

    @Test
    void coordinateOrderIsRowFirstThenColumn() {
        List<Position> unsorted = List.of(Position.parse("A2"), Position.parse("H1"), Position.parse("A1"));
        assertEquals(List.of(Position.parse("A1"), Position.parse("H1"), Position.parse("A2")),
                unsorted.stream().sorted().toList());
    }

    @Test
    void boardCopiesAreIndependentValues() {
        Board initial = Board.initial();
        Board copy = initial.copy();

        assertNotSame(initial, copy);
        assertEquals(initial, copy);
        assertEquals(2, initial.count(Disc.BLACK));
        assertEquals(2, initial.count(Disc.WHITE));
        assertEquals(60, initial.emptyCount());
        assertEquals(List.of(
                "........", "........", "........", "...WB...",
                "...BW...", "........", "........", "........"), initial.toRows());
    }

    @Test
    void externalBoardRepresentationIsStrict() {
        assertThrows(IllegalArgumentException.class, () -> Board.fromRows(List.of("........")));
        assertThrows(IllegalArgumentException.class, () -> Board.fromRows(List.of(
                "........", "........", "........", "...XB...",
                "...BW...", "........", "........", "........")));
    }
}
