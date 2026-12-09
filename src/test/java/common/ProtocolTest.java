package common;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

class ProtocolTest {
    @Test
    void encodesAndDecodesTextFields() {
        String message = Protocol.encodeMessage(
                Protocol.POLL, "poll-1", "Which option has | symbols?",
                "2", "A|B", "Line 2");

        assertEquals("POLL", Protocol.decodeMessage(message)[0]);
        assertArrayEquals(
                new String[]{"POLL", "poll-1", "Which option has | symbols?",
                        "2", "A|B", "Line 2"},
                Protocol.decodeMessage(message));
    }
}
