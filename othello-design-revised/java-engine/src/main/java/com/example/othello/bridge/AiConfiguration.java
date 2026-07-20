package com.example.othello.bridge;

import java.nio.file.Path;

/** Python AIへ渡す初期化設定です。AI種別ごとの必須・不要項目を検証します。 */
public record AiConfiguration(
        AiType aiType,
        long defaultTimeLimitMs,
        String tieBreakRule,
        String modelId,
        Path modelFile,
        String algorithmVersion,
        String featureVersion,
        Double epsilon,
        Long randomSeed) {

    public AiConfiguration {
        if (aiType == null) {
            throw new IllegalArgumentException("aiType is required");
        }
        if (defaultTimeLimitMs <= 0) {
            throw new IllegalArgumentException("defaultTimeLimitMs must be positive");
        }
        if (epsilon != null && (!Double.isFinite(epsilon) || epsilon < 0.0 || epsilon > 1.0)) {
            throw new IllegalArgumentException("epsilon must be finite and between 0 and 1");
        }

        switch (aiType) {
            case RANDOM -> {
                require(randomSeed != null, "RandomAI requires randomSeed");
                require(tieBreakRule == null && modelId == null && modelFile == null
                                && algorithmVersion == null && featureVersion == null && epsilon == null,
                        "RandomAI cannot contain greedy or model settings");
            }
            case GREEDY -> {
                require("COORDINATE_ORDER".equals(tieBreakRule),
                        "GreedyAI requires COORDINATE_ORDER");
                require(randomSeed == null && modelId == null && modelFile == null
                                && algorithmVersion == null && featureVersion == null && epsilon == null,
                        "GreedyAI cannot contain random or model settings");
            }
            case LINEAR_Q_LEARNING -> {
                require("COORDINATE_ORDER".equals(tieBreakRule),
                        "LinearQLearningAI requires COORDINATE_ORDER");
                require(notBlank(modelId) && modelFile != null && notBlank(algorithmVersion)
                                && notBlank(featureVersion) && epsilon != null && randomSeed != null,
                        "LinearQLearningAI requires all model, epsilon, and random settings");
            }
        }
    }

    public String aiName() {
        return switch (aiType) {
            case RANDOM -> "RandomAI";
            case GREEDY -> "GreedyAI";
            case LINEAR_Q_LEARNING -> "LinearQLearningAI";
        };
    }

    /**
     * 評価対局ごとのシードを反映した設定を返します。
     * Greedy AIは乱数を使わないため、元の設定をそのまま返します。
     */
    public AiConfiguration forGame(long gameSeed) {
        if (aiType == AiType.GREEDY) {
            return this;
        }
        return new AiConfiguration(
                aiType,
                defaultTimeLimitMs,
                tieBreakRule,
                modelId,
                modelFile,
                algorithmVersion,
                featureVersion,
                epsilon,
                gameSeed);
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new IllegalArgumentException(message);
        }
    }

    private static boolean notBlank(String value) {
        return value != null && !value.isBlank();
    }

    public enum AiType { RANDOM, GREEDY, LINEAR_Q_LEARNING }
}
