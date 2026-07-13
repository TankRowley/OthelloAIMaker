package com.example.othello.domain;

public enum PlayerColor {
    BLACK,
    WHITE;

    public PlayerColor opposite() {
        return this == BLACK ? WHITE : BLACK;
    }

    public Disc disc() {
        return this == BLACK ? Disc.BLACK : Disc.WHITE;
    }
}
