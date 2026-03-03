import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.UIManager;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.Serial;
import java.io.Serializable;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

public class QuizPortalApp extends JFrame {
    private static final int QUIZ_DURATION_SECONDS = 300;
    private static final String CARD_LOGIN = "login";
    private static final String CARD_PORTAL = "portal";
    private static final Dimension WINDOW_SIZE = new Dimension(980, 720);
    private static final int FORM_FIELD_HEIGHT = 30;

    private final DataStore dataStore = new DataStore();
    private final List<Question> questions = Question.defaultQuestions();

    private List<User> users;
    private Map<String, Attempt> attempts;
    private User currentUser;
    private Attempt currentAttempt;

    private final CardLayout cardLayout = new CardLayout();
    private final JPanel rootPanel = new JPanel(cardLayout);

    private JTextField loginField;
    private JPasswordField loginPasswordField;
    private JLabel loginMessageLabel;

    private JLabel welcomeLabel;
    private JLabel sessionStartedLabel;

    private JTextField profileNameField;
    private JTextField profileUsernameField;
    private JTextField profileEmailField;
    private JLabel profileMessageLabel;

    private JPasswordField currentPasswordField;
    private JPasswordField newPasswordField;
    private JPasswordField confirmPasswordField;
    private JLabel passwordMessageLabel;

    private JLabel timerLabel;
    private JLabel quizMessageLabel;
    private JLabel resultLabel;
    private JButton submitButton;
    private JButton startNewSessionButton;
    private JPanel questionListPanel;
    private final Map<String, List<JRadioButton>> answerButtons = new LinkedHashMap<>();

    private Timer quizTimer;
    private long sessionStartedAt;

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            setNativeLookAndFeel();
            QuizPortalApp app = new QuizPortalApp();
            app.setVisible(true);
        });
    }

    public QuizPortalApp() {
        super("MCQ Assessment Portal - Java");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLayout(new BorderLayout());

        users = dataStore.loadUsers();
        attempts = dataStore.loadAttempts();

        seedDefaultUserIfRequired();

        rootPanel.add(buildLoginPanel(), CARD_LOGIN);
        rootPanel.add(buildPortalPanel(), CARD_PORTAL);

        add(rootPanel, BorderLayout.CENTER);
        setSize(WINDOW_SIZE);
        setMinimumSize(WINDOW_SIZE);
        setLocationRelativeTo(null);
        showLoginView();
    }

    private static void setNativeLookAndFeel() {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
            // Keep default LAF when native LAF is unavailable.
        }
    }

    private void seedDefaultUserIfRequired() {
        if (!users.isEmpty()) {
            return;
        }

        users.add(new User(
            "u1",
            "Demo Student",
            "student",
            "student@example.com",
            "password123"
        ));
        dataStore.saveUsers(users);
    }

    private JPanel buildLoginPanel() {
        JPanel panel = createFormPanel(220);

        JLabel title = new JLabel("Login");
        title.setAlignmentX(JComponent.LEFT_ALIGNMENT);
        loginField = new JTextField();
        loginPasswordField = new JPasswordField();
        configureInputField(loginField);
        configureInputField(loginPasswordField);

        loginMessageLabel = new JLabel(" ");
        loginMessageLabel.setAlignmentX(JComponent.LEFT_ALIGNMENT);

        JButton loginButton = new JButton("Login");
        loginButton.setAlignmentX(JComponent.LEFT_ALIGNMENT);

        loginButton.addActionListener(e -> handleLogin());

        panel.add(title);
        panel.add(Box.createVerticalStrut(8));
        panel.add(createLeftAlignedLabel("Username or Email"));
        panel.add(loginField);
        panel.add(Box.createVerticalStrut(8));
        panel.add(createLeftAlignedLabel("Password"));
        panel.add(loginPasswordField);
        panel.add(Box.createVerticalStrut(10));
        panel.add(loginButton);
        panel.add(Box.createVerticalStrut(10));
        panel.add(createLeftAlignedLabel("Demo: student / password123"));
        panel.add(loginMessageLabel);
        return panel;
    }

    private JPanel buildPortalPanel() {
        JPanel container = new JPanel(new BorderLayout(10, 10));
        container.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        container.add(buildTopBar(), BorderLayout.NORTH);
        container.add(buildTabs(), BorderLayout.CENTER);
        return container;
    }

    private JPanel buildTopBar() {
        JPanel top = new JPanel(new BorderLayout());
        top.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createEtchedBorder(),
            BorderFactory.createEmptyBorder(8, 8, 8, 8)
        ));

        JPanel left = new JPanel(new GridLayout(0, 1));
        welcomeLabel = new JLabel("Welcome");
        sessionStartedLabel = new JLabel("Session started:");
        left.add(welcomeLabel);
        left.add(sessionStartedLabel);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        JButton closeSessionButton = new JButton("Close Session");
        JButton logoutButton = new JButton("Logout");
        closeSessionButton.addActionListener(e -> handleCloseSession());
        logoutButton.addActionListener(e -> handleLogout());
        right.add(closeSessionButton);
        right.add(logoutButton);

        top.add(left, BorderLayout.WEST);
        top.add(right, BorderLayout.EAST);
        return top;
    }

    private JTabbedPane buildTabs() {
        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Quiz", buildQuizTab());
        tabs.addTab("Profile", buildProfileTab());
        tabs.addTab("Password", buildPasswordTab());
        return tabs;
    }

    private JComponent buildQuizTab() {
        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

        JPanel header = new JPanel(new BorderLayout());
        timerLabel = new JLabel("Time Left: 00:00");
        quizMessageLabel = new JLabel(" ");
        header.add(timerLabel, BorderLayout.WEST);
        header.add(quizMessageLabel, BorderLayout.EAST);

        questionListPanel = new JPanel();
        questionListPanel.setLayout(new BoxLayout(questionListPanel, BoxLayout.Y_AXIS));

        JScrollPane scrollPane = new JScrollPane(questionListPanel);
        scrollPane.getVerticalScrollBar().setUnitIncrement(14);
        scrollPane.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);

        JPanel footer = new JPanel(new BorderLayout());
        JPanel buttonRow = new JPanel(new FlowLayout(FlowLayout.LEFT));
        submitButton = new JButton("Submit Answers");
        startNewSessionButton = new JButton("Start New Session");
        startNewSessionButton.setVisible(false);

        submitButton.addActionListener(e -> submitAttempt("manual_submit"));
        startNewSessionButton.addActionListener(e -> startNewSession());

        buttonRow.add(submitButton);
        buttonRow.add(startNewSessionButton);

        resultLabel = new JLabel(" ");
        footer.add(buttonRow, BorderLayout.NORTH);
        footer.add(resultLabel, BorderLayout.SOUTH);

        panel.add(header, BorderLayout.NORTH);
        panel.add(scrollPane, BorderLayout.CENTER);
        panel.add(footer, BorderLayout.SOUTH);
        return panel;
    }

    private JComponent buildProfileTab() {
        JPanel panel = createFormPanel(80);

        profileNameField = new JTextField();
        profileUsernameField = new JTextField();
        profileEmailField = new JTextField();
        configureInputField(profileNameField);
        configureInputField(profileUsernameField);
        configureInputField(profileEmailField);

        profileMessageLabel = new JLabel(" ");
        profileMessageLabel.setAlignmentX(JComponent.LEFT_ALIGNMENT);

        JButton saveProfileButton = new JButton("Save Profile");
        saveProfileButton.setAlignmentX(JComponent.LEFT_ALIGNMENT);
        saveProfileButton.addActionListener(e -> handleProfileUpdate());

        panel.add(createLeftAlignedLabel("Full Name"));
        panel.add(profileNameField);
        panel.add(Box.createVerticalStrut(8));
        panel.add(createLeftAlignedLabel("Username"));
        panel.add(profileUsernameField);
        panel.add(Box.createVerticalStrut(8));
        panel.add(createLeftAlignedLabel("Email"));
        panel.add(profileEmailField);
        panel.add(Box.createVerticalStrut(10));
        panel.add(saveProfileButton);
        panel.add(Box.createVerticalStrut(10));
        panel.add(profileMessageLabel);
        return panel;
    }

    private JComponent buildPasswordTab() {
        JPanel panel = createFormPanel(80);

        currentPasswordField = new JPasswordField();
        newPasswordField = new JPasswordField();
        confirmPasswordField = new JPasswordField();
        configureInputField(currentPasswordField);
        configureInputField(newPasswordField);
        configureInputField(confirmPasswordField);

        passwordMessageLabel = new JLabel(" ");
        passwordMessageLabel.setAlignmentX(JComponent.LEFT_ALIGNMENT);

        JButton updatePasswordButton = new JButton("Update Password");
        updatePasswordButton.setAlignmentX(JComponent.LEFT_ALIGNMENT);
        updatePasswordButton.addActionListener(e -> handlePasswordUpdate());

        panel.add(createLeftAlignedLabel("Current Password"));
        panel.add(currentPasswordField);
        panel.add(Box.createVerticalStrut(8));
        panel.add(createLeftAlignedLabel("New Password"));
        panel.add(newPasswordField);
        panel.add(Box.createVerticalStrut(8));
        panel.add(createLeftAlignedLabel("Confirm New Password"));
        panel.add(confirmPasswordField);
        panel.add(Box.createVerticalStrut(10));
        panel.add(updatePasswordButton);
        panel.add(Box.createVerticalStrut(10));
        panel.add(passwordMessageLabel);
        return panel;
    }

    private JPanel createFormPanel(int horizontalPadding) {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setBorder(BorderFactory.createEmptyBorder(20, horizontalPadding, 20, horizontalPadding));
        return panel;
    }

    private JLabel createLeftAlignedLabel(String text) {
        JLabel label = new JLabel(text);
        label.setAlignmentX(JComponent.LEFT_ALIGNMENT);
        return label;
    }

    private void configureInputField(JComponent inputField) {
        inputField.setAlignmentX(JComponent.LEFT_ALIGNMENT);
        inputField.setMaximumSize(new Dimension(Integer.MAX_VALUE, FORM_FIELD_HEIGHT));
        Dimension preferred = inputField.getPreferredSize();
        inputField.setPreferredSize(new Dimension(preferred.width, FORM_FIELD_HEIGHT));
    }

    private void handleLogin() {
        clearLabel(loginMessageLabel);
        String loginInput = loginField.getText().trim().toLowerCase(Locale.ROOT);
        String passwordInput = new String(loginPasswordField.getPassword());

        if (loginInput.isEmpty() || passwordInput.isEmpty()) {
            setLabel(loginMessageLabel, "Enter login and password.");
            return;
        }

        User user = findUserByLogin(loginInput);
        if (user == null || !user.password.equals(passwordInput)) {
            setLabel(loginMessageLabel, "Invalid credentials.");
            return;
        }

        currentUser = user;
        sessionStartedAt = System.currentTimeMillis();
        populateProfileFields();
        loadOrCreateAttempt();
        renderQuiz();
        startQuizTimer();

        welcomeLabel.setText("Welcome, " + currentUser.fullName);
        sessionStartedLabel.setText("Session started: " + formatDateTime(sessionStartedAt));
        loginField.setText("");
        loginPasswordField.setText("");
        cardLayout.show(rootPanel, CARD_PORTAL);
    }

    private User findUserByLogin(String loginInput) {
        for (User user : users) {
            if (user.username.equalsIgnoreCase(loginInput) || user.email.equalsIgnoreCase(loginInput)) {
                return user;
            }
        }
        return null;
    }

    private void handleLogout() {
        stopQuizTimer();
        currentUser = null;
        currentAttempt = null;
        sessionStartedAt = 0L;
        showLoginView();
    }

    private void handleCloseSession() {
        if (currentAttempt == null) {
            return;
        }

        if (currentAttempt.submittedAt == null) {
            submitAttempt("manual_close");
            setLabel(quizMessageLabel, "Session closed and quiz submitted.");
            return;
        }

        setLabel(quizMessageLabel, "Session already closed. Start a new session or logout.");
    }

    private void handleProfileUpdate() {
        if (currentUser == null) {
            return;
        }

        clearLabel(profileMessageLabel);

        String fullName = profileNameField.getText().trim();
        String username = profileUsernameField.getText().trim();
        String email = profileEmailField.getText().trim().toLowerCase(Locale.ROOT);

        if (fullName.isEmpty() || username.isEmpty() || email.isEmpty()) {
            setLabel(profileMessageLabel, "All profile fields are required.");
            return;
        }

        for (User candidate : users) {
            if (candidate.id.equals(currentUser.id)) {
                continue;
            }
            if (candidate.username.equalsIgnoreCase(username) || candidate.email.equalsIgnoreCase(email)) {
                setLabel(profileMessageLabel, "Username or email is already in use.");
                return;
            }
        }

        currentUser.fullName = fullName;
        currentUser.username = username;
        currentUser.email = email;
        dataStore.saveUsers(users);
        welcomeLabel.setText("Welcome, " + currentUser.fullName);
        setLabel(profileMessageLabel, "Profile updated successfully.");
    }

    private void handlePasswordUpdate() {
        if (currentUser == null) {
            return;
        }

        clearLabel(passwordMessageLabel);
        String currentPassword = new String(currentPasswordField.getPassword());
        String newPassword = new String(newPasswordField.getPassword());
        String confirmPassword = new String(confirmPasswordField.getPassword());

        if (currentPassword.isEmpty() || newPassword.isEmpty() || confirmPassword.isEmpty()) {
            setLabel(passwordMessageLabel, "Fill all password fields.");
            return;
        }

        if (!currentUser.password.equals(currentPassword)) {
            setLabel(passwordMessageLabel, "Current password is incorrect.");
            return;
        }

        if (newPassword.length() < 6) {
            setLabel(passwordMessageLabel, "New password must be at least 6 characters.");
            return;
        }

        if (!newPassword.equals(confirmPassword)) {
            setLabel(passwordMessageLabel, "Password confirmation does not match.");
            return;
        }

        if (newPassword.equals(currentPassword)) {
            setLabel(passwordMessageLabel, "New password must be different.");
            return;
        }

        currentUser.password = newPassword;
        dataStore.saveUsers(users);
        currentPasswordField.setText("");
        newPasswordField.setText("");
        confirmPasswordField.setText("");
        setLabel(passwordMessageLabel, "Password updated successfully.");
    }

    private void loadOrCreateAttempt() {
        Attempt attempt = attempts.get(currentUser.id);
        if (attempt == null) {
            attempt = createNewAttempt();
            attempts.put(currentUser.id, attempt);
            dataStore.saveAttempts(attempts);
        }

        if (attempt.submittedAt == null && System.currentTimeMillis() >= attempt.deadlineEpochMs) {
            finalizeAttempt(attempt, "auto_timeout");
            dataStore.saveAttempts(attempts);
        }

        currentAttempt = attempt;
    }

    private Attempt createNewAttempt() {
        long start = System.currentTimeMillis();
        return new Attempt(
            start,
            start + (QUIZ_DURATION_SECONDS * 1000L),
            new HashMap<>(),
            null,
            null,
            0,
            questions.size()
        );
    }

    private void renderQuiz() {
        questionListPanel.removeAll();
        answerButtons.clear();

        boolean locked = currentAttempt == null || currentAttempt.submittedAt != null;
        if (currentAttempt == null) {
            questionListPanel.revalidate();
            questionListPanel.repaint();
            return;
        }

        for (int i = 0; i < questions.size(); i++) {
            Question question = questions.get(i);
            JPanel questionPanel = new JPanel(new BorderLayout(0, 8));
            questionPanel.setAlignmentX(JComponent.LEFT_ALIGNMENT);
            questionPanel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createEtchedBorder(),
                BorderFactory.createEmptyBorder(10, 10, 10, 10)
            ));

            JTextArea questionTextArea = new JTextArea((i + 1) + ". " + question.text);
            questionTextArea.setEditable(false);
            questionTextArea.setFocusable(false);
            questionTextArea.setLineWrap(true);
            questionTextArea.setWrapStyleWord(true);
            questionTextArea.setBorder(null);
            questionTextArea.setOpaque(false);
            questionTextArea.setColumns(65);
            questionTextArea.setFont(questionTextArea.getFont().deriveFont(Font.BOLD));

            JPanel optionsPanel = new JPanel();
            optionsPanel.setLayout(new BoxLayout(optionsPanel, BoxLayout.Y_AXIS));
            optionsPanel.setOpaque(false);

            ButtonGroup group = new ButtonGroup();
            List<JRadioButton> buttons = new ArrayList<>();

            for (int optionIndex = 0; optionIndex < question.options.size(); optionIndex++) {
                String optionText = question.options.get(optionIndex);
                JRadioButton radioButton = new JRadioButton(optionText);
                radioButton.setAlignmentX(JComponent.LEFT_ALIGNMENT);
                int selectedValue = optionIndex;
                radioButton.addActionListener(e -> {
                    if (currentAttempt == null || currentAttempt.submittedAt != null) {
                        return;
                    }
                    currentAttempt.answers.put(question.id, selectedValue);
                    persistAttempt();
                });

                Integer previouslySelected = currentAttempt.answers.get(question.id);
                if (previouslySelected != null && previouslySelected == optionIndex) {
                    radioButton.setSelected(true);
                }

                radioButton.setEnabled(!locked);
                group.add(radioButton);
                optionsPanel.add(radioButton);
                optionsPanel.add(Box.createVerticalStrut(4));
                buttons.add(radioButton);
            }

            answerButtons.put(question.id, buttons);
            questionPanel.add(questionTextArea, BorderLayout.NORTH);
            questionPanel.add(optionsPanel, BorderLayout.CENTER);
            questionListPanel.add(questionPanel);
            questionListPanel.add(Box.createVerticalStrut(8));
        }

        submitButton.setEnabled(!locked);
        startNewSessionButton.setVisible(locked);
        showResultSummary();
        questionListPanel.revalidate();
        questionListPanel.repaint();
    }

    private void startQuizTimer() {
        stopQuizTimer();
        updateTimerLabel();

        if (currentAttempt == null || currentAttempt.submittedAt != null) {
            return;
        }

        quizTimer = new Timer(1000, e -> {
            if (currentAttempt == null || currentAttempt.submittedAt != null) {
                stopQuizTimer();
                return;
            }

            long remainingSeconds = getRemainingSeconds();
            updateTimerLabel();
            if (remainingSeconds <= 0) {
                submitAttempt("auto_timeout");
                setLabel(quizMessageLabel, "Time finished. Quiz auto-submitted.");
            }
        });
        quizTimer.start();
    }

    private void stopQuizTimer() {
        if (quizTimer != null) {
            quizTimer.stop();
            quizTimer = null;
        }
    }

    private long getRemainingSeconds() {
        if (currentAttempt == null || currentAttempt.submittedAt != null) {
            return 0;
        }
        long remainingMs = currentAttempt.deadlineEpochMs - System.currentTimeMillis();
        long remainingSeconds = (long) Math.ceil(remainingMs / 1000.0);
        return Math.max(0, remainingSeconds);
    }

    private void updateTimerLabel() {
        long remaining = getRemainingSeconds();
        long minutes = remaining / 60;
        long seconds = remaining % 60;
        timerLabel.setText(String.format("Time Left: %02d:%02d", minutes, seconds));
    }

    private void submitAttempt(String submittedBy) {
        if (currentAttempt == null || currentAttempt.submittedAt != null) {
            return;
        }

        finalizeAttempt(currentAttempt, submittedBy);
        persistAttempt();
        stopQuizTimer();
        renderQuiz();

        if ("manual_submit".equals(submittedBy)) {
            setLabel(quizMessageLabel, "Quiz submitted successfully.");
        } else if ("manual_close".equals(submittedBy)) {
            setLabel(quizMessageLabel, "Session closed and quiz submitted.");
        } else if ("auto_timeout".equals(submittedBy)) {
            setLabel(quizMessageLabel, "Time finished. Quiz auto-submitted.");
        }
    }

    private void finalizeAttempt(Attempt attempt, String mode) {
        int score = 0;
        for (Question question : questions) {
            Integer answer = attempt.answers.get(question.id);
            if (answer != null && answer == question.correctOptionIndex) {
                score++;
            }
        }
        attempt.score = score;
        attempt.total = questions.size();
        attempt.submittedAt = System.currentTimeMillis();
        attempt.submittedBy = mode;
    }

    private void showResultSummary() {
        if (currentAttempt == null || currentAttempt.submittedAt == null) {
            resultLabel.setText(" ");
            return;
        }

        int answered = currentAttempt.answers.size();
        int percentage = (int) Math.round((currentAttempt.score * 100.0) / currentAttempt.total);
        String mode = switch (currentAttempt.submittedBy) {
            case "manual_submit" -> "Manual submit";
            case "manual_close" -> "Closed session";
            case "auto_timeout" -> "Auto timeout";
            default -> "Unknown";
        };

        resultLabel.setText(
            "Result: " + currentAttempt.score + "/" + currentAttempt.total +
            " (" + percentage + "%), Answered: " + answered + "/" + currentAttempt.total +
            ", Mode: " + mode + ", Submitted: " + formatDateTime(currentAttempt.submittedAt)
        );
    }

    private void startNewSession() {
        if (currentUser == null) {
            return;
        }

        currentAttempt = createNewAttempt();
        attempts.put(currentUser.id, currentAttempt);
        dataStore.saveAttempts(attempts);

        clearLabel(quizMessageLabel);
        renderQuiz();
        startQuizTimer();
    }

    private void persistAttempt() {
        if (currentUser == null || currentAttempt == null) {
            return;
        }
        attempts.put(currentUser.id, currentAttempt);
        dataStore.saveAttempts(attempts);
    }

    private void populateProfileFields() {
        if (currentUser == null) {
            return;
        }
        profileNameField.setText(currentUser.fullName);
        profileUsernameField.setText(currentUser.username);
        profileEmailField.setText(currentUser.email);
        currentPasswordField.setText("");
        newPasswordField.setText("");
        confirmPasswordField.setText("");
        clearLabel(profileMessageLabel);
        clearLabel(passwordMessageLabel);
        clearLabel(quizMessageLabel);
        clearLabel(resultLabel);
    }

    private void showLoginView() {
        clearLabel(loginMessageLabel);
        clearLabel(quizMessageLabel);
        clearLabel(profileMessageLabel);
        clearLabel(passwordMessageLabel);
        clearLabel(resultLabel);
        timerLabelSafeSet("Time Left: 00:00");
        cardLayout.show(rootPanel, CARD_LOGIN);
    }

    private void timerLabelSafeSet(String text) {
        if (timerLabel != null) {
            timerLabel.setText(text);
        }
    }

    private String formatDateTime(long epochMs) {
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date(epochMs));
    }

    private void setLabel(JLabel label, String value) {
        label.setText(value);
    }

    private void clearLabel(JLabel label) {
        label.setText(" ");
    }

    private static final class DataStore {
        private static final Path DATA_DIR = Path.of("data");
        private static final Path USERS_FILE = DATA_DIR.resolve("users.dat");
        private static final Path ATTEMPTS_FILE = DATA_DIR.resolve("attempts.dat");

        List<User> loadUsers() {
            Object value = readObject(USERS_FILE.toFile());
            if (value instanceof List<?> rawList) {
                List<User> loaded = new ArrayList<>();
                for (Object item : rawList) {
                    if (item instanceof User user) {
                        loaded.add(user);
                    }
                }
                return loaded;
            }
            return new ArrayList<>();
        }

        void saveUsers(List<User> users) {
            writeObject(USERS_FILE.toFile(), users);
        }

        Map<String, Attempt> loadAttempts() {
            Object value = readObject(ATTEMPTS_FILE.toFile());
            if (value instanceof Map<?, ?> rawMap) {
                Map<String, Attempt> loaded = new HashMap<>();
                for (Map.Entry<?, ?> entry : rawMap.entrySet()) {
                    if (entry.getKey() instanceof String key && entry.getValue() instanceof Attempt attempt) {
                        loaded.put(key, attempt);
                    }
                }
                return loaded;
            }
            return new HashMap<>();
        }

        void saveAttempts(Map<String, Attempt> attempts) {
            writeObject(ATTEMPTS_FILE.toFile(), attempts);
        }

        private Object readObject(File file) {
            if (!file.exists()) {
                return null;
            }

            try (ObjectInputStream input = new ObjectInputStream(new FileInputStream(file))) {
                return input.readObject();
            } catch (Exception ignored) {
                return null;
            }
        }

        private void writeObject(File file, Object value) {
            try {
                Files.createDirectories(DATA_DIR);
                try (ObjectOutputStream output = new ObjectOutputStream(new FileOutputStream(file))) {
                    output.writeObject(value);
                }
            } catch (IOException exception) {
                JOptionPane.showMessageDialog(
                    null,
                    "Failed to persist data: " + exception.getMessage(),
                    "Persistence Error",
                    JOptionPane.ERROR_MESSAGE
                );
            }
        }
    }

    private static final class Question implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;

        final String id;
        final String text;
        final List<String> options;
        final int correctOptionIndex;

        Question(String id, String text, List<String> options, int correctOptionIndex) {
            this.id = id;
            this.text = text;
            this.options = options;
            this.correctOptionIndex = correctOptionIndex;
        }

        static List<Question> defaultQuestions() {
            List<Question> list = new ArrayList<>();
            list.add(new Question(
                "q1",
                "Which data structure uses Last-In-First-Out order?",
                List.of("Queue", "Stack", "Tree", "Graph"),
                1
            ));
            list.add(new Question(
                "q2",
                "What is the output type of 5 / 2 in Java?",
                List.of("int", "double", "boolean", "String"),
                0
            ));
            list.add(new Question(
                "q3",
                "Which keyword declares a constant in Java?",
                List.of("const", "let", "final", "static"),
                2
            ));
            list.add(new Question(
                "q4",
                "Which collection allows duplicate elements?",
                List.of("Set", "Map", "List", "EnumSet"),
                2
            ));
            list.add(new Question(
                "q5",
                "Which interface is implemented by ArrayList?",
                List.of("Queue", "List", "Deque", "SortedSet"),
                1
            ));
            return list;
        }
    }

    private static final class User implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;

        final String id;
        String fullName;
        String username;
        String email;
        String password;

        User(String id, String fullName, String username, String email, String password) {
            this.id = id == null ? UUID.randomUUID().toString() : id;
            this.fullName = fullName;
            this.username = username;
            this.email = email;
            this.password = password;
        }
    }

    private static final class Attempt implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;

        final long startedAt;
        final long deadlineEpochMs;
        final Map<String, Integer> answers;
        Long submittedAt;
        String submittedBy;
        int score;
        int total;

        Attempt(
            long startedAt,
            long deadlineEpochMs,
            Map<String, Integer> answers,
            Long submittedAt,
            String submittedBy,
            int score,
            int total
        ) {
            this.startedAt = startedAt;
            this.deadlineEpochMs = deadlineEpochMs;
            this.answers = answers;
            this.submittedAt = submittedAt;
            this.submittedBy = submittedBy;
            this.score = score;
            this.total = total;
        }
    }
}
