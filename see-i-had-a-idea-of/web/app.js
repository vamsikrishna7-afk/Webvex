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

  loadDevices();
  loadEvents();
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
async function loadDevices() {
  const savedSession = localStorage.getItem("webvex_session");

  if (!savedSession) {
    return;
  }

  const session = JSON.parse(savedSession);

  const response = await fetch("/api/v1/devices", {
    headers: {
      Authorization: `Bearer ${session.access_token}`
    }
  });

  if (!response.ok) {
    return;
  }

  const data = await response.json();
  const devices = data.devices || [];

  document.querySelector("#device-count").textContent = devices.length;
  document.querySelector("#device-status").textContent =
    devices.length > 0
      ? devices.map((device) => device.device_name).join(", ")
      : "No device registered";
}

document.querySelector("#add-device-button")?.addEventListener("click", async () => {
  const deviceName = window.prompt("Enter a name for this device:");

  if (!deviceName) {
    return;
  }

  const savedSession = localStorage.getItem("webvex_session");

  if (!savedSession) {
    window.alert("Please log in first.");
    return;
  }

  const session = JSON.parse(savedSession);

  const response = await fetch("/api/v1/devices", {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
      Authorization: `Bearer ${session.access_token}`
    },
    body: JSON.stringify({
      deviceName,
      platform: "android"
    })
  });

  if (!response.ok) {
    window.alert("Could not register the device.");
    return;
  }

  window.alert("Device registered successfully.");
  await loadDevices();
});

async function loadEvents() {
  const savedSession = localStorage.getItem("webvex_session");

  if (!savedSession) {
    return;
  }

  const session = JSON.parse(savedSession);

  const response = await fetch("/api/v1/events", {
    headers: {
      Authorization: `Bearer ${session.access_token}`
    }
  });

  if (!response.ok) {
    return;
  }

  const data = await response.json();
  const events = data.events || [];
  const timeline = document.querySelector("#timeline-empty");

  if (!timeline || events.length === 0) {
    return;
  }

  timeline.innerHTML = events
    .map(
      (event) => `
        <div class="timeline-event">
          <strong>${event.event_type}</strong>
          <p>${event.device_name}</p>
          <small>${new Date(event.occurred_at).toLocaleString()}</small>
        </div>
      `
    )
    .join("");
}

loadDevices();
loadEvents();
