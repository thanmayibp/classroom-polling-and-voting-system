package server;

import common.Poll;
import common.Protocol;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.Socket;
import java.net.SocketException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Reads requests from one student and sends responses on that student's
 * connection. PollServer creates one handler thread per connected socket.
 */
class ClientHandler implements Runnable {
    private final PollServer server;
    private final Socket socket;
    private volatile String studentName;
    private volatile boolean connected = true;

    ClientHandler(PollServer server, Socket socket) {
        this.server = server;
        this.socket = socket;
    }

    void start() {
        Thread handlerThread = new Thread(this, "poll-client-handler");
        handlerThread.start();
    }

    String getStudentName() {
        return studentName;
    }

    void setStudentName(String studentName) {
        this.studentName = studentName;
    }

    /**
     * Closing the socket also unblocks readLine if the student is waiting.
     */
    void closeConnection() {
        connected = false;
        try {
            socket.close();
        } catch (IOException exception) {
            server.log("Error closing a client connection: " + exception.getMessage());
        }
    }

    @Override
    public void run() {
        try (BufferedReader input = new BufferedReader(new InputStreamReader(
                     socket.getInputStream(), StandardCharsets.UTF_8));
             BufferedWriter output = new BufferedWriter(new OutputStreamWriter(
                     socket.getOutputStream(), StandardCharsets.UTF_8))) {
            String line;
            while (connected && (line = input.readLine()) != null) {
                try {
                    handleMessage(line, output);
                } catch (IllegalArgumentException exception) {
                    sendError(output, "Invalid request: " + exception.getMessage());
                }
            }
        } catch (SocketException exception) {
            if (connected) {
                server.log("Client connection error: " + exception.getMessage());
            }
        } catch (IOException exception) {
            if (connected) {
                server.log("Network error with a client: " + exception.getMessage());
            }
        } finally {
            connected = false;
            server.removeClient(this);
            try {
                socket.close();
            } catch (IOException exception) {
                server.log("Error closing a client connection: " + exception.getMessage());
            }
        }
    }

    private void handleMessage(String line, BufferedWriter output) throws IOException {
        String[] message = Protocol.decodeMessage(line);
        String command = message[0];

        if (Protocol.REGISTER.equals(command)) {
            register(message, output);
            return;
        }

        if (studentName == null) {
            sendError(output, "Register your student name before sending other requests.");
            return;
        }

        if (Protocol.GET_POLL.equals(command)) {
            requireFieldCount(message, 0);
            sendPoll(output);
        } else if (Protocol.SUBMIT_VOTE.equals(command)) {
            submitVote(message, output);
        } else if (Protocol.GET_RESULTS.equals(command)) {
            getResults(message, output);
        } else {
            sendError(output, "Unknown command: " + command);
        }
    }

    private void register(String[] message, BufferedWriter output) throws IOException {
        requireFieldCount(message, 1);
        if (studentName != null) {
            sendError(output, "This connection is already registered.");
            return;
        }

        String name = message[1].trim();
        if (name.isEmpty()) {
            sendError(output, "Student name cannot be empty.");
            return;
        }
        if (!server.registerStudent(this, name)) {
            sendError(output, "That student name is already connected.");
            return;
        }
        send(output, Protocol.REGISTERED, name);
    }

    private void sendPoll(BufferedWriter output) throws IOException {
        Poll poll = server.getCurrentPoll();
        if (poll == null) {
            sendError(output, "There is no active poll.");
            return;
        }

        List<String> fields = new ArrayList<String>();
        fields.add(poll.getId());
        fields.add(poll.getQuestion());
        fields.add(Integer.toString(poll.getOptions().size()));
        fields.addAll(poll.getOptions());
        send(output, Protocol.POLL, fields.toArray(new String[fields.size()]));
    }

    private void submitVote(String[] message, BufferedWriter output) throws IOException {
        requireFieldCount(message, 2);
        Poll poll = server.getCurrentPoll();
        if (poll == null || !poll.getId().equals(message[1])) {
            sendError(output, "The requested poll is not active.");
            return;
        }

        int optionIndex;
        try {
            optionIndex = Integer.parseInt(message[2]);
        } catch (NumberFormatException exception) {
            sendError(output, "Vote option must be a number.");
            return;
        }

        Poll.VoteResult result = poll.recordVote(studentName, optionIndex);
        if (result == Poll.VoteResult.ACCEPTED) {
            server.log(studentName + " voted in poll " + poll.getId() + ".");
            send(output, Protocol.VOTE_ACCEPTED, poll.getId(),
                    Integer.toString(optionIndex));
        } else if (result == Poll.VoteResult.DUPLICATE_STUDENT) {
            sendError(output, "You have already voted in this poll.");
        } else if (result == Poll.VoteResult.INVALID_OPTION) {
            sendError(output, "That vote option does not exist.");
        } else {
            sendError(output, "A registered student name is required to vote.");
        }
    }

    private void getResults(String[] message, BufferedWriter output) throws IOException {
        requireFieldCount(message, 1);
        Poll poll = server.getCurrentPoll();
        if (poll == null || !poll.getId().equals(message[1])) {
            sendError(output, "The requested poll is not active.");
            return;
        }

        List<String> fields = new ArrayList<String>();
        fields.add(poll.getId());
        fields.add(poll.getQuestion());
        fields.add(Integer.toString(poll.getOptions().size()));
        List<Integer> voteCounts = poll.getVoteCounts();
        int totalVotes = 0;
        for (int count : voteCounts) {
            totalVotes += count;
        }

        for (int i = 0; i < poll.getOptions().size(); i++) {
            int count = voteCounts.get(i);
            double percentage = totalVotes == 0
                    ? 0.0
                    : count * 100.0 / totalVotes;
            fields.add(poll.getOptions().get(i));
            fields.add(Integer.toString(count));
            fields.add(Double.toString(percentage));
        }
        fields.add(Integer.toString(totalVotes));
        send(output, Protocol.RESULTS, fields.toArray(new String[fields.size()]));
    }

    private void requireFieldCount(String[] message, int expectedCount) {
        if (message.length != expectedCount + 1) {
            throw new IllegalArgumentException("Wrong number of message fields.");
        }
    }

    private void sendError(BufferedWriter output, String error) throws IOException {
        send(output, Protocol.ERROR, error);
    }

    private void send(BufferedWriter output, String command, String... fields)
            throws IOException {
        output.write(Protocol.encodeMessage(command, fields));
        output.newLine();
        output.flush();
    }
}
