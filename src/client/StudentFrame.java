package client;

import client.PollClient.PollInfo;
import client.PollClient.PollResults;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutionException;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.SwingConstants;
import javax.swing.SwingWorker;
import javax.swing.border.EmptyBorder;

/**
 * Student window for reading a poll, voting, and viewing current results.
 */
public class StudentFrame extends JFrame {
    private static final Color PAGE_COLOR = new Color(242, 246, 251);
    private static final Color ACCENT_COLOR = new Color(39, 93, 160);

    private final String studentName;
    private final PollClient client;
    private final JLabel questionLabel = new JLabel("Loading poll...");
    private final JLabel statusLabel = new JLabel("Connecting to the poll.");
    private final JPanel optionsPanel = new JPanel(new GridLayout(0, 1, 0, 8));
    private final JButton submitButton = new JButton("Submit vote");
    private final JButton refreshButton = new JButton("Refresh poll");
    private final JButton resultsButton = new JButton("View results");
    private final List<JRadioButton> optionButtons = new ArrayList<JRadioButton>();

    private PollInfo currentPoll;
    private String votedPollId;
    private boolean busy;
    private JDialog resultsDialog;
    private JPanel resultRows;
    private JLabel resultQuestion;
    private JLabel resultTotal;
    private JLabel resultStatus;
    private JButton resultRefreshButton;

    public StudentFrame(String studentName, PollClient client) {
        super("Classroom Polling - Student");
        this.studentName = studentName;
        this.client = client;
        buildWindow();
        loadPoll();

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent event) {
                closeWindow();
            }
        });
    }

    private void buildWindow() {
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        setSize(620, 600);
        setMinimumSize(new java.awt.Dimension(520, 500));
        setLocationRelativeTo(null);

        JPanel page = new JPanel(new BorderLayout(0, 14));
        page.setBackground(PAGE_COLOR);
        page.setBorder(new EmptyBorder(20, 22, 20, 22));
        page.add(createHeader(), BorderLayout.NORTH);

        JPanel pollCard = new JPanel(new BorderLayout(0, 14));
        pollCard.setBackground(Color.WHITE);
        pollCard.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(219, 227, 236)),
                new EmptyBorder(18, 18, 18, 18)));

        questionLabel.setFont(new Font("SansSerif", Font.BOLD, 20));
        questionLabel.setForeground(new Color(32, 48, 68));
        pollCard.add(questionLabel, BorderLayout.NORTH);

        optionsPanel.setBackground(Color.WHITE);
        pollCard.add(new JScrollPane(optionsPanel), BorderLayout.CENTER);

        JPanel actions = new JPanel(new BorderLayout(0, 10));
        actions.setOpaque(false);
        statusLabel.setForeground(new Color(75, 91, 110));
        actions.add(statusLabel, BorderLayout.NORTH);

        JPanel buttons = new JPanel();
        buttons.setOpaque(false);
        stylePrimaryButton(submitButton);
        buttons.add(submitButton);
        buttons.add(refreshButton);
        buttons.add(resultsButton);
        actions.add(buttons, BorderLayout.SOUTH);
        pollCard.add(actions, BorderLayout.SOUTH);

        page.add(pollCard, BorderLayout.CENTER);
        setContentPane(page);

        submitButton.addActionListener(event -> submitVote());
        refreshButton.addActionListener(event -> loadPoll());
        resultsButton.addActionListener(event -> loadResults());
        updateButtons();
    }

    private JPanel createHeader() {
        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        JLabel title = new JLabel("Classroom Poll");
        title.setFont(new Font("SansSerif", Font.BOLD, 25));
        title.setForeground(new Color(32, 48, 68));
        JLabel welcome = new JLabel("Signed in as " + studentName,
                SwingConstants.RIGHT);
        welcome.setForeground(new Color(91, 107, 125));
        header.add(title, BorderLayout.WEST);
        header.add(welcome, BorderLayout.EAST);
        return header;
    }

    /**
     * Fetches poll details off the Swing event thread so the window stays
     * responsive while waiting for the server.
     */
    private void loadPoll() {
        currentPoll = null;
        questionLabel.setText("Loading poll...");
        optionsPanel.removeAll();
        optionButtons.clear();
        optionsPanel.revalidate();
        optionsPanel.repaint();
        setBusy(true);
        statusLabel.setText("Loading the active poll...");
        SwingWorker<PollInfo, Void> worker = new SwingWorker<PollInfo, Void>() {
            @Override
            protected PollInfo doInBackground() throws Exception {
                return client.getPoll();
            }

            @Override
            protected void done() {
                try {
                    currentPoll = get();
                    displayPoll(currentPoll);
                    statusLabel.setText("Choose one answer and submit your vote.");
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    showError("Poll loading was interrupted.");
                    statusLabel.setText("Could not load the poll.");
                } catch (ExecutionException exception) {
                    showError(messageFor(exception));
                    statusLabel.setText("Could not load the poll.");
                } finally {
                    setBusy(false);
                }
            }
        };
        worker.execute();
    }

    private void displayPoll(PollInfo poll) {
        questionLabel.setText("<html>" + escapeHtml(poll.getQuestion()) + "</html>");
        optionsPanel.removeAll();
        optionButtons.clear();
        ButtonGroup group = new ButtonGroup();

        for (String option : poll.getOptions()) {
            JRadioButton button = new JRadioButton(option);
            button.setOpaque(false);
            button.setFont(new Font("SansSerif", Font.PLAIN, 16));
            button.setBorder(new EmptyBorder(8, 8, 8, 8));
            group.add(button);
            optionButtons.add(button);
            optionsPanel.add(button);
        }

        optionsPanel.revalidate();
        optionsPanel.repaint();
    }

    private void submitVote() {
        if (currentPoll == null) {
            return;
        }

        int selectedIndex = -1;
        for (int i = 0; i < optionButtons.size(); i++) {
            if (optionButtons.get(i).isSelected()) {
                selectedIndex = i;
                break;
            }
        }
        if (selectedIndex < 0) {
            showError("Select an answer before submitting your vote.");
            return;
        }

        final String pollId = currentPoll.getId();
        final int optionIndex = selectedIndex;
        setBusy(true);
        statusLabel.setText("Sending your vote...");
        SwingWorker<Void, Void> worker = new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() throws Exception {
                client.submitVote(pollId, optionIndex);
                return null;
            }

            @Override
            protected void done() {
                try {
                    get();
                    votedPollId = pollId;
                    statusLabel.setText("Your vote was received by the server.");
                    JOptionPane.showMessageDialog(StudentFrame.this,
                            "Your vote has been recorded.",
                            "Vote submitted", JOptionPane.INFORMATION_MESSAGE);
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    showError("Vote submission was interrupted.");
                } catch (ExecutionException exception) {
                    String message = messageFor(exception);
                    statusLabel.setText(message);
                    if (message.toLowerCase(Locale.ROOT).contains("already voted")) {
                        votedPollId = pollId;
                    }
                    showError(message);
                } finally {
                    setBusy(false);
                }
            }
        };
        worker.execute();
    }

    private void loadResults() {
        if (currentPoll == null) {
            return;
        }

        final String pollId = currentPoll.getId();
        setBusy(true);
        statusLabel.setText("Loading results...");
        SwingWorker<PollResults, Void> worker = new SwingWorker<PollResults, Void>() {
            @Override
            protected PollResults doInBackground() throws Exception {
                return client.getResults(pollId);
            }

            @Override
            protected void done() {
                try {
                    displayResults(get());
                    statusLabel.setText("Results updated.");
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    showError("Loading results was interrupted.");
                } catch (ExecutionException exception) {
                    showError(messageFor(exception));
                } finally {
                    setBusy(false);
                }
            }
        };
        worker.execute();
    }

    private void createResultsDialog() {
        resultsDialog = new JDialog(this, "Poll results", false);
        resultsDialog.setDefaultCloseOperation(JDialog.HIDE_ON_CLOSE);
        resultsDialog.setSize(420, 360);
        resultsDialog.setLocationRelativeTo(this);

        JPanel content = new JPanel(new BorderLayout(0, 12));
        content.setBorder(new EmptyBorder(18, 18, 18, 18));
        resultQuestion = new JLabel();
        resultQuestion.setFont(new Font("SansSerif", Font.BOLD, 17));
        resultRows = new JPanel(new GridLayout(0, 1, 0, 8));
        resultTotal = new JLabel();
        resultStatus = new JLabel("Results show the latest server counts.");
        resultStatus.setForeground(new Color(91, 107, 125));

        JButton closeButton = new JButton("Close");
        resultRefreshButton = new JButton("Refresh results");
        stylePrimaryButton(resultRefreshButton);
        resultRefreshButton.addActionListener(event -> refreshResultsDialog());
        closeButton.addActionListener(event -> resultsDialog.setVisible(false));

        JPanel bottom = new JPanel(new BorderLayout(0, 8));
        bottom.add(resultTotal, BorderLayout.NORTH);
        bottom.add(resultStatus, BorderLayout.CENTER);
        JPanel dialogButtons = new JPanel();
        dialogButtons.add(resultRefreshButton);
        dialogButtons.add(closeButton);
        bottom.add(dialogButtons, BorderLayout.SOUTH);

        content.add(resultQuestion, BorderLayout.NORTH);
        content.add(resultRows, BorderLayout.CENTER);
        content.add(bottom, BorderLayout.SOUTH);
        resultsDialog.setContentPane(content);
    }

    private void displayResults(PollResults results) {
        if (resultsDialog == null) {
            createResultsDialog();
        }
        updateResultsDialog(results);
        resultsDialog.setVisible(true);
    }

    private void refreshResultsDialog() {
        if (currentPoll == null) {
            return;
        }
        resultRefreshButton.setEnabled(false);
        resultStatus.setText("Refreshing...");
        final String pollId = currentPoll.getId();

        SwingWorker<PollResults, Void> worker = new SwingWorker<PollResults, Void>() {
            @Override
            protected PollResults doInBackground() throws Exception {
                return client.getResults(pollId);
            }

            @Override
            protected void done() {
                try {
                    updateResultsDialog(get());
                    resultStatus.setText("Results show the latest server counts.");
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    resultStatus.setText("Refreshing results was interrupted.");
                } catch (ExecutionException exception) {
                    resultStatus.setText(messageFor(exception));
                } finally {
                    resultRefreshButton.setEnabled(true);
                }
            }
        };
        worker.execute();
    }

    private void updateResultsDialog(PollResults results) {
        resultQuestion.setText("<html>" + escapeHtml(results.getPoll().getQuestion())
                + "</html>");
        resultRows.removeAll();
        for (int i = 0; i < results.getPoll().getOptions().size(); i++) {
            JLabel row = new JLabel(String.format("%s: %d vote(s) (%.1f%%)",
                    results.getPoll().getOptions().get(i),
                    results.getVoteCounts().get(i),
                    results.getPercentages().get(i)));
            row.setFont(new Font("SansSerif", Font.PLAIN, 15));
            resultRows.add(row);
        }
        resultTotal.setText("Total votes: " + results.getTotalVotes());
        resultRows.revalidate();
        resultRows.repaint();
    }

    private void setBusy(boolean busy) {
        this.busy = busy;
        updateButtons();
    }

    private void updateButtons() {
        boolean hasPoll = currentPoll != null;
        boolean alreadyVoted = hasPoll && currentPoll.getId().equals(votedPollId);
        submitButton.setEnabled(!busy && hasPoll && !alreadyVoted);
        refreshButton.setEnabled(!busy);
        resultsButton.setEnabled(!busy && hasPoll);
    }

    private void closeWindow() {
        try {
            client.close();
        } catch (IOException exception) {
            showError("Could not close the network connection: "
                    + exception.getMessage());
        }
        if (resultsDialog != null) {
            resultsDialog.dispose();
        }
        dispose();
    }

    private void showError(String message) {
        JOptionPane.showMessageDialog(this, message, "Unable to complete action",
                JOptionPane.ERROR_MESSAGE);
    }

    private String messageFor(ExecutionException exception) {
        Throwable cause = exception.getCause();
        return cause == null ? exception.getMessage() : cause.getMessage();
    }

    private String escapeHtml(String text) {
        return text.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;");
    }

    private static void stylePrimaryButton(JButton button) {
        button.setBackground(ACCENT_COLOR);
        button.setForeground(Color.WHITE);
        button.setFocusPainted(false);
        button.setBorder(new EmptyBorder(8, 12, 8, 12));
    }
}
