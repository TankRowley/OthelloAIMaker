package com.example.othello.cui;

import com.example.othello.bridge.AiConfiguration;
import com.example.othello.bridge.PythonAiClient;
import com.example.othello.bridge.dto.AiGameOverRequest;
import com.example.othello.bridge.dto.AiInitializeRequest;
import com.example.othello.domain.PlayerColor;
import com.example.othello.domain.TurnContext;
import com.example.othello.engine.GameEngine;
import com.example.othello.engine.GameResult;
import com.example.othello.player.HumanPlayer;
import com.example.othello.player.MoveSelection;
import com.example.othello.player.Player;
import com.example.othello.player.PythonAiPlayer;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/** Javaだけで完結するCUI対局を進行します。 */
public final class CuiApp {
    private static final String PROTOCOL_VERSION = "1.1";
    private static final long HUMAN_TURN_LIMIT_MS = Duration.ofDays(1).toMillis();
    private static final long JAVA_GRACE_TIME_MS = 100;
    private static final Duration INITIALIZE_TIMEOUT = Duration.ofSeconds(3);
    private static final Duration SHUTDOWN_TIMEOUT = Duration.ofSeconds(1);

    private final BoardRenderer renderer;
    private final BufferedReader reader;
    private final PrintStream output;

    public CuiApp() {
        this(
                new BoardRenderer(),
                new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8)),
                System.out);
    }

    public CuiApp(BoardRenderer renderer, PrintStream output) {
        this(
                renderer,
                new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8)),
                output);
    }

    public CuiApp(BoardRenderer renderer, BufferedReader reader, PrintStream output) {
        this.renderer = Objects.requireNonNull(renderer, "renderer");
        this.reader = Objects.requireNonNull(reader, "reader");
        this.output = Objects.requireNonNull(output, "output");
    }

    /** 対戦形式とAI設定を対話的に選択して1局実行します。 */
    public GameResult runInteractive() {
        output.println("=== Java Othello ===");
        output.println("1: 人間 vs 人間");
        output.println("2: 人間 vs AI");
        output.println("3: AI vs AI");
        int mode = readInteger("対戦形式を選択してください: ", 1, 3);

        return switch (mode) {
            case 1 -> runHumanGame();
            case 2 -> {
                int humanColor = readInteger("人間の色 (1: BLACK, 2: WHITE): ", 1, 2);
                Player ai = createAiPlayer("ai-1", "AI");
                Player human = new HumanPlayer("human", "人間", reader, output);
                yield humanColor == 1 ? runGame(human, ai) : runGame(ai, human);
            }
            case 3 -> runGame(createAiPlayer("ai-1", "AI 1"), createAiPlayer("ai-2", "AI 2"));
            default -> throw new IllegalStateException("Unexpected mode: " + mode);
        };
    }

    public GameResult runHumanGame() {
        return runGame(
                new HumanPlayer("human-black", "黒プレイヤー", reader, output),
                new HumanPlayer("human-white", "白プレイヤー", reader, output));
    }

    public GameResult runGame(Player blackPlayer, Player whitePlayer) {
        Objects.requireNonNull(blackPlayer, "blackPlayer");
        Objects.requireNonNull(whitePlayer, "whitePlayer");
        if (blackPlayer.getParticipantId().equals(whitePlayer.getParticipantId())) {
            throw new IllegalArgumentException("Participant IDs must be unique");
        }

        Map<PlayerColor, Player> players = Map.of(
                PlayerColor.BLACK, blackPlayer,
                PlayerColor.WHITE, whitePlayer);
        GameEngine engine = new GameEngine();
        String gameId = "play-" + UUID.randomUUID();
        GameResult result;

        try {
            initializeIfNeeded(blackPlayer, gameId, PlayerColor.BLACK);
            initializeIfNeeded(whitePlayer, gameId, PlayerColor.WHITE);

            while (!engine.isGameOver()) {
                output.println();
                output.println(renderer.render(engine.board()));
                output.println("手番: " + colorLabel(engine.currentPlayer()));

                if (engine.legalMoves().isEmpty()) {
                    output.println("合法手がないためPASSします。");
                    engine.pass();
                    continue;
                }

                output.println("合法手: " + renderer.renderLegalMoves(engine.legalMoves()));
                Player current = players.get(engine.currentPlayer());
                TurnContext context = engine.turnContext(gameId, turnLimit(current));
                MoveSelection selection = current.selectMove(context);
                if (selection.status() != MoveSelection.Status.SUCCESS) {
                    result = engine.abnormalResult(
                            GameResult.ResultType.FORFEIT,
                            failureReason(selection),
                            engine.currentPlayer());
                    renderResult(result);
                    notifyGameOver(players, gameId, result);
                    return result;
                }
                if (!engine.legalMoves().contains(selection.position())) {
                    result = engine.abnormalResult(
                            GameResult.ResultType.FORFEIT,
                            GameResult.EndReason.ILLEGAL_MOVE,
                            engine.currentPlayer());
                    renderResult(result);
                    notifyGameOver(players, gameId, result);
                    return result;
                }
                engine.applyMove(selection.position());
            }

            result = engine.result();
            output.println();
            output.println(renderer.render(engine.board()));
            renderResult(result);
            notifyGameOver(players, gameId, result);
            return result;
        } catch (RuntimeException exception) {
            output.println("AIの初期化または通信に失敗しました: " + exception.getMessage());
            result = engine.abnormalResult(
                    GameResult.ResultType.ABORTED,
                    GameResult.EndReason.INITIALIZATION_ERROR,
                    null);
            renderResult(result);
            return result;
        } finally {
            shutdownIfNeeded(blackPlayer);
            shutdownIfNeeded(whitePlayer);
        }
    }

    private PythonAiPlayer createAiPlayer(String participantId, String displayName) {
        output.println();
        output.println(displayName + " の設定");
        int aiType = readInteger("AI種別 (1: Random, 2: Greedy, 3: Linear Q-learning): ", 1, 3);
        long timeLimitMs = readLong("1手の制限時間(ms): ", 1);
        AiConfiguration configuration;
        if (aiType == 1) {
            configuration = new AiConfiguration(
                    AiConfiguration.AiType.RANDOM, timeLimitMs, null,
                    null, null, null, null, null,
                    readLong("randomSeed: ", Long.MIN_VALUE));
        } else if (aiType == 2) {
            configuration = new AiConfiguration(
                    AiConfiguration.AiType.GREEDY, timeLimitMs, "COORDINATE_ORDER",
                    null, null, null, null, null, null);
        } else {
            String modelId = readText("modelId: ");
            Path modelFile = Path.of(readText("model.json のパス: "));
            String algorithmVersion = readText("algorithmVersion (例: ql-linear-v2): ");
            String featureVersion = readText("featureVersion (例: q-feature-v2): ");
            double epsilon = readDouble("epsilon (0.0～1.0): ", 0.0, 1.0);
            long seed = readLong("randomSeed: ", Long.MIN_VALUE);
            configuration = new AiConfiguration(
                    AiConfiguration.AiType.LINEAR_Q_LEARNING, timeLimitMs, "COORDINATE_ORDER",
                    modelId, modelFile, algorithmVersion, featureVersion, epsilon, seed);
        }

        String pythonExecutable = readText("Python実行ファイル (例: python): ");
        String runnerFile = readText("ai_runner.py のパス: ");
        PythonAiClient client = PythonAiClient.start(
                List.of(pythonExecutable, runnerFile), PROTOCOL_VERSION);
        return new PythonAiPlayer(
                participantId, displayName, PROTOCOL_VERSION, configuration, client, JAVA_GRACE_TIME_MS);
    }

    private void initializeIfNeeded(Player player, String gameId, PlayerColor color) {
        if (player instanceof PythonAiPlayer pythonPlayer) {
            pythonPlayer.initialize(gameId, color, AiInitializeRequest.Mode.PLAY, INITIALIZE_TIMEOUT);
        }
    }

    private void notifyGameOver(Map<PlayerColor, Player> players, String gameId, GameResult result) {
        for (Player player : players.values()) {
            if (player instanceof PythonAiPlayer pythonPlayer && pythonPlayer.client().isAlive()) {
                try {
                    String requestId = pythonPlayer.client().nextRequestId();
                    pythonPlayer.client().gameOver(
                            AiGameOverRequest.create(
                                    pythonPlayer.protocolVersion(), requestId, gameId, result),
                            SHUTDOWN_TIMEOUT);
                } catch (RuntimeException exception) {
                    output.println("game_over通知に失敗しました: " + exception.getMessage());
                }
            }
        }
    }

    private void shutdownIfNeeded(Player player) {
        if (player instanceof PythonAiPlayer pythonPlayer) {
            try {
                if (pythonPlayer.client().isAlive()) {
                    pythonPlayer.client().shutdown(SHUTDOWN_TIMEOUT);
                }
            } catch (RuntimeException exception) {
                output.println("AIプロセスの終了に失敗しました: " + exception.getMessage());
            } finally {
                pythonPlayer.close();
            }
        }
    }

    private long turnLimit(Player player) {
        return player instanceof PythonAiPlayer pythonPlayer
                ? pythonPlayer.configuration().defaultTimeLimitMs()
                : HUMAN_TURN_LIMIT_MS;
    }

    private GameResult.EndReason failureReason(MoveSelection selection) {
        if ("ILLEGAL_MOVE".equals(selection.errorCode())) {
            return GameResult.EndReason.ILLEGAL_MOVE;
        }
        return switch (selection.status()) {
            case TIMEOUT -> GameResult.EndReason.TIMEOUT;
            case PROCESS_ERROR -> GameResult.EndReason.PROCESS_ERROR;
            case PROTOCOL_ERROR -> GameResult.EndReason.COMMUNICATION_ERROR;
            case AI_INTERNAL_ERROR -> GameResult.EndReason.AI_INTERNAL_ERROR;
            case SUCCESS -> throw new IllegalArgumentException("SUCCESS is not a failure");
        };
    }

    private int readInteger(String prompt, int minimum, int maximum) {
        while (true) {
            try {
                long value = readLong(prompt, minimum);
                if (value <= maximum) {
                    return Math.toIntExact(value);
                }
            } catch (ArithmeticException ignored) {
            }
            output.printf("%d～%dの整数を入力してください。%n", minimum, maximum);
        }
    }

    private long readLong(String prompt, long minimum) {
        while (true) {
            try {
                long value = Long.parseLong(readText(prompt));
                if (value >= minimum) {
                    return value;
                }
            } catch (NumberFormatException ignored) {
            }
            output.printf("%d以上の整数を入力してください。%n", minimum);
        }
    }

    private double readDouble(String prompt, double minimum, double maximum) {
        while (true) {
            try {
                double value = Double.parseDouble(readText(prompt));
                if (Double.isFinite(value) && value >= minimum && value <= maximum) {
                    return value;
                }
            } catch (NumberFormatException ignored) {
            }
            output.printf("%.1f～%.1fの数値を入力してください。%n", minimum, maximum);
        }
    }

    private String readText(String prompt) {
        while (true) {
            output.print(prompt);
            try {
                String value = reader.readLine();
                if (value == null) {
                    throw new IllegalStateException("入力が終了しました");
                }
                if (!value.isBlank()) {
                    return value.trim();
                }
            } catch (IOException exception) {
                throw new IllegalStateException("入力を読み取れません", exception);
            }
            output.println("空でない値を入力してください。");
        }
    }

    private void renderResult(GameResult result) {
        output.println("対局終了: " + result.endReason());
        output.printf("黒 %d - %d 白%n", result.blackCount(), result.whiteCount());
        output.println("勝者: " + result.winner());
    }

    private String colorLabel(PlayerColor color) {
        return color == PlayerColor.BLACK ? "BLACK (黒)" : "WHITE (白)";
    }
}
