package com.example.othello.player;

import com.example.othello.domain.TurnContext;

public interface Player {
    MoveSelection selectMove(TurnContext context);

    String getParticipantId();

    String getDisplayName();
}
