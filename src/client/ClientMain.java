package client;

import client.PollClient.PollInfo;
import client.PollClient.PollResults;
import java.io.IOException;
import java.util.Scanner;

/**
 * Command-line program for one student to connect, vote, or view results.
 */
public class ClientMain {
    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in);

        String studentName = readRequiredLine(scanner, "Student name: ");
        String host = readRequiredLine(scanner, "Server IP address: ");
        int port = readInteger(scanner, "Server port: ", 1, 65535);

        try (PollClient client = new PollClient(host, port)) {
            client.register(studentName);
            System.out.println("Connected to the server as " + studentName + ".");

            PollInfo poll = client.getPoll();
            System.out.println();
            System.out.println("Poll: " + poll.getQuestion());
            for (int i = 0; i < poll.getOptions().size(); i++) {
                System.out.println((i + 1) + ". " + poll.getOptions().get(i));
            }

            System.out.println();
            System.out.println("1. Submit a vote");
            System.out.println("2. View current results");
            int action = readInteger(scanner, "Choose 1 or 2: ", 1, 2);

            if (action == 1) {
                int choice = readInteger(scanner, "Your option number: ",
                        1, poll.getOptions().size());
                client.submitVote(poll.getId(), choice - 1);
                System.out.println("Your vote was received by the server.");
                System.out.println("You voted for: " + poll.getOptions().get(choice - 1));

                if (readYesNo(scanner, "View current results now? (y/n): ")) {
                    printResults(client.getResults(poll.getId()));
                }
            } else {
                printResults(client.getResults(poll.getId()));
            }
        } catch (IOException | IllegalArgumentException exception) {
            System.err.println("Could not complete the request: "
                    + exception.getMessage());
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
                // Show the same simple prompt again for non-numeric input.
            }
            System.out.println("Enter a whole number from " + minimum
                    + " to " + maximum + ".");
        }
    }

    private static boolean readYesNo(Scanner scanner, String prompt) {
        while (true) {
            System.out.print(prompt);
            String answer = scanner.nextLine().trim();
            if (answer.equalsIgnoreCase("y") || answer.equalsIgnoreCase("yes")) {
                return true;
            }
            if (answer.equalsIgnoreCase("n") || answer.equalsIgnoreCase("no")) {
                return false;
            }
            System.out.println("Enter y or n.");
        }
    }

    private static void printResults(PollResults results) {
        PollInfo poll = results.getPoll();
        System.out.println();
        System.out.println("Results for: " + poll.getQuestion());
        for (int i = 0; i < poll.getOptions().size(); i++) {
            System.out.printf("%s: %d vote(s) (%.1f%%)%n",
                    poll.getOptions().get(i),
                    results.getVoteCounts().get(i),
                    results.getPercentages().get(i));
        }
        System.out.println("Total votes: " + results.getTotalVotes());
    }
}
