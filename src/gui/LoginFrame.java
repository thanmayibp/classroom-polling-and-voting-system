package gui;

import client.PollClient;
import client.StudentFrame;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.io.IOException;
import java.util.concurrent.ExecutionException;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.border.EmptyBorder;

/**
 * Student sign-in window. It connects and registers before opening the poll.
 */
public class LoginFrame extends JFrame {
    private static final Color PAGE_COLOR = new Color(242, 246, 251);
    private static final Color ACCENT_COLOR = new Color(39, 93, 160);

    private final JTextField nameField = new JTextField();
    private final JTextField hostField = new JTextField("127.0.0.1");
    private final JTextField portField = new JTextField("5000");
    private final JButton connectButton = new JButton("Connect to poll");
    private final JLabel statusLabel = new JLabel("Enter your name and server details.");

    public LoginFrame() {
        super("Classroom Polling - Student Login");
        buildWindow();
    }

    private void buildWindow() {
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setSize(470, 450);
        setMinimumSize(new Dimension(420, 400));
        setLocationRelativeTo(null);

        JPanel page = new JPanel(new BorderLayout());
        page.setBackground(PAGE_COLOR);
        page.setBorder(new EmptyBorder(24, 28, 24, 28));

        JLabel title = new JLabel("Join your classroom poll");
        title.setFont(new Font("SansSerif", Font.BOLD, 24));
        title.setForeground(new Color(32, 48, 68));
        JLabel subtitle = new JLabel("Connect to your teacher's server to participate.",
                SwingConstants.LEFT);
        subtitle.setForeground(new Color(91, 107, 125));

        JPanel heading = new JPanel(new BorderLayout(0, 6));
        heading.setOpaque(false);
        heading.add(title, BorderLayout.NORTH);
        heading.add(subtitle, BorderLayout.CENTER);
        page.add(heading, BorderLayout.NORTH);

        JPanel form = new JPanel(new java.awt.GridLayout(0, 1, 0, 7));
        form.setBackground(Color.WHITE);
        form.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(219, 227, 236)),
                new EmptyBorder(18, 18, 18, 18)));
        form.add(fieldLabel("Student name"));
        form.add(nameField);
        form.add(fieldLabel("Server IP address"));
        form.add(hostField);
        form.add(fieldLabel("Server port"));
        form.add(portField);
        form.add(new JLabel());

        connectButton.setBackground(ACCENT_COLOR);
        connectButton.setForeground(Color.WHITE);
        connectButton.setFocusPainted(false);
        connectButton.setBorder(new EmptyBorder(10, 12, 10, 12));
        form.add(connectButton);
        page.add(form, BorderLayout.CENTER);

        statusLabel.setForeground(new Color(75, 91, 110));
        statusLabel.setBorder(new EmptyBorder(12, 2, 0, 2));
        page.add(statusLabel, BorderLayout.SOUTH);
        setContentPane(page);

        connectButton.addActionListener(event -> connectToServer());
    }

    private JLabel fieldLabel(String text) {
        JLabel label = new JLabel(text);
        label.setFont(new Font("SansSerif", Font.BOLD, 13));
        label.setForeground(new Color(44, 62, 82));
        return label;
    }

    private void connectToServer() {
        String studentName = nameField.getText().trim();
        String host = hostField.getText().trim();
        int port;
        if (studentName.isEmpty()) {
            showError("Enter your student name.");
            return;
        }
        if (host.isEmpty()) {
            showError("Enter the server IP address.");
            return;
        }
        try {
            port = Integer.parseInt(portField.getText().trim());
            if (port < 1 || port > 65535) {
                showError("Port must be from 1 to 65535.");
                return;
            }
        } catch (NumberFormatException exception) {
            showError("Port must be a whole number.");
            return;
        }

        final String name = studentName;
        final String serverHost = host;
        final int serverPort = port;
        connectButton.setEnabled(false);
        statusLabel.setText("Connecting and registering...");

        SwingWorker<PollClient, Void> worker = new SwingWorker<PollClient, Void>() {
            @Override
            protected PollClient doInBackground() throws Exception {
                PollClient client = new PollClient(serverHost, serverPort);
                try {
                    client.register(name);
                    return client;
                } catch (IOException | RuntimeException exception) {
                    try {
                        client.close();
                    } catch (IOException closeException) {
                        exception.addSuppressed(closeException);
                    }
                    throw exception;
                }
            }

            @Override
            protected void done() {
                try {
                    PollClient client = get();
                    new StudentFrame(name, client).setVisible(true);
                    dispose();
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    showConnectionError("Connection was interrupted.");
                } catch (ExecutionException exception) {
                    Throwable cause = exception.getCause();
                    String message = cause == null
                            ? exception.getMessage()
                            : cause.getMessage();
                    showConnectionError(message);
                }
            }
        };
        worker.execute();
    }

    private void showConnectionError(String message) {
        statusLabel.setText("Could not connect to the server.");
        connectButton.setEnabled(true);
        showError(message);
    }

    private void showError(String message) {
        JOptionPane.showMessageDialog(this, message, "Connection problem",
                JOptionPane.ERROR_MESSAGE);
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new LoginFrame().setVisible(true));
    }
}
