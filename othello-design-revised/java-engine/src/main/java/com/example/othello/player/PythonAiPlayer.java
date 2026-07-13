package com.example.othello.player;

import com.example.othello.bridge.AiConfiguration;
import com.example.othello.bridge.AiResponseValidator;
import com.example.othello.bridge.PythonAiClient;
import com.example.othello.bridge.PythonAiClient.AiClientException;
import com.example.othello.bridge.dto.AiInitializeRequest;
import com.example.othello.bridge.dto.AiInitializedResponse;
import com.example.othello.bridge.dto.AiMoveRequest;
import com.example.othello.bridge.dto.AiMoveResponse;
import com.example.othello.domain.PlayerColor;
import com.example.othello.domain.Position;
import com.example.othello.domain.TurnContext;

import java.time.Duration;
import java.util.List;
import java.util.Objects;

/** PythonプロセスをPlayerインターフェースへ適合させます。 */
public final class PythonAiPlayer implements Player, AutoCloseable {
    private final String participantId;
    private final String displayName;
    private final String protocolVersion;
    private final AiConfiguration configuration;
    private final PythonAiClient client;
    private final long javaGraceTimeMs;
    private boolean initialized;

    public PythonAiPlayer(
            String participantId,
            String displayName,
            String protocolVersion,
            AiConfiguration configuration,
            PythonAiClient client,
            long javaGraceTimeMs) {
        if (participantId == null || participantId.isBlank()
                || displayName == null || displayName.isBlank()
                || protocolVersion == null || protocolVersion.isBlank()) {
            throw new IllegalArgumentException("Player identifiers and protocol version are required");
        }
        if (javaGraceTimeMs < 0) {
            throw new IllegalArgumentException("javaGraceTimeMs must be non-negative");
        }
        this.participantId = participantId;
        this.displayName = displayName;
        this.protocolVersion = protocolVersion;
        this.configuration = Objects.requireNonNull(configuration, "configuration");
        this.client = Objects.requireNonNull(client, "client");
        this.javaGraceTimeMs = javaGraceTimeMs;
    }

    public void initialize(
            String gameId,
            PlayerColor color,
            AiInitializeRequest.Mode mode,
            Duration timeout) {
        String requestId = client.nextRequestId();
        AiInitializeRequest request = AiInitializeRequest.create(
                protocolVersion, requestId, gameId, participantId, color, mode, configuration);
        PythonAiClient.ObservedResponse<AiInitializedResponse> observed = client.initialize(request, timeout);
        AiResponseValidator.validateInitialized(
                protocolVersion, requestId, participantId, mode, configuration, observed.response());
        initialized = true;
    }

    @Override
    public MoveSelection selectMove(TurnContext context) {
        if (!initialized) {
            return MoveSelection.failure(
                    MoveSelection.Status.PROTOCOL_ERROR,
                    "AI_NOT_INITIALIZED",
                    "Python AI has not been initialized",
                    0);
        }

        AiMoveRequest request = AiMoveRequest.from(
                protocolVersion, client.nextRequestId(), context);
        PythonAiClient.ObservedResponse<AiMoveResponse> observed = null;
        try {
            observed = client.selectMove(
                    request, Duration.ofMillis(context.timeLimitMs() + javaGraceTimeMs));
            AiMoveResponse response = observed.response();
            AiResponseValidator.validateMove(request, configuration, response);
            return new MoveSelection(
                    MoveSelection.Status.SUCCESS,
                    Position.parse(response.move()),
                    null,
                    null,
                    response.requestId(),
                    response.qValue(),
                    response.selectionMode().name(),
                    response.epsilon(),
                    response.aiThinkingTimeMs(),
                    observed.javaObservedTimeMs(),
                    null,
                    null,
                    List.of());
        } catch (AiResponseValidator.ProtocolException exception) {
            String code = exception.getMessage().contains("outside")
                    ? "ILLEGAL_MOVE"
                    : "INVALID_RESPONSE";
            return MoveSelection.failure(
                    MoveSelection.Status.PROTOCOL_ERROR,
                    code,
                    exception.getMessage(),
                    request.requestId(),
                    observed == null ? 0 : observed.javaObservedTimeMs(),
                    observed == null ? null : observed.rawLine(),
                    null,
                    client.stderrTail());
        } catch (AiClientException exception) {
            return MoveSelection.failure(
                    mapStatus(exception.kind()),
                    exception.errorCode(),
                    exception.getMessage(),
                    request.requestId(),
                    exception.javaObservedTimeMs(),
                    exception.rawLine(),
                    exception.processExitCode(),
                    client.stderrTail());
        }
    }

    private MoveSelection.Status mapStatus(PythonAiClient.FailureKind kind) {
        return switch (kind) {
            case TIMEOUT -> MoveSelection.Status.TIMEOUT;
            case PROCESS_ERROR -> MoveSelection.Status.PROCESS_ERROR;
            case PROTOCOL_ERROR -> MoveSelection.Status.PROTOCOL_ERROR;
            case AI_INTERNAL_ERROR -> MoveSelection.Status.AI_INTERNAL_ERROR;
        };
    }

    @Override
    public String getParticipantId() {
        return participantId;
    }

    @Override
    public String getDisplayName() {
        return displayName;
    }

    public AiConfiguration configuration() {
        return configuration;
    }

    public PythonAiClient client() {
        return client;
    }

    public String protocolVersion() {
        return protocolVersion;
    }

    @Override
    public void close() {
        client.close();
    }
}
