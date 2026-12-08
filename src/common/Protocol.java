package common;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * Defines the simple line-based message format shared by the server and clients.
 *
 * Each message starts with a plain command, followed by zero or more Base64
 * encoded fields separated by "|". Encoding the fields keeps user text from
 * accidentally introducing separators or line breaks into a message.
 */
public final class Protocol {
    public static final String REGISTER = "REGISTER";
    public static final String GET_POLL = "GET_POLL";
    public static final String SUBMIT_VOTE = "SUBMIT_VOTE";
    public static final String GET_RESULTS = "GET_RESULTS";
    public static final String REGISTERED = "REGISTERED";
    public static final String POLL = "POLL";
    public static final String VOTE_ACCEPTED = "VOTE_ACCEPTED";
    public static final String RESULTS = "RESULTS";
    public static final String ERROR = "ERROR";

    private static final String SEPARATOR = "|";

    // This class only provides shared constants and helper methods.
    private Protocol() {
    }

    /**
     * Builds one protocol message. The command remains readable; data fields
     * are encoded so they are safe to send as a single line.
     */
    public static String encodeMessage(String command, String... fields) {
        if (command == null || command.trim().isEmpty()
                || command.contains(SEPARATOR)) {
            throw new IllegalArgumentException("A valid message command is required.");
        }

        StringBuilder message = new StringBuilder(command);
        for (String field : fields) {
            if (field == null) {
                throw new IllegalArgumentException("Message fields cannot be null.");
            }

            message.append(SEPARATOR);
            message.append(Base64.getEncoder().encodeToString(
                    field.getBytes(StandardCharsets.UTF_8)));
        }
        return message.toString();
    }

    /**
     * Parses a message made by {@link #encodeMessage(String, String...)}.
     * The returned array contains the command at index 0 and decoded fields
     * after it.
     */
    public static String[] decodeMessage(String message) {
        if (message == null || message.isEmpty()) {
            throw new IllegalArgumentException("A message cannot be empty.");
        }

        String[] parts = message.split("\\|", -1);
        if (parts[0].trim().isEmpty()) {
            throw new IllegalArgumentException("A message command is required.");
        }

        String[] decoded = new String[parts.length];
        decoded[0] = parts[0];
        for (int i = 1; i < parts.length; i++) {
            byte[] fieldBytes = Base64.getDecoder().decode(parts[i]);
            decoded[i] = new String(fieldBytes, StandardCharsets.UTF_8);
        }
        return decoded;
    }
}
