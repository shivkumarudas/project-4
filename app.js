const STORAGE_KEYS = {
  users: "mcq_portal_users_v1",
  attempts: "mcq_portal_attempts_v1"
};

const SESSION_KEY = "mcq_portal_session_v1";
const QUIZ_DURATION_SECONDS = 300;

const QUESTIONS = [
  {
    id: "q1",
    text: "Which data structure uses Last-In-First-Out order?",
    options: ["Queue", "Stack", "Tree", "Graph"],
    correctOption: 1
  },
  {
    id: "q2",
    text: "What is the output type of 5 / 2 in JavaScript?",
    options: ["Integer", "Float", "Boolean", "String"],
    correctOption: 1
  },
  {
    id: "q3",
    text: "Which keyword declares a block-scoped variable?",
    options: ["var", "static", "let", "define"],
    correctOption: 2
  },
  {
    id: "q4",
    text: "Which HTTP method is typically used for updating resources?",
    options: ["GET", "POST", "PUT", "TRACE"],
    correctOption: 2
  },
  {
    id: "q5",
    text: "Which SQL clause is used to filter grouped records?",
    options: ["WHERE", "HAVING", "ORDER BY", "LIMIT"],
    correctOption: 1
  }
];

const state = {
  users: [],
  attempts: {},
  currentUser: null,
  currentAttempt: null,
  timerHandle: null
};

const elements = {
  authView: document.getElementById("authView"),
  portalView: document.getElementById("portalView"),
  loginForm: document.getElementById("loginForm"),
  loginInput: document.getElementById("loginInput"),
  passwordInput: document.getElementById("passwordInput"),
  authMessage: document.getElementById("authMessage"),

  welcomeTitle: document.getElementById("welcomeTitle"),
  sessionStarted: document.getElementById("sessionStarted"),
  logoutBtn: document.getElementById("logoutBtn"),
  closeSessionBtn: document.getElementById("closeSessionBtn"),
  toggleProfileBtn: document.getElementById("toggleProfileBtn"),
  togglePasswordBtn: document.getElementById("togglePasswordBtn"),

  profilePanel: document.getElementById("profilePanel"),
  passwordPanel: document.getElementById("passwordPanel"),
  profileForm: document.getElementById("profileForm"),
  fullNameInput: document.getElementById("fullNameInput"),
  usernameInput: document.getElementById("usernameInput"),
  emailInput: document.getElementById("emailInput"),
  profileMessage: document.getElementById("profileMessage"),

  passwordForm: document.getElementById("passwordForm"),
  currentPasswordInput: document.getElementById("currentPasswordInput"),
  newPasswordInput: document.getElementById("newPasswordInput"),
  confirmPasswordInput: document.getElementById("confirmPasswordInput"),
  passwordMessage: document.getElementById("passwordMessage"),

  timerBadge: document.getElementById("timerBadge"),
  quizForm: document.getElementById("quizForm"),
  submitQuizBtn: document.getElementById("submitQuizBtn"),
  startNewSessionBtn: document.getElementById("startNewSessionBtn"),
  quizMessage: document.getElementById("quizMessage"),
  resultPanel: document.getElementById("resultPanel")
};

document.addEventListener("DOMContentLoaded", init);

function init() {
  state.users = loadUsers();
  state.attempts = loadAttempts();
  bindEvents();
  restoreSession();
}

function bindEvents() {
  elements.loginForm.addEventListener("submit", handleLogin);
  elements.logoutBtn.addEventListener("click", handleLogout);
  elements.closeSessionBtn.addEventListener("click", handleCloseSession);
  elements.toggleProfileBtn.addEventListener("click", toggleProfilePanel);
  elements.togglePasswordBtn.addEventListener("click", togglePasswordPanel);
  elements.profileForm.addEventListener("submit", handleProfileUpdate);
  elements.passwordForm.addEventListener("submit", handlePasswordUpdate);
  elements.quizForm.addEventListener("change", handleAnswerSelection);
  elements.submitQuizBtn.addEventListener("click", () => submitAttempt("manual_submit"));
  elements.startNewSessionBtn.addEventListener("click", startNewSession);

  window.addEventListener("beforeunload", () => {
    persistCurrentAttempt();
  });
}

function loadUsers() {
  const rawUsers = safeParse(localStorage.getItem(STORAGE_KEYS.users), []);
  if (rawUsers.length > 0) {
    return rawUsers;
  }

  const seededUsers = [
    {
      id: "u1",
      fullName: "Demo Student",
      username: "student",
      email: "student@example.com",
      password: "password123"
    }
  ];
  localStorage.setItem(STORAGE_KEYS.users, JSON.stringify(seededUsers));
  return seededUsers;
}

function saveUsers() {
  localStorage.setItem(STORAGE_KEYS.users, JSON.stringify(state.users));
}

function loadAttempts() {
  return safeParse(localStorage.getItem(STORAGE_KEYS.attempts), {});
}

function saveAttempts() {
  localStorage.setItem(STORAGE_KEYS.attempts, JSON.stringify(state.attempts));
}

function restoreSession() {
  const session = safeParse(sessionStorage.getItem(SESSION_KEY), null);
  if (!session || !session.userId) {
    showAuthView();
    return;
  }

  const user = state.users.find((item) => item.id === session.userId);
  if (!user) {
    clearSession();
    showAuthView();
    return;
  }

  state.currentUser = user;
  showPortalView(session.startedAt);
}

function handleLogin(event) {
  event.preventDefault();
  clearMessage(elements.authMessage);

  const loginValue = elements.loginInput.value.trim().toLowerCase();
  const passwordValue = elements.passwordInput.value;

  if (!loginValue || !passwordValue) {
    setMessage(elements.authMessage, "Enter login and password.", "error");
    return;
  }

  const user = state.users.find((candidate) => {
    return (
      candidate.username.toLowerCase() === loginValue ||
      candidate.email.toLowerCase() === loginValue
    );
  });

  if (!user || user.password !== passwordValue) {
    setMessage(elements.authMessage, "Invalid credentials.", "error");
    return;
  }

  state.currentUser = user;
  const startedAt = Date.now();
  sessionStorage.setItem(
    SESSION_KEY,
    JSON.stringify({
      userId: user.id,
      startedAt
    })
  );

  elements.loginForm.reset();
  showPortalView(startedAt);
}

function handleLogout() {
  clearTimer();
  state.currentUser = null;
  state.currentAttempt = null;
  clearSession();
  hidePanels();
  showAuthView();
  setMessage(elements.authMessage, "Logged out.", "success");
}

function handleCloseSession() {
  if (!state.currentAttempt) {
    return;
  }

  if (!state.currentAttempt.submittedAt) {
    submitAttempt("manual_close");
    setMessage(elements.quizMessage, "Session closed and quiz submitted.", "warning");
    return;
  }

  setMessage(
    elements.quizMessage,
    "Session already closed. Start a new quiz session or logout.",
    "info"
  );
}

function showAuthView() {
  elements.authView.classList.remove("hidden");
  elements.portalView.classList.add("hidden");
  updateTimerDisplay(0, true);
}

function showPortalView(sessionStartedAt) {
  elements.authView.classList.add("hidden");
  elements.portalView.classList.remove("hidden");
  hidePanels();
  clearMessage(elements.quizMessage);
  clearMessage(elements.profileMessage);
  clearMessage(elements.passwordMessage);

  elements.welcomeTitle.textContent = `Welcome, ${state.currentUser.fullName}`;
  elements.sessionStarted.textContent = formatDateTime(sessionStartedAt || Date.now());

  loadOrCreateAttempt();
  renderQuiz();
  startTimerIfRequired();
}

function hidePanels() {
  elements.profilePanel.classList.add("hidden");
  elements.passwordPanel.classList.add("hidden");
}

function loadOrCreateAttempt() {
  const userId = state.currentUser.id;
  let attempt = state.attempts[userId];

  if (!attempt) {
    attempt = createNewAttempt();
    state.attempts[userId] = attempt;
  }

  if (!attempt.submittedAt && attempt.deadline <= Date.now()) {
    attempt = finalizeAttempt(attempt, "auto_timeout");
    setMessage(elements.quizMessage, "Previous session timed out and was auto-submitted.", "warning");
  }

  state.attempts[userId] = attempt;
  state.currentAttempt = attempt;
  saveAttempts();
}

function createNewAttempt() {
  const startedAt = Date.now();
  return {
    startedAt,
    deadline: startedAt + QUIZ_DURATION_SECONDS * 1000,
    answers: {},
    submittedAt: null,
    submittedBy: null,
    score: 0,
    total: QUESTIONS.length
  };
}

function renderQuiz() {
  if (!state.currentAttempt) {
    return;
  }

  const isLocked = Boolean(state.currentAttempt.submittedAt);

  elements.quizForm.innerHTML = QUESTIONS.map((question, index) => {
    const selectedOption = state.currentAttempt.answers[question.id];
    const optionsMarkup = question.options
      .map((option, optionIndex) => {
        const checked = selectedOption === optionIndex ? "checked" : "";
        const disabled = isLocked ? "disabled" : "";
        return `
          <label class="option">
            <input type="radio" name="${question.id}" value="${optionIndex}" ${checked} ${disabled}>
            <span>${option}</span>
          </label>
        `;
      })
      .join("");

    return `
      <fieldset class="question" ${isLocked ? "disabled" : ""}>
        <legend>${index + 1}. ${question.text}</legend>
        <div class="options">
          ${optionsMarkup}
        </div>
      </fieldset>
    `;
  }).join("");

  elements.submitQuizBtn.disabled = isLocked;
  elements.startNewSessionBtn.classList.toggle("hidden", !isLocked);
  renderResultPanel();
}

function handleAnswerSelection(event) {
  const target = event.target;
  if (!(target instanceof HTMLInputElement) || target.type !== "radio") {
    return;
  }

  if (!state.currentAttempt || state.currentAttempt.submittedAt) {
    return;
  }

  const questionId = target.name;
  const optionIndex = Number(target.value);
  state.currentAttempt.answers[questionId] = optionIndex;
  persistCurrentAttempt();
}

function submitAttempt(reason) {
  if (!state.currentAttempt || state.currentAttempt.submittedAt) {
    return;
  }

  state.currentAttempt = finalizeAttempt(state.currentAttempt, reason);
  state.attempts[state.currentUser.id] = state.currentAttempt;
  saveAttempts();

  clearTimer();
  renderQuiz();

  if (reason === "manual_submit") {
    setMessage(elements.quizMessage, "Quiz submitted successfully.", "success");
  } else if (reason === "auto_timeout") {
    setMessage(elements.quizMessage, "Time completed. Quiz auto-submitted.", "warning");
  }
}

function finalizeAttempt(attempt, reason) {
  const score = QUESTIONS.reduce((count, question) => {
    return count + (attempt.answers[question.id] === question.correctOption ? 1 : 0);
  }, 0);

  return {
    ...attempt,
    submittedAt: Date.now(),
    submittedBy: reason,
    score,
    total: QUESTIONS.length
  };
}

function startTimerIfRequired() {
  clearTimer();

  if (!state.currentAttempt || state.currentAttempt.submittedAt) {
    updateTimerDisplay(0, true);
    return;
  }

  tickTimer();
  state.timerHandle = window.setInterval(tickTimer, 1000);
}

function tickTimer() {
  if (!state.currentAttempt || state.currentAttempt.submittedAt) {
    clearTimer();
    updateTimerDisplay(0, true);
    return;
  }

  const remainingMs = state.currentAttempt.deadline - Date.now();
  const remainingSeconds = Math.max(0, Math.ceil(remainingMs / 1000));
  updateTimerDisplay(remainingSeconds, remainingSeconds === 0);

  if (remainingSeconds === 0) {
    submitAttempt("auto_timeout");
  }
}

function clearTimer() {
  if (state.timerHandle !== null) {
    window.clearInterval(state.timerHandle);
    state.timerHandle = null;
  }
}

function updateTimerDisplay(totalSeconds, expired) {
  const minutes = Math.floor(totalSeconds / 60);
  const seconds = totalSeconds % 60;
  elements.timerBadge.textContent = `${String(minutes).padStart(2, "0")}:${String(seconds).padStart(2, "0")}`;
  elements.timerBadge.classList.toggle("expired", Boolean(expired));
}

function renderResultPanel() {
  const attempt = state.currentAttempt;
  if (!attempt || !attempt.submittedAt) {
    elements.resultPanel.classList.add("hidden");
    elements.resultPanel.innerHTML = "";
    return;
  }

  const answeredCount = Object.keys(attempt.answers).length;
  const percentage = Math.round((attempt.score / attempt.total) * 100);

  elements.resultPanel.innerHTML = `
    <h4>Result</h4>
    <p>Score: <strong>${attempt.score}/${attempt.total}</strong> (${percentage}%)</p>
    <p>Answered: ${answeredCount}/${attempt.total}</p>
    <p>Submitted: ${formatDateTime(attempt.submittedAt)}</p>
    <p>Mode: ${formatSubmissionMode(attempt.submittedBy)}</p>
  `;
  elements.resultPanel.classList.remove("hidden");
}

function startNewSession() {
  state.currentAttempt = createNewAttempt();
  state.attempts[state.currentUser.id] = state.currentAttempt;
  saveAttempts();

  clearMessage(elements.quizMessage);
  renderQuiz();
  startTimerIfRequired();
}

function toggleProfilePanel() {
  const shouldShow = elements.profilePanel.classList.contains("hidden");
  elements.profilePanel.classList.toggle("hidden", !shouldShow);
  elements.passwordPanel.classList.add("hidden");
  clearMessage(elements.profileMessage);

  if (shouldShow && state.currentUser) {
    elements.fullNameInput.value = state.currentUser.fullName;
    elements.usernameInput.value = state.currentUser.username;
    elements.emailInput.value = state.currentUser.email;
  }
}

function togglePasswordPanel() {
  const shouldShow = elements.passwordPanel.classList.contains("hidden");
  elements.passwordPanel.classList.toggle("hidden", !shouldShow);
  elements.profilePanel.classList.add("hidden");
  clearMessage(elements.passwordMessage);
  elements.passwordForm.reset();
}

function handleProfileUpdate(event) {
  event.preventDefault();
  if (!state.currentUser) {
    return;
  }

  clearMessage(elements.profileMessage);
  const fullName = elements.fullNameInput.value.trim();
  const username = elements.usernameInput.value.trim();
  const email = elements.emailInput.value.trim().toLowerCase();

  if (!fullName || !username || !email) {
    setMessage(elements.profileMessage, "All profile fields are required.", "error");
    return;
  }

  const duplicate = state.users.find((user) => {
    if (user.id === state.currentUser.id) {
      return false;
    }
    return user.username.toLowerCase() === username.toLowerCase() || user.email.toLowerCase() === email;
  });

  if (duplicate) {
    setMessage(elements.profileMessage, "Username or email is already in use.", "error");
    return;
  }

  const updatedUser = {
    ...state.currentUser,
    fullName,
    username,
    email
  };

  state.users = state.users.map((user) => user.id === updatedUser.id ? updatedUser : user);
  state.currentUser = updatedUser;
  saveUsers();

  elements.welcomeTitle.textContent = `Welcome, ${updatedUser.fullName}`;
  setMessage(elements.profileMessage, "Profile updated successfully.", "success");
}

function handlePasswordUpdate(event) {
  event.preventDefault();
  if (!state.currentUser) {
    return;
  }

  clearMessage(elements.passwordMessage);
  const currentPassword = elements.currentPasswordInput.value;
  const newPassword = elements.newPasswordInput.value;
  const confirmPassword = elements.confirmPasswordInput.value;

  if (!currentPassword || !newPassword || !confirmPassword) {
    setMessage(elements.passwordMessage, "Fill all password fields.", "error");
    return;
  }

  if (currentPassword !== state.currentUser.password) {
    setMessage(elements.passwordMessage, "Current password is incorrect.", "error");
    return;
  }

  if (newPassword.length < 6) {
    setMessage(elements.passwordMessage, "New password must be at least 6 characters.", "error");
    return;
  }

  if (newPassword !== confirmPassword) {
    setMessage(elements.passwordMessage, "Password confirmation does not match.", "error");
    return;
  }

  if (newPassword === currentPassword) {
    setMessage(elements.passwordMessage, "New password must be different.", "error");
    return;
  }

  const updatedUser = {
    ...state.currentUser,
    password: newPassword
  };

  state.users = state.users.map((user) => user.id === updatedUser.id ? updatedUser : user);
  state.currentUser = updatedUser;
  saveUsers();
  elements.passwordForm.reset();
  setMessage(elements.passwordMessage, "Password updated successfully.", "success");
}

function persistCurrentAttempt() {
  if (!state.currentUser || !state.currentAttempt) {
    return;
  }
  state.attempts[state.currentUser.id] = state.currentAttempt;
  saveAttempts();
}

function clearSession() {
  sessionStorage.removeItem(SESSION_KEY);
}

function setMessage(element, text, type) {
  element.textContent = text;
  element.className = `message ${type || "info"}`;
}

function clearMessage(element) {
  element.textContent = "";
  element.className = "message";
}

function safeParse(rawValue, fallback) {
  try {
    return rawValue ? JSON.parse(rawValue) : fallback;
  } catch (error) {
    return fallback;
  }
}

function formatDateTime(timestamp) {
  const date = new Date(timestamp);
  return date.toLocaleString();
}

function formatSubmissionMode(mode) {
  if (mode === "manual_submit") {
    return "Manual submit";
  }
  if (mode === "manual_close") {
    return "Closed by session control";
  }
  if (mode === "auto_timeout") {
    return "Auto-submit on timeout";
  }
  return "Unknown";
}
