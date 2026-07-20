package com.example.othello.app;

import com.example.othello.cui.CuiApp;

/** CUI版オセロのエントリーポイントです。 */
public final class Main {
    private Main() {
    }

    public static void main(String[] args) {
        new CuiApp().runInteractive();
    }
}
