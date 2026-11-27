(function () {
  "use strict";

  var form;
  var errorBox;
  var successBox;
  var submitButton;
  var mode;

  function showError(message) {
    errorBox.textContent = message;
    errorBox.hidden = false;
    successBox.hidden = true;
  }

  function showSuccess(message) {
    successBox.textContent = message;
    successBox.hidden = false;
    errorBox.hidden = true;
  }

  function valueOf(id) {
    var element = document.getElementById(id);
    return element ? element.value.trim() : "";
  }

  function describeError(error) {
    if (error && error.field) {
      return error.message + " (" + error.field + ")";
    }
    return error && error.message ? error.message : "Sign-in failed. Please try again.";
  }

  function focusInvalidField(error) {
    if (!error || !error.field) {
      return;
    }
    var field = document.getElementById(error.field);
    if (field && field.focus) {
      field.focus();
    }
  }

  function finishSignIn(data) {
    window.CampusCareApi.setToken(data.token);
    window.CampusCareApi.setUser({
      userId: data.userId,
      role: data.role,
      name: data.name,
      dashboardRoute: data.dashboardRoute
    });
    showSuccess("Signed in as " + data.name + ". Opening CampusCare…");
    window.location.assign(data.dashboardRoute || "/");
  }

  function signIn(email, password) {
    return window.CampusCareApi.postJson("/api/auth/login", {
      email: email,
      password: password
    }, { skipAuthRedirect: true }).then(finishSignIn);
  }

  function register() {
    var email = valueOf("email");
    var password = valueOf("password");
    var confirmation = valueOf("confirmPassword");

    if (password !== confirmation) {
      showError("Passwords do not match.");
      return Promise.resolve(false);
    }

    var payload = {
      fullName: valueOf("fullName"),
      email: email,
      password: password,
      confirmPassword: confirmation,
      matricNumber: valueOf("matricNumber"),
      residentialCollege: valueOf("residentialCollege")
    };

    submitButton.disabled = true;
    return window.CampusCareApi.postJson("/api/auth/register", payload,
      { skipAuthRedirect: true }).then(function () {
        showSuccess("Registration successful. Signing you in…");
        return signIn(email, password);
      }).catch(function (error) {
        showError(describeError(error));
        focusInvalidField(error);
        return false;
      }).then(function () {
        submitButton.disabled = false;
      });
  }

  function login() {
    var email = valueOf("email");
    var password = valueOf("password");
    if (!email || !password) {
      showError("Enter your email and password.");
      return Promise.resolve(false);
    }
    submitButton.disabled = true;
    return signIn(email, password).catch(function (error) {
      showError(describeError(error));
      focusInvalidField(error);
      return false;
    }).then(function () {
      submitButton.disabled = false;
    });
  }

  function showQueryNotice() {
    var query = window.location.search;
    if (query.indexOf("registered=1") >= 0) {
      showSuccess("Registration complete. Please sign in.");
    } else if (query.indexOf("signedout=1") >= 0) {
      showSuccess("You have been signed out.");
    }
  }

  document.addEventListener("DOMContentLoaded", function () {
    form = document.getElementById("auth-form");
    errorBox = document.getElementById("auth-error");
    successBox = document.getElementById("auth-success");
    submitButton = document.getElementById("auth-submit");
    mode = document.body.getAttribute("data-auth-mode") || "login";

    if (!form || !errorBox || !successBox || !submitButton || !window.CampusCareApi) {
      if (errorBox) {
        errorBox.textContent = "The sign-in screen could not be initialised.";
        errorBox.hidden = false;
      }
      return;
    }

    showQueryNotice();
    form.addEventListener("submit", function (event) {
      event.preventDefault();
      errorBox.hidden = true;
      successBox.hidden = true;
      if (mode === "register") {
        register();
      } else {
        login();
      }
    });
  });
})();
