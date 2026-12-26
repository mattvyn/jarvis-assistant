package com.jarvis.assistant.memory;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class MemorySuggestionParserTest {
    @Test
    public void parsesAndRemovesSuggestionBlockFromGeminiResponse() {
        String response = "That sounds like a useful preference to remember.\n"
                + "<jarvis_memory_suggestion>{\"category\":\"preferences\","
                + "\"memory_key\":\"favorite_drink\","
                + "\"memory_value\":\"I like green tea\"}"
                + "</jarvis_memory_suggestion>";

        MemorySuggestionParser.Result result = MemorySuggestionParser.parse(
                response,
                "I like green tea, especially in the morning."
        );

        assertEquals("That sounds like a useful preference to remember.",
                result.getVisibleResponse());
    }
}
