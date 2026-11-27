(function () {
  "use strict";

  var badge;
  var message;
  var button;
  var card;
  var sessionBar;
  var sessionMessage;
  var sessionName;
  var navLogin;
  var navRegister;
  var navLogout;

  function setStatus(kind, label, text) {
    badge.textContent = label;
    badge.className = "badge badge--" + kind;
    message.textContent = text;
    card.setAttribute("aria-busy", kind === "warning" ? "true" : "false");
  }

  function checkHealth() {
    button.disabled = true;
    button.textContent = "Checking…";
    setStatus("warning", "Checking…", "Contacting the CampusCare API…");

    return window.CampusCareApi.getJson("/api/health").then(function (data) {
      if (data && data.status === "OK") {
        setStatus("success", "API OK", "The Java backend is responding normally.");
      } else {
        setStatus("error", "API error", "The API is not responding as expected.");
      }
    }).catch(function () {
      setStatus("error", "API unavailable", "The API is not responding. Please try again.");
    }).then(function () {
      button.disabled = false;
      button.textContent = "Recheck API";
    });
  }

  function renderSignedOut() {
    sessionBar.hidden = true;
    sessionName.hidden = true;
    navLogin.hidden = false;
    navRegister.hidden = false;
    navLogout.hidden = true;
  }

  function renderSignedIn(user) {
    sessionBar.hidden = false;
    sessionMessage.textContent = "Signed in as " + user.fullName + " (" + user.role + ").";
    sessionName.textContent = user.fullName;
    sessionName.hidden = false;
    navLogin.hidden = true;
    navRegister.hidden = true;
    navLogout.hidden = false;
  }

  function refreshSession() {
    if (!window.CampusCareApi.getToken()) {
      renderSignedOut();
      return Promise.resolve(false);
    }
    return window.CampusCareApi.getJson("/api/auth/me").then(function (user) {
      if (!user) {
        renderSignedOut();
        return false;
      }
      renderSignedIn(user);
      return true;
    }).catch(function () {
      renderSignedOut();
      return false;
    });
  }

  function signOut() {
    navLogout.disabled = true;
    return window.CampusCareApi.postJson("/api/auth/logout").catch(function () {
      return null;
    }).then(function () {
      window.CampusCareApi.clearToken();
      window.location.assign("/login.html?signedout=1");
    });
  }

  document.addEventListener("DOMContentLoaded", function () {
    badge = document.getElementById("health-badge");
    message = document.getElementById("health-message");
    button = document.getElementById("recheck-health");
    card = document.getElementById("health-card");
    sessionBar = document.getElementById("session-bar");
    sessionMessage = document.getElementById("session-message");
    sessionName = document.getElementById("session-name");
    navLogin = document.getElementById("nav-login");
    navRegister = document.getElementById("nav-register");
    navLogout = document.getElementById("nav-logout");

    if (!badge || !message || !button || !card || !window.CampusCareApi) {
      if (message) {
        message.textContent = "The health screen could not be initialised.";
      }
      return;
    }

    button.addEventListener("click", checkHealth);
    if (navLogout) {
      navLogout.addEventListener("click", signOut);
    }
    refreshSession();
    checkHealth();
  });
})();
