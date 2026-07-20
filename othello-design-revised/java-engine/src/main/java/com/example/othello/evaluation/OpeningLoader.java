package com.example.othello.evaluation;

import com.example.othello.domain.Board;
import com.example.othello.domain.PlayerColor;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** log-schema.md の開幕局面ファイルを読み、型付きの評価局面へ変換します。 */
public final class OpeningLoader {
    private final ObjectMapper objectMapper = new ObjectMapper();

    public OpeningSet load(Path file) {
        try {
            JsonNode root = objectMapper.readTree(file.toFile());
            String openingSetId = requiredText(root, "openingSetId");
            EvaluationConfig.EvaluationPurpose purpose = EvaluationConfig.EvaluationPurpose.valueOf(
                    requiredText(root, "setPurpose"));
            JsonNode positions = root.path("positions");
            if (!positions.isArray() || positions.isEmpty()) {
                throw new IllegalArgumentException("positions must be a non-empty array");
            }

            List<EvaluationConfig.Opening> openings = new ArrayList<>();
            for (JsonNode position : positions) {
                List<String> rows = stringArray(position.path("board"), "board", 8);
                List<String> moveSequence = stringArray(
                        position.path("moveSequence"), "moveSequence", null);
                openings.add(new EvaluationConfig.Opening(
                        requiredText(position, "openingId"),
                        Board.fromRows(rows),
                        PlayerColor.valueOf(requiredText(position, "nextPlayer")),
                        requiredInteger(position, "initialMoveCount"),
                        requiredLong(position, "generationSeed"),
                        moveSequence,
                        purpose));
            }
            return new OpeningSet(openingSetId, purpose, List.copyOf(openings));
        } catch (IOException exception) {
            throw new IllegalArgumentException("Could not read opening set: " + file, exception);
        }
    }

    private String requiredText(JsonNode parent, String field) {
        JsonNode value = parent.get(field);
        if (value == null || !value.isTextual() || value.textValue().isBlank()) {
            throw new IllegalArgumentException(field + " must be a non-blank string");
        }
        return value.textValue();
    }

    private int requiredInteger(JsonNode parent, String field) {
        JsonNode value = parent.get(field);
        if (value == null || !value.isIntegralNumber() || !value.canConvertToInt()) {
            throw new IllegalArgumentException(field + " must be an integer");
        }
        return value.intValue();
    }

    private long requiredLong(JsonNode parent, String field) {
        JsonNode value = parent.get(field);
        if (value == null || !value.isIntegralNumber() || !value.canConvertToLong()) {
            throw new IllegalArgumentException(field + " must be an integer");
        }
        return value.longValue();
    }

    private List<String> stringArray(JsonNode value, String field, Integer expectedSize) {
        if (!value.isArray() || (expectedSize != null && value.size() != expectedSize)) {
            throw new IllegalArgumentException(field + " has an invalid array size");
        }
        List<String> result = new ArrayList<>();
        value.forEach(element -> {
            if (!element.isTextual()) {
                throw new IllegalArgumentException(field + " must contain only strings");
            }
            result.add(element.textValue());
        });
        return List.copyOf(result);
    }

    public record OpeningSet(
            String openingSetId,
            EvaluationConfig.EvaluationPurpose setPurpose,
            List<EvaluationConfig.Opening> openings) {
    }
}
