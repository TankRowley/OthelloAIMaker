package com.example.othello.player;

import com.example.othello.cui.InputParser;
import com.example.othello.domain.Position;
import com.example.othello.domain.TurnContext;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.Optional;

/** 標準的なCUI入力を行う人間プレイヤーです。 */
public final class HumanPlayer implements Player {
    private final String participantId;
    private final String displayName;
    private final BufferedReader reader;
    private final PrintStream output;
    private final InputParser inputParser;

    public HumanPlayer(String participantId, String displayName) {
        this(
                participantId,
                displayName,
                new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8)),
                System.out);
    }

    public HumanPlayer(
            String participantId,
            String displayName,
            BufferedReader reader,
            PrintStream output) {
        if (participantId == null || participantId.isBlank()) {
            throw new IllegalArgumentException("participantId must not be blank");
        }
        if (displayName == null || displayName.isBlank()) {
            throw new IllegalArgumentException("displayName must not be blank");
        }
        this.participantId = participantId;
        this.displayName = displayName;
        this.reader = Objects.requireNonNull(reader, "reader");
        this.output = Objects.requireNonNull(output, "output");
        this.inputParser = new InputParser();
    }

    @Override
    public MoveSelection selectMove(TurnContext context) {
        while (true) {
            output.printf("%s の手を入力してください (例: D3): ", displayName);
            try {
                Optional<Position> parsed = inputParser.parsePosition(reader.readLine());
                if (parsed.isEmpty()) {
                    output.println("入力形式が正しくありません。A1～H8で入力してください。");
                    continue;
                }
                if (!context.legalMoves().contains(parsed.get())) {
                    output.println("その手は着手できません。合法手から選んでください。");
                    continue;
                }
                return MoveSelection.success(parsed.get());
            } catch (IOException exception) {
                return MoveSelection.failure(
                        MoveSelection.Status.PROTOCOL_ERROR,
                        "INPUT_ERROR",
                        exception.getMessage(),
                        0);
            }
        }
    }

    @Override
    public String getParticipantId() {
        return participantId;
    }

    @Override
    public String getDisplayName() {
        return displayName;
    }
}
