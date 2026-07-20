package com.example.othello.domain;

public enum Disc {
    BLACK('B'),
    WHITE('W'),
    EMPTY('.');

    private final char symbol;

    Disc(char symbol) {
        this.symbol = symbol;
    }

    public char symbol() {
        return symbol;
    }

    public static Disc fromSymbol(char symbol) {
        return switch (symbol) {
            case 'B' -> BLACK;
            case 'W' -> WHITE;
            case '.' -> EMPTY;
            default -> throw new IllegalArgumentException("Unknown disc symbol: " + symbol);
        };
    }
}
