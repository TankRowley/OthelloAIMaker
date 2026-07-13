package com.example.othello.evaluation;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class OpeningLoaderTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void loadsTheDocumentedOpeningSchema() throws IOException {
        Path file = temporaryDirectory.resolve("openings.json");
        Files.writeString(file, """
                {
                  "openingSetId": "test-openings-v1",
                  "setPurpose": "FINAL_TEST",
                  "positions": [{
                    "openingId": "opening-001",
                    "board": ["........","........","........","...WB...","...BW...","........","........","........"],
                    "nextPlayer": "BLACK",
                    "initialMoveCount": 0,
                    "generationSeed": 101,
                    "moveSequence": []
                  }]
                }
                """);

        OpeningLoader.OpeningSet result = new OpeningLoader().load(file);

        assertEquals("test-openings-v1", result.openingSetId());
        assertEquals(EvaluationConfig.EvaluationPurpose.FINAL_TEST, result.setPurpose());
        assertEquals(1, result.openings().size());
        assertEquals("opening-001", result.openings().getFirst().openingId());
    }

    @Test
    void rejectsMalformedBoardData() throws IOException {
        Path file = temporaryDirectory.resolve("invalid.json");
        Files.writeString(file, """
                {"openingSetId":"x","setPurpose":"VALIDATION","positions":[{
                  "openingId":"x","board":["........"],"nextPlayer":"BLACK",
                  "initialMoveCount":0,"generationSeed":1,"moveSequence":[]}]}
                """);

        assertThrows(IllegalArgumentException.class, () -> new OpeningLoader().load(file));
    }
}
