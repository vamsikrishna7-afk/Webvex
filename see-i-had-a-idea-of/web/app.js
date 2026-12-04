const apiBase = window.WEBVEX_API_URL || '';

function setRoute(route) {
  document.querySelectorAll('[data-route]').forEach((link) => {
    link.classList.toggle('active', link.dataset.route === route);
  });
}

document.querySelectorAll('[data-route]').forEach((link) => {
  link.addEventListener('click', (event) => {
    event.preventDefault();
    const route = link.dataset.route;
    window.history.pushState({ route }, '', `#${route}`);
    setRoute(route);
  });
});

document.querySelectorAll('[data-connect]').forEach((button) => {
  button.addEventListener('click', () => {
    const channel = button.dataset.connect;
    window.alert(`${channel} setup will be added after secure authentication is implemented.`);
  });
});

window.addEventListener('popstate', () => setRoute(window.location.hash.slice(1) || 'dashboard'));
setRoute(window.location.hash.slice(1) || 'dashboard');

// The API is optional during static hosting. Never put tokens in this frontend.
if (apiBase) fetch(`${apiBase}/health`).catch(() => undefined);
