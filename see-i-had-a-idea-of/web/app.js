const apiBase = "";
let supabaseConfig = null;
let authAction = "login";

const authScreen = document.querySelector("#auth-screen");
const authForm = document.querySelector("#auth-form");
const authMessage = document.querySelector("#auth-message");
const shell = document.querySelector(".shell");

function showDashboard() {
  authScreen.style.display = "none";
  shell.style.display = "flex";
}

function showLogin() {
  authScreen.style.display = "block";
  shell.style.display = "none";
}

function setMessage(message) {
  authMessage.textContent = message;
}

async function loadConfig() {
  const response = await fetch("/config");

  if (!response.ok) {
    throw new Error("Could not load Webvex configuration.");
  }

  supabaseConfig = await response.json();

  if (!supabaseConfig.supabaseUrl || !supabaseConfig.supabasePublishableKey) {
    throw new Error("Supabase configuration is incomplete.");
  }
}

async function authenticate(email, password, action) {
  const endpoint =
    action === "signup"
      ? `${supabaseConfig.supabaseUrl}/auth/v1/signup`
      : `${supabaseConfig.supabaseUrl}/auth/v1/token?grant_type=password`;

  const response = await fetch(endpoint, {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
      apikey: supabaseConfig.supabasePublishableKey
    },
    body: JSON.stringify({
      email,
      password
    })
  });

  const data = await response.json();

  if (!response.ok) {
    throw new Error(data.msg || data.message || data.error_description || "Authentication failed.");
  }

  return data;
}

authForm.addEventListener("submit", async (event) => {
  event.preventDefault();

  const email = document.querySelector("#auth-email").value.trim();
  const password = document.querySelector("#auth-password").value;

  setMessage(authAction === "signup" ? "Creating account..." : "Signing in...");

  try {
    const session = await authenticate(email, password, authAction);

    if (authAction === "signup" && !session.access_token) {
      setMessage("Account created. Check your email to confirm it, then log in.");
      authAction = "login";
      return;
    }

    localStorage.setItem("webvex_session", JSON.stringify(session));
    showDashboard();
  } catch (error) {
    setMessage(error.message);
  }
});

document.querySelector('[data-auth-action="signup"]').addEventListener("click", () => {
  authAction = "signup";
  authForm.requestSubmit();
});

document.querySelector('[data-auth-action="login"]').addEventListener("click", () => {
  authAction = "login";
});

document.querySelectorAll("[data-route]").forEach((link) => {
  link.addEventListener("click", (event) => {
    event.preventDefault();

    const route = link.dataset.route;
    window.history.pushState({ route }, "", `#${route}`);

    document.querySelectorAll("[data-route]").forEach((item) => {
      item.classList.toggle("active", item.dataset.route === route);
    });
  });
});

document.querySelectorAll("[data-connect]").forEach((button) => {
  button.addEventListener("click", () => {
    window.alert(
      `${button.dataset.connect} setup will be added after secure device registration is implemented.`
    );
  });
});

async function startWebvex() {
  showLogin();

  try {
    await loadConfig();

    const savedSession = localStorage.getItem("webvex_session");

    if (savedSession) {
      showDashboard();
    }
  } catch (error) {
    setMessage(error.message);
  }
}

startWebvex();

const avatarButton = document.querySelector(".avatar");

avatarButton?.addEventListener("click", () => {
  localStorage.removeItem("webvex_session");
  showLogin();
  setMessage("You have been logged out.");
});
