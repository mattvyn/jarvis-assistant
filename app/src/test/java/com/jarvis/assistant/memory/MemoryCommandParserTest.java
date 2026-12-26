package com.jarvis.assistant.memory;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class MemoryCommandParserTest {
    @Test
    public void parsesExplicitRememberCommandWithoutChangingTheFact() {
        MemoryCommandParser.Result result =
                MemoryCommandParser.parse("Remember that I like green tea.");

        assertTrue(result.isSaveCommand());
        assertEquals("I like green tea.", result.getContent());

        MemoryCandidate candidate = MemoryCommandParser.createCandidate(
                result.getContent(),
                MemoryCandidate.SOURCE_EXPLICIT
        );
        assertEquals(MemoryCategory.PREFERENCES, candidate.getCategory());
        assertEquals("I like green tea.", candidate.getMemoryValue());
        assertEquals("preference", candidate.getMemoryKey());
    }

    @Test
    public void parsesSaveThisWithAColon() {
        MemoryCommandParser.Result result =
                MemoryCommandParser.parse("Save this: I am studying biology.");

        assertTrue(result.isSaveCommand());
        assertEquals("I am studying biology.", result.getContent());
        assertEquals(
                MemoryCategory.EDUCATION,
                MemoryCommandParser.createCandidate(
                        result.getContent(),
                        MemoryCandidate.SOURCE_EXPLICIT
                ).getCategory()
        );
    }

    @Test
    public void doesNotTreatAnOrdinaryQuestionAsASaveCommand() {
        assertFalse(MemoryCommandParser.parse("What do you remember?").isSaveCommand());
    }

    @Test
    public void recognizesAnEmptySaveCommandSoItCanAskForTheMissingFact() {
        MemoryCommandParser.Result result = MemoryCommandParser.parse("Remember this");

        assertTrue(result.isSaveCommand());
        assertEquals("", result.getContent());
    }
}
