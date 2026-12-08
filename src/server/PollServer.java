package server;

import common.Poll;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Listens for student TCP connections and shares the current poll with them.
 * Each accepted connection gets its own ClientHandler thread.
 */
public class PollServer {
    private final Set<ClientHandler> clients = new HashSet<ClientHandler>();
    private final Map<String, ClientHandler> connectedStudents =
            new LinkedHashMap<String, ClientHandler>();
    private final List<String> logs = new ArrayList<String>();

    private volatile boolean running;
    private ServerSocket serverSocket;
    private Poll currentPoll;
    private int nextPollNumber = 1;

    /**
     * Starts listening on the requested port. Port 0 asks the operating system
     * to choose an available port, which is useful for testing.
     */
    public synchronized void startServer(int port) throws IOException {
        if (running) {
            throw new IllegalStateException("The server is already running.");
        }
        if (port < 0 || port > 65535) {
            throw new IllegalArgumentException("Port must be between 0 and 65535.");
        }

        ServerSocket listener = new ServerSocket(port);
        serverSocket = listener;
        running = true;
        addLog("Server started on port " + listener.getLocalPort() + ".");

        Thread acceptThread = new Thread(new Runnable() {
            @Override
            public void run() {
                acceptClients(listener);
            }
        }, "poll-server-accept");
        acceptThread.start();
    }

    /**
     * Stops accepting connections and closes all connected student sockets.
     */
    public void stopServer() {
        stopServer(null);
    }

    private void stopServer(ServerSocket expectedListener) {
        ServerSocket listenerToClose;
        List<ClientHandler> clientsToClose;

        synchronized (this) {
            if (expectedListener != null && serverSocket != expectedListener) {
                return;
            }
            if (!running && serverSocket == null) {
                return;
            }

            running = false;
            listenerToClose = serverSocket;
            serverSocket = null;
            clientsToClose = new ArrayList<ClientHandler>(clients);
        }

        if (listenerToClose != null) {
            try {
                listenerToClose.close();
            } catch (IOException exception) {
                addLog("Error closing the server socket: " + exception.getMessage());
            }
        }
        for (ClientHandler client : clientsToClose) {
            client.closeConnection();
        }
        addLog("Server stopped.");
    }

    public boolean isRunning() {
        return running;
    }

    /**
     * Returns the active port, or -1 when the server is stopped.
     */
    public synchronized int getPort() {
        return serverSocket == null ? -1 : serverSocket.getLocalPort();
    }

    /**
     * Creates and publishes a new poll. Creating another poll replaces the
     * current one and gives it fresh vote counts.
     */
    public synchronized Poll createPoll(String question, List<String> options) {
        String pollId = "poll-" + nextPollNumber++;
        currentPoll = new Poll(pollId, question, options);
        addLog("Created poll " + pollId + ": " + currentPoll.getQuestion());
        return currentPoll;
    }

    public synchronized Poll getCurrentPoll() {
        return currentPoll;
    }

    /**
     * Returns student names in the order they registered.
     */
    public synchronized List<String> getConnectedStudents() {
        List<String> names = new ArrayList<String>();
        for (ClientHandler client : connectedStudents.values()) {
            names.add(client.getStudentName());
        }
        return names;
    }

    public synchronized List<String> getLogs() {
        return new ArrayList<String>(logs);
    }

    synchronized boolean registerStudent(ClientHandler client, String name) {
        String key = name.trim().toLowerCase(Locale.ROOT);
        if (connectedStudents.containsKey(key)) {
            return false;
        }
        connectedStudents.put(key, client);
        client.setStudentName(name.trim());
        addLog("Student connected: " + name.trim());
        return true;
    }

    synchronized void removeClient(ClientHandler client) {
        clients.remove(client);

        String studentName = client.getStudentName();
        if (studentName != null) {
            String key = studentName.toLowerCase(Locale.ROOT);
            if (connectedStudents.get(key) == client) {
                connectedStudents.remove(key);
            }
        }

        String description = studentName == null
                ? "Unregistered client"
                : "Student " + studentName;
        addLog(description + " disconnected.");
    }

    void log(String message) {
        addLog(message);
    }

    private synchronized void addLog(String message) {
        logs.add(message);
    }

    private synchronized boolean isListeningOn(ServerSocket listener) {
        return running && serverSocket == listener;
    }

    private void acceptClients(ServerSocket listener) {
        while (isListeningOn(listener)) {
            try {
                Socket socket = listener.accept();
                ClientHandler handler = new ClientHandler(this, socket);
                synchronized (this) {
                    if (!isListeningOn(listener)) {
                        handler.closeConnection();
                        continue;
                    }
                    clients.add(handler);
                }
                addLog("Client connected from " + socket.getRemoteSocketAddress() + ".");
                handler.start();
            } catch (SocketException exception) {
                if (isListeningOn(listener)) {
                    addLog("Server socket error: " + exception.getMessage());
                    stopServer(listener);
                }
                return;
            } catch (IOException exception) {
                if (isListeningOn(listener)) {
                    addLog("Could not accept a client: " + exception.getMessage());
                    stopServer(listener);
                }
                return;
            }
        }
    }
}
