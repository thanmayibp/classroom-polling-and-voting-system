package server;

import common.Poll;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

/**
 * Command-line program for the teacher to start and manage the polling server.
 */
public class ServerMain {
    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in);
        int port;
        try {
            port = args.length > 0
                    ? parsePort(args[0])
                    : readInteger(scanner, "Port to listen on: ", 1, 65535);
        } catch (IllegalArgumentException exception) {
            System.err.println(exception.getMessage());
            return;
        }

        PollServer server = new PollServer();
        try {
            createPollFromConsole(scanner, server);
            server.startServer(port);
            Runtime.getRuntime().addShutdownHook(new Thread(new Runnable() {
                @Override
                public void run() {
                    server.stopServer();
                }
            }, "poll-server-shutdown"));
            System.out.println("Server is ready on port " + server.getPort() + ".");
            System.out.println("Commands: results, students, logs, new, stop");
            runManagementConsole(scanner, server);
        } catch (IOException | IllegalArgumentException exception) {
            System.err.println("Could not start or manage the server: "
                    + exception.getMessage());
        } finally {
            server.stopServer();
        }
    }

    private static int parsePort(String text) {
        try {
            return checkedPort(Integer.parseInt(text));
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Port must be a number from 1 to 65535.");
        }
    }

    private static int checkedPort(int port) {
        if (port < 1 || port > 65535) {
            throw new IllegalArgumentException("Port must be between 1 and 65535.");
        }
        return port;
    }

    private static void createPollFromConsole(Scanner scanner, PollServer server) {
        System.out.println("Create the first poll.");
        String question = readRequiredLine(scanner, "Question: ");
        int optionCount = readInteger(scanner, "Number of answer options (at least 2): ",
                2, Integer.MAX_VALUE);
        List<String> options = readOptions(scanner, optionCount);
        Poll poll = server.createPoll(question, options);
        System.out.println("Created " + poll.getId() + ".");
    }

    private static List<String> readOptions(Scanner scanner, int optionCount) {
        List<String> options = new ArrayList<String>();
        for (int i = 0; i < optionCount; i++) {
            options.add(readRequiredLine(scanner, "Option " + (i + 1) + ": "));
        }
        return options;
    }

    private static void runManagementConsole(Scanner scanner, PollServer server) {
        boolean keepRunning = true;
        while (keepRunning && scanner.hasNextLine()) {
            System.out.print("server> ");
            String command = scanner.nextLine().trim().toLowerCase();
            switch (command) {
                case "results":
                    printResults(server.getCurrentPoll());
                    break;
                case "students":
                    printStudents(server);
                    break;
                case "logs":
                    printLogs(server);
                    break;
                case "new":
                    createPollFromConsole(scanner, server);
                    break;
                case "stop":
                    keepRunning = false;
                    break;
                default:
                    System.out.println("Use: results, students, logs, new, or stop.");
                    break;
            }
        }
    }

    private static void printResults(Poll poll) {
        if (poll == null) {
            System.out.println("There is no active poll.");
            return;
        }

        List<Integer> counts = poll.getVoteCounts();
        int totalVotes = 0;
        for (int count : counts) {
            totalVotes += count;
        }

        System.out.println("Results for: " + poll.getQuestion());
        for (int i = 0; i < poll.getOptions().size(); i++) {
            int count = counts.get(i);
            double percentage = totalVotes == 0 ? 0.0 : count * 100.0 / totalVotes;
            System.out.printf("%s: %d vote(s) (%.1f%%)%n",
                    poll.getOptions().get(i), count, percentage);
        }
        System.out.println("Total votes: " + totalVotes);
    }

    private static void printStudents(PollServer server) {
        List<String> students = server.getConnectedStudents();
        if (students.isEmpty()) {
            System.out.println("No students are connected.");
            return;
        }
        System.out.println("Connected students:");
        for (String student : students) {
            System.out.println("- " + student);
        }
    }

    private static void printLogs(PollServer server) {
        List<String> logs = server.getLogs();
        if (logs.isEmpty()) {
            System.out.println("There are no server log entries.");
            return;
        }
        for (String log : logs) {
            System.out.println(log);
        }
    }

    private static String readRequiredLine(Scanner scanner, String prompt) {
        while (true) {
            System.out.print(prompt);
            String value = scanner.nextLine().trim();
            if (!value.isEmpty()) {
                return value;
            }
            System.out.println("This value cannot be empty.");
        }
    }

    private static int readInteger(Scanner scanner, String prompt, int minimum,
            int maximum) {
        while (true) {
            System.out.print(prompt);
            String value = scanner.nextLine().trim();
            try {
                int number = Integer.parseInt(value);
                if (number >= minimum && number <= maximum) {
                    return number;
                }
            } catch (NumberFormatException exception) {
                // Ask again so the teacher can correct invalid console input.
            }
            System.out.println("Enter a whole number from " + minimum
                    + " to " + maximum + ".");
        }
    }
}
