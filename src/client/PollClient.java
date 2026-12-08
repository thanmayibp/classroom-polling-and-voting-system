package client;

import common.Protocol;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Provides the shared TCP operations used by student clients.
 * The command-line and Swing clients can both use this class.
 */
public class PollClient implements AutoCloseable {
    private static final int CONNECT_TIMEOUT_MILLISECONDS = 5000;
    private static final int READ_TIMEOUT_MILLISECONDS = 10000;

    private final Socket socket;
    private final BufferedReader input;
    private final BufferedWriter output;

    public PollClient(String host, int port) throws IOException {
        if (host == null || host.trim().isEmpty()) {
            throw new IllegalArgumentException("Server address cannot be empty.");
        }
        if (port < 1 || port > 65535) {
            throw new IllegalArgumentException("Port must be between 1 and 65535.");
        }

        socket = new Socket();
        socket.connect(new InetSocketAddress(host.trim(), port),
                CONNECT_TIMEOUT_MILLISECONDS);
        socket.setSoTimeout(READ_TIMEOUT_MILLISECONDS);
        input = new BufferedReader(new InputStreamReader(
                socket.getInputStream(), StandardCharsets.UTF_8));
        output = new BufferedWriter(new OutputStreamWriter(
                socket.getOutputStream(), StandardCharsets.UTF_8));
    }

    public void register(String studentName) throws IOException {
        if (studentName == null || studentName.trim().isEmpty()) {
            throw new IllegalArgumentException("Student name cannot be empty.");
        }

        String[] response = exchange(Protocol.REGISTER, studentName.trim());
        requireResponse(response, Protocol.REGISTERED, 1);
    }

    public PollInfo getPoll() throws IOException {
        String[] response = exchange(Protocol.GET_POLL);
        requireCommand(response, Protocol.POLL);
        if (response.length < 5) {
            throw invalidResponse("Poll response is missing its details.");
        }

        int optionCount = parseInteger(response[3], "poll option count");
        if (optionCount < 2 || response.length != 4 + optionCount) {
            throw invalidResponse("Poll response has an invalid number of options.");
        }

        List<String> options = new ArrayList<String>();
        for (int i = 0; i < optionCount; i++) {
            options.add(response[4 + i]);
        }
        return new PollInfo(response[1], response[2], options);
    }

    /**
     * The option index is zero-based: the first option is index 0.
     */
    public void submitVote(String pollId, int optionIndex) throws IOException {
        String[] response = exchange(Protocol.SUBMIT_VOTE,
                pollId, Integer.toString(optionIndex));
        requireResponse(response, Protocol.VOTE_ACCEPTED, 2);
    }

    public PollResults getResults(String pollId) throws IOException {
        String[] response = exchange(Protocol.GET_RESULTS, pollId);
        requireCommand(response, Protocol.RESULTS);
        if (response.length < 8) {
            throw invalidResponse("Results response is missing its details.");
        }

        int optionCount = parseInteger(response[3], "results option count");
        int expectedLength = 5 + optionCount * 3;
        if (optionCount < 2 || response.length != expectedLength) {
            throw invalidResponse("Results response has an invalid number of options.");
        }

        List<String> options = new ArrayList<String>();
        List<Integer> voteCounts = new ArrayList<Integer>();
        List<Double> percentages = new ArrayList<Double>();
        for (int i = 0; i < optionCount; i++) {
            int field = 4 + i * 3;
            options.add(response[field]);
            voteCounts.add(parseInteger(response[field + 1], "vote count"));
            percentages.add(parseDouble(response[field + 2], "vote percentage"));
        }

        int totalVotes = parseInteger(response[response.length - 1], "total votes");
        PollInfo poll = new PollInfo(response[1], response[2], options);
        return new PollResults(poll, voteCounts, percentages, totalVotes);
    }

    private synchronized String[] exchange(String command, String... fields)
            throws IOException {
        if (socket.isClosed()) {
            throw new IOException("The connection to the server is closed.");
        }

        output.write(Protocol.encodeMessage(command, fields));
        output.newLine();
        output.flush();

        String line = input.readLine();
        if (line == null) {
            throw new IOException("The server closed the connection.");
        }

        String[] response;
        try {
            response = Protocol.decodeMessage(line);
        } catch (IllegalArgumentException exception) {
            throw new IOException("The server sent an invalid response.", exception);
        }

        if (Protocol.ERROR.equals(response[0])) {
            String message = response.length > 1
                    ? response[1]
                    : "The server reported an error.";
            throw new IOException("Server: " + message);
        }
        return response;
    }

    private void requireResponse(String[] response, String command, int fieldCount)
            throws IOException {
        requireCommand(response, command);
        if (response.length != fieldCount + 1) {
            throw invalidResponse("The server response has the wrong number of fields.");
        }
    }

    private void requireCommand(String[] response, String expectedCommand)
            throws IOException {
        if (response.length == 0 || !expectedCommand.equals(response[0])) {
            throw invalidResponse("Expected " + expectedCommand + " from the server.");
        }
    }

    private int parseInteger(String value, String fieldName) throws IOException {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException exception) {
            throw new IOException("The server sent an invalid " + fieldName + ".",
                    exception);
        }
    }

    private double parseDouble(String value, String fieldName) throws IOException {
        try {
            return Double.parseDouble(value);
        } catch (NumberFormatException exception) {
            throw new IOException("The server sent an invalid " + fieldName + ".",
                    exception);
        }
    }

    private IOException invalidResponse(String message) {
        return new IOException(message);
    }

    @Override
    public void close() throws IOException {
        socket.close();
    }

    public static class PollInfo {
        private final String id;
        private final String question;
        private final List<String> options;

        public PollInfo(String id, String question, List<String> options) {
            this.id = id;
            this.question = question;
            this.options = Collections.unmodifiableList(
                    new ArrayList<String>(options));
        }

        public String getId() {
            return id;
        }

        public String getQuestion() {
            return question;
        }

        public List<String> getOptions() {
            return options;
        }
    }

    public static class PollResults {
        private final PollInfo poll;
        private final List<Integer> voteCounts;
        private final List<Double> percentages;
        private final int totalVotes;

        private PollResults(PollInfo poll, List<Integer> voteCounts,
                List<Double> percentages, int totalVotes) {
            this.poll = poll;
            this.voteCounts = Collections.unmodifiableList(
                    new ArrayList<Integer>(voteCounts));
            this.percentages = Collections.unmodifiableList(
                    new ArrayList<Double>(percentages));
            this.totalVotes = totalVotes;
        }

        public PollInfo getPoll() {
            return poll;
        }

        public List<Integer> getVoteCounts() {
            return voteCounts;
        }

        public List<Double> getPercentages() {
            return percentages;
        }

        public int getTotalVotes() {
            return totalVotes;
        }
    }
}
