package server;

import common.Poll;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.border.EmptyBorder;

/**
 * Teacher's Swing window for controlling the server and monitoring a poll.
 */
public class ServerFrame extends JFrame {
    private static final Color PAGE_COLOR = new Color(242, 246, 251);
    private static final Color ACCENT_COLOR = new Color(39, 93, 160);

    private final PollServer server;
    private final JTextField portField = new JTextField("5000", 7);
    private final JTextField questionField = new JTextField();
    private final JTextArea optionsArea = new JTextArea(4, 24);
    private final JLabel serverStatus = new JLabel("Server is stopped.");
    private final JTextArea resultsArea = createReadOnlyTextArea();
    private final JTextArea logsArea = createReadOnlyTextArea();
    private final JList<String> studentsList = new JList<String>();
    private final JButton startButton = new JButton("Start server");
    private final JButton stopButton = new JButton("Stop server");
    private final Timer refreshTimer;

    public ServerFrame() {
        super("Classroom Polling - Teacher");
        server = new PollServer();
        buildWindow();
        refreshTimer = new Timer(1000, event -> refreshServerInformation());
        refreshTimer.start();
        updateServerControls();

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent event) {
                closeWindow();
            }
        });
    }

    private void buildWindow() {
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        setMinimumSize(new Dimension(760, 620));
        setSize(900, 720);
        setLocationRelativeTo(null);

        JPanel page = new JPanel(new BorderLayout(0, 14));
        page.setBackground(PAGE_COLOR);
        page.setBorder(new EmptyBorder(18, 20, 18, 20));
        page.add(createHeader(), BorderLayout.NORTH);

        JPanel content = new JPanel(new BorderLayout(0, 14));
        content.setOpaque(false);
        JPanel topCards = new JPanel(new GridLayout(1, 2, 14, 0));
        topCards.setOpaque(false);
        topCards.add(createServerCard());
        topCards.add(createPollCard());
        content.add(topCards, BorderLayout.NORTH);
        content.add(createInformationTabs(), BorderLayout.CENTER);

        page.add(content, BorderLayout.CENTER);
        setContentPane(page);
    }

    private JPanel createHeader() {
        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);

        JLabel title = new JLabel("Classroom Polling");
        title.setFont(new Font("SansSerif", Font.BOLD, 25));
        title.setForeground(new Color(32, 48, 68));
        JLabel subtitle = new JLabel("Teacher server and live poll management");
        subtitle.setForeground(new Color(91, 107, 125));

        JPanel labels = new JPanel(new BorderLayout(0, 3));
        labels.setOpaque(false);
        labels.add(title, BorderLayout.NORTH);
        labels.add(subtitle, BorderLayout.CENTER);
        header.add(labels, BorderLayout.CENTER);
        return header;
    }

    private JPanel createServerCard() {
        JPanel card = createCard("Server connection");
        JPanel controls = new JPanel();
        controls.setOpaque(false);
        controls.add(new JLabel("Port"));
        controls.add(portField);
        stylePrimaryButton(startButton);
        controls.add(startButton);
        controls.add(stopButton);

        serverStatus.setForeground(new Color(91, 107, 125));
        card.add(controls, BorderLayout.CENTER);
        card.add(serverStatus, BorderLayout.SOUTH);

        startButton.addActionListener(event -> startServer());
        stopButton.addActionListener(event -> stopServer());
        return card;
    }

    private JPanel createPollCard() {
        JPanel card = createCard("Create a poll");
        JPanel fields = new JPanel(new BorderLayout(0, 6));
        fields.setOpaque(false);
        fields.add(questionField, BorderLayout.NORTH);

        optionsArea.setLineWrap(true);
        optionsArea.setWrapStyleWord(true);
        optionsArea.setBorder(BorderFactory.createTitledBorder(
                "Answer options (one per line)"));
        fields.add(new JScrollPane(optionsArea), BorderLayout.CENTER);

        JButton createButton = new JButton("Create / replace poll");
        stylePrimaryButton(createButton);
        createButton.addActionListener(event -> createPoll());
        fields.add(createButton, BorderLayout.SOUTH);
        card.add(fields, BorderLayout.CENTER);
        return card;
    }

    private JTabbedPane createInformationTabs() {
        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Live results", new JScrollPane(resultsArea));
        tabs.addTab("Connected students", new JScrollPane(studentsList));
        tabs.addTab("Server logs", new JScrollPane(logsArea));
        return tabs;
    }

    private JPanel createCard(String title) {
        JPanel card = new JPanel(new BorderLayout(0, 10));
        card.setBackground(Color.WHITE);
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(219, 227, 236)),
                new EmptyBorder(13, 14, 13, 14)));
        JLabel heading = new JLabel(title);
        heading.setFont(new Font("SansSerif", Font.BOLD, 15));
        heading.setForeground(new Color(44, 62, 82));
        card.add(heading, BorderLayout.NORTH);
        return card;
    }

    private void startServer() {
        try {
            int port = Integer.parseInt(portField.getText().trim());
            if (port < 1 || port > 65535) {
                throw new IllegalArgumentException("Enter a port from 1 to 65535.");
            }
            server.startServer(port);
            updateServerControls();
            refreshServerInformation();
        } catch (NumberFormatException exception) {
            showError("Port must be a whole number.");
        } catch (IOException | IllegalArgumentException | IllegalStateException exception) {
            showError(exception.getMessage());
        }
    }

    private void stopServer() {
        server.stopServer();
        updateServerControls();
        refreshServerInformation();
    }

    private void createPoll() {
        String question = questionField.getText().trim();
        if (question.isEmpty()) {
            showError("Enter a poll question.");
            return;
        }

        List<String> options = new ArrayList<String>();
        for (String line : optionsArea.getText().split("\\R")) {
            if (!line.trim().isEmpty()) {
                options.add(line.trim());
            }
        }
        if (options.size() < 2) {
            showError("Enter at least two answer options, one on each line.");
            return;
        }

        Poll poll = server.createPoll(question, options);
        serverStatus.setText(server.isRunning()
                ? "Poll " + poll.getId() + " is available on the running server."
                : "Poll " + poll.getId() + " created. Start the server when ready.");
        refreshServerInformation();
    }

    private void refreshServerInformation() {
        updateServerControls();
        Poll poll = server.getCurrentPoll();
        if (poll == null) {
            resultsArea.setText("Create a poll to see live results.");
        } else {
            List<Integer> counts = poll.getVoteCounts();
            int totalVotes = 0;
            for (int count : counts) {
                totalVotes += count;
            }

            StringBuilder results = new StringBuilder();
            results.append("Question: ").append(poll.getQuestion()).append("\n\n");
            for (int i = 0; i < poll.getOptions().size(); i++) {
                int count = counts.get(i);
                double percentage = totalVotes == 0
                        ? 0.0
                        : count * 100.0 / totalVotes;
                results.append(poll.getOptions().get(i))
                        .append(": ")
                        .append(count)
                        .append(" vote(s) (")
                        .append(String.format("%.1f", percentage))
                        .append("%)\n");
            }
            results.append("\nTotal votes: ").append(totalVotes);
            resultsArea.setText(results.toString());
        }

        studentsList.setListData(server.getConnectedStudents().toArray(
                new String[server.getConnectedStudents().size()]));

        List<String> logs = server.getLogs();
        StringBuilder logText = new StringBuilder();
        for (String log : logs) {
            logText.append(log).append(System.lineSeparator());
        }
        logsArea.setText(logText.toString());
        logsArea.setCaretPosition(logsArea.getDocument().getLength());
    }

    private void updateServerControls() {
        boolean running = server.isRunning();
        startButton.setEnabled(!running);
        stopButton.setEnabled(running);
        portField.setEnabled(!running);
        serverStatus.setText(running
                ? "Server is running on port " + server.getPort() + "."
                : "Server is stopped.");
    }

    private void closeWindow() {
        int answer = JOptionPane.showConfirmDialog(this,
                "Stop the server and close this window?",
                "Close server manager", JOptionPane.YES_NO_OPTION);
        if (answer == JOptionPane.YES_OPTION) {
            refreshTimer.stop();
            server.stopServer();
            dispose();
        }
    }

    private void showError(String message) {
        JOptionPane.showMessageDialog(this, message, "Unable to complete action",
                JOptionPane.ERROR_MESSAGE);
    }

    private static JTextArea createReadOnlyTextArea() {
        JTextArea area = new JTextArea();
        area.setEditable(false);
        area.setFont(new Font("SansSerif", Font.PLAIN, 14));
        area.setBorder(new EmptyBorder(10, 10, 10, 10));
        area.setBackground(Color.WHITE);
        return area;
    }

    private static void stylePrimaryButton(JButton button) {
        button.setBackground(ACCENT_COLOR);
        button.setForeground(Color.WHITE);
        button.setFocusPainted(false);
        button.setBorder(new EmptyBorder(8, 12, 8, 12));
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new ServerFrame().setVisible(true));
    }
}
