(function () {
  "use strict";

  var api = window.CampusCareApi;

  var ROLE_LABELS = {
    STUDENT: "Student",
    MAINTENANCE_STAFF: "Maintenance staff",
    ADMINISTRATOR: "Administrator"
  };

  var NAV = {
    student: [
      ["/student-dashboard.html", "Dashboard"],
      ["/student-issues.html", "My issues"],
      ["/submit-issue.html", "Submit report"],
      ["/feedback.html", "Feedback"]
    ],
    staff: [
      ["/staff-dashboard.html", "Dashboard"],
      ["/staff-issues.html", "Assigned issues"],
      ["/staff-history.html", "Completed work"]
    ],
    admin: [
      ["/admin-dashboard.html", "Dashboard"],
      ["/admin-issues.html", "All issues"],
      ["/admin-users.html", "Users"],
      ["/admin-feedback.html", "Feedback"],
      ["/admin-reports.html", "Reports"],
      ["/admin-ai.html", "AI insights"]
    ]
  };

  var PAGES = {
    "student-dashboard": { title: "Student dashboard", roles: ["STUDENT"], nav: "student",
      active: "/student-dashboard.html" },
    "submit-issue": { title: "Submit issue", roles: ["STUDENT"], nav: "student",
      active: "/submit-issue.html" },
    "student-issues": { title: "My reported issues", roles: ["STUDENT"], nav: "student",
      active: "/student-issues.html" },
    "student-issue-detail": { title: "Issue details and tracking", roles: ["STUDENT"],
      nav: "student", active: "/student-issues.html" },
    "feedback": { title: "Student feedback", roles: ["STUDENT"], nav: "student",
      active: "/feedback.html" },
    "staff-dashboard": { title: "Maintenance dashboard", roles: ["MAINTENANCE_STAFF"],
      nav: "staff", active: "/staff-dashboard.html" },
    "staff-issues": { title: "Assigned issues", roles: ["MAINTENANCE_STAFF"], nav: "staff",
      active: "/staff-issues.html" },
    "staff-task": { title: "Maintenance task details", roles: ["MAINTENANCE_STAFF"],
      nav: "staff", active: "/staff-issues.html" },
    "staff-history": { title: "Completed work", roles: ["MAINTENANCE_STAFF"], nav: "staff",
      active: "/staff-history.html" },
    "admin-dashboard": { title: "Administrator dashboard", roles: ["ADMINISTRATOR"],
      nav: "admin", active: "/admin-dashboard.html" },
    "admin-issues": { title: "Issue management", roles: ["ADMINISTRATOR"], nav: "admin",
      active: "/admin-issues.html" },
    "admin-staff": { title: "Staff management", roles: ["ADMINISTRATOR"], nav: "admin",
      active: "/admin-users.html" },
    "admin-users": { title: "User management", roles: ["ADMINISTRATOR"], nav: "admin",
      active: "/admin-users.html" },
    "admin-reports": { title: "Analytics and reports", roles: ["ADMINISTRATOR"], nav: "admin",
      active: "/admin-reports.html" },
    "admin-ai": { title: "AI insights", roles: ["ADMINISTRATOR"], nav: "admin",
      active: "/admin-ai.html" },
    "admin-feedback": { title: "Student feedback review", roles: ["ADMINISTRATOR"],
      nav: "admin", active: "/admin-feedback.html" },
    "ai-results": { title: "AI analysis results", roles: ["STUDENT", "MAINTENANCE_STAFF",
      "ADMINISTRATOR"], nav: "auto", active: "" }
  };

  var CATEGORIES = ["Electrical", "Plumbing", "Facilities", "Cleanliness",
    "Infrastructure", "Internet", "Air Conditioning", "Other"];
  var STATUSES = ["SUBMITTED", "UNDER_REVIEW", "ASSIGNED", "IN_PROGRESS", "RESOLVED",
    "CLOSED", "REJECTED"];
  var PRIORITIES = ["LOW", "MEDIUM", "HIGH", "CRITICAL"];

  /**
   * Escapes backend text before it is placed into an HTML template string.
   */
  function esc(value) {
    var text = value === null || value === undefined ? "" : String(value);
    var entities = { "&": "&amp;", "<": "&lt;", ">": "&gt;", "\"": "&quot;",
      "'": "&#39;" };
    return text.replace(/[&<>"']/g, function (character) {
      return entities[character];
    });
  }

  /**
   * Reads one URL query parameter without depending on a URLSearchParams polyfill.
   */
  function queryParam(name) {
    var match = new RegExp("[?&]" + name + "=([^&]*)").exec(window.location.search);
    return match ? decodeURIComponent(match[1].replace(/\+/g, " ")) : "";
  }

  /**
   * Converts a backend error envelope into one safe, user-facing sentence.
   */
  function describe(error) {
    if (!error) {
      return "Something went wrong. Please try again.";
    }
    switch (error.status) {
      case 400:
        return error.message || "Please correct the highlighted fields.";
      case 401:
        return "Your session ended. Please sign in again.";
      case 403:
        return "You do not have permission to view this page.";
      case 404:
        return "The requested item could not be found.";
      case 405:
        return "That action is not available for this request.";
      case 409:
        return error.message || "This record conflicts with an existing one.";
      case 413:
        return "The system is full. Please contact an administrator.";
      case 429:
        return "Too many AI requests. Please wait a few minutes.";
      case 503:
        return "Storage is temporarily unavailable. Please try again.";
      default:
        return "Something went wrong. Please try again.";
    }
  }

  function notice(kind, message) {
    return "<p class=\"notice notice--" + kind + "\" role=\"alert\">" + esc(message) + "</p>";
  }

  function setAlert(kind, message) {
    var region = document.getElementById("page-alerts");
    if (region) {
      region.innerHTML = notice(kind, message);
    }
  }

  function badge(value) {
    var text = value === null || value === undefined || value === "" ? "—" : String(value);
    var kind = "muted";
    if (text === "SUBMITTED" || text === "UNDER_REVIEW" || text === "MEDIUM"
        || text === "HIGH") {
      kind = "warning";
    } else if (text === "ASSIGNED" || text === "IN_PROGRESS") {
      kind = "info";
    } else if (text === "RESOLVED" || text === "CLOSED" || text === "ACCEPTED"
        || text === "COMPLETED" || text === "true") {
      kind = "success";
    } else if (text === "REJECTED" || text === "CRITICAL" || text === "false"
        || text === "REASSIGNED" || text === "DECLINED") {
      kind = "error";
    } else if (text === "PENDING" || text === "LOW") {
      kind = "muted";
    }
    return "<span class=\"badge badge--" + kind + "\">" + esc(text) + "</span>";
  }

  function metric(label, value, note) {
    return "<article class=\"metric-card\"><p class=\"metric-card__label\">" + esc(label)
      + "</p><p class=\"metric-card__value\">" + esc(value) + "</p>"
      + (note ? "<p class=\"metric-card__note\">" + esc(note) + "</p>" : "")
      + "</article>";
  }

  function metricGrid(items) {
    return "<div class=\"metric-grid\">" + items.join("") + "</div>";
  }

  function emptyState(title, text, actionHtml) {
    return "<div class=\"empty-state\"><div class=\"empty-state__icon\" aria-hidden=\"true\">"
      + "&#9711;</div><h3>" + esc(title) + "</h3><p>" + esc(text) + "</p>"
      + (actionHtml || "") + "</div>";
  }

  function skeleton(rows) {
    var html = "<div class=\"skeleton-list\" aria-busy=\"true\">";
    for (var i = 0; i < rows; i++) {
      html += "<div class=\"skeleton-row\"><span></span><span></span><span></span></div>";
    }
    return html + "</div>";
  }

  function table(headers, rows) {
    var html = "<div class=\"table-wrap\"><table class=\"data-table\"><thead><tr>";
    for (var i = 0; i < headers.length; i++) {
      html += "<th scope=\"col\">" + esc(headers[i]) + "</th>";
    }
    html += "</tr></thead><tbody>";
    for (var r = 0; r < rows.length; r++) {
      html += "<tr>";
      for (var c = 0; c < rows[r].length; c++) {
        html += "<td>" + rows[r][c] + "</td>";
      }
      html += "</tr>";
    }
    return html + "</tbody></table></div>";
  }

  function issueTable(issues, linkPrefix) {
    var rows = [];
    for (var i = 0; i < issues.length; i++) {
      var issue = issues[i];
      var title = linkPrefix
        ? "<a href=\"" + linkPrefix + esc(issue.issueId)
          + "\">" + esc(issue.title) + "</a>"
        : esc(issue.title);
      rows.push([
        "<span class=\"tabular\">" + esc(issue.issueId) + "</span>",
        "<span title=\"" + esc(issue.title) + "\">" + title + "</span>",
        esc(issue.category),
        badge(issue.priority),
        badge(issue.status),
        esc(issue.location),
        "<span class=\"tabular muted\">" + esc(issue.updatedAt) + "</span>"
      ]);
    }
    return table(["Issue ID", "Title", "Category", "Priority", "Status", "Location",
      "Updated"], rows);
  }

  function issueSummary(issue) {
    var html = "<section class=\"detail-grid\">";
    html += "<article class=\"card detail-card\"><h2>" + esc(issue.title) + "</h2>";
    html += "<dl class=\"detail-list\">";
    html += detailRow("Issue ID", "<span class=\"tabular\">" + esc(issue.issueId) + "</span>");
    html += detailRow("Category", esc(issue.category));
    html += detailRow("Priority", badge(issue.priority));
    html += detailRow("Status", badge(issue.status));
    html += detailRow("Location", esc(issue.location));
    html += detailRow("Reported by", esc(issue.reporterId));
    html += detailRow("Assigned staff", esc(issue.assignedStaffId));
    html += detailRow("Created", "<span class=\"tabular\">" + esc(issue.createdAt) + "</span>");
    html += detailRow("Updated", "<span class=\"tabular\">" + esc(issue.updatedAt) + "</span>");
    html += "</dl></article>";
    html += "<article class=\"card\"><h2>Description</h2><p class=\"detail-description\">"
      + esc(issue.description) + "</p>";
    if (issue.resolutionRemarks) {
      html += "<h3 class=\"subhead\">Resolution remarks</h3><p class=\"detail-description\">"
        + esc(issue.resolutionRemarks) + "</p>";
    }
    html += "</article></section>";
    return html;
  }

  function detailRow(label, value) {
    return "<div class=\"detail-row\"><dt>" + esc(label) + "</dt><dd>" + value + "</dd></div>";
  }

  function timeline(entries) {
    if (!entries || !entries.length) {
      return emptyState("No updates recorded yet.",
        "Status changes and actions will appear here.");
    }
    var html = "<ol class=\"timeline\">";
    for (var i = 0; i < entries.length; i++) {
      var entry = entries[i];
      var transition = entry.fromStatus && entry.toStatus && entry.fromStatus !== entry.toStatus
        ? esc(entry.fromStatus) + " &rarr; " + esc(entry.toStatus) : esc(entry.action);
      html += "<li class=\"timeline__item\"><div class=\"timeline__head\">"
        + "<strong>" + transition + "</strong><span class=\"tabular muted\">"
        + esc(entry.timestamp) + "</span></div><p>" + esc(entry.actorId)
        + (entry.note ? " &middot; " + esc(entry.note) : "") + "</p></li>";
    }
    return html + "</ol>";
  }

  function aiCards(analyses) {
    if (!analyses || !analyses.length) {
      return emptyState("No AI history", "AI analyses will appear here after use.");
    }
    var html = "<div class=\"ai-grid\">";
    for (var i = 0; i < analyses.length; i++) {
      var item = analyses[i];
      html += "<article class=\"ai-card\"><div class=\"ai-card__head\">"
        + "<span class=\"chip\">Advisory only</span>"
        + "<span class=\"tabular muted\">" + esc(item.analysisId) + "</span></div>"
        + "<h3>" + esc(item.feature) + "</h3>"
        + "<p class=\"ai-card__reply\">" + esc(item.reply) + "</p>"
        + "<p class=\"ai-card__meta\">" + esc(item.requestedBy) + " &middot; <span class=\"tabular\">"
        + esc(item.createdAt) + "</span></p></article>";
    }
    return html + "</div>";
  }

  function parseCounts(text) {
    var result = [];
    var parts = String(text || "").split(";");
    for (var i = 0; i < parts.length; i++) {
      var pair = parts[i].split(":");
      if (pair.length === 2 && pair[0]) {
        result.push({ label: pair[0], count: pair[1] });
      }
    }
    return result;
  }

  function countTable(items, label) {
    var rows = [];
    for (var i = 0; i < items.length; i++) {
      rows.push([esc(items[i].label), "<span class=\"tabular\">"
        + esc(items[i].count) + "</span>"]);
    }
    return "<section class=\"card\"><h2>" + esc(label) + "</h2>"
      + table([label, "Count"], rows) + "</section>";
  }

  /**
   * Disables a button, shows visible progress and always restores it afterwards.
   */
  function withBusy(button, label, work) {
    var original = button ? button.innerHTML : "";
    if (button) {
      button.disabled = true;
      button.classList.add("is-busy");
      button.textContent = label;
    }
    return Promise.resolve().then(work).then(function (value) {
      if (button) {
        button.innerHTML = original;
        button.disabled = false;
        button.classList.remove("is-busy");
      }
      return value;
    }, function (error) {
      if (button) {
        button.innerHTML = original;
        button.disabled = false;
        button.classList.remove("is-busy");
      }
      throw error;
    });
  }

  /**
   * Shows a confirmation modal and resolves true only when the user confirms.
   */
  function confirmModal(options) {
    return new Promise(function (resolve) {
      var settings = options || {};
      var scrim = document.createElement("div");
      scrim.className = "modal-scrim";
      var fieldHtml = "";
      if (settings.field) {
        fieldHtml = "<div class=\"field modal-field\"><label for=\"modal-input\">"
          + esc(settings.field.label || "Reason") + " (required)</label>"
          + "<textarea id=\"modal-input\" rows=\"3\" maxlength=\""
          + settings.field.max + "\"></textarea>"
          + "<span class=\"field-error\" id=\"modal-error\" role=\"alert\"></span></div>";
      }
      scrim.innerHTML = "<div class=\"modal\" role=\"dialog\" aria-modal=\"true\" "
        + "aria-labelledby=\"modal-title\"><div class=\"modal__head\">"
        + "<h2 id=\"modal-title\">" + esc(settings.title || "Please confirm") + "</h2>"
        + "</div><p class=\"modal__body\">" + esc(settings.message || "") + "</p>"
        + fieldHtml + "<div class=\"modal__foot\">"
        + "<button type=\"button\" class=\"button button--secondary\" data-modal=\"cancel\">"
        + "Cancel</button>"
        + "<button type=\"button\" class=\"button "
        + (settings.destructive ? "button--destructive" : "button--primary")
        + "\" data-modal=\"confirm\">" + esc(settings.confirmLabel || "Confirm") + "</button>"
        + "</div></div>";
      document.body.appendChild(scrim);

      var confirmButton = scrim.querySelector("[data-modal=\"confirm\"]");
      var cancelButton = scrim.querySelector("[data-modal=\"cancel\"]");
      var input = scrim.querySelector("#modal-input");
      var focusables = [cancelButton, confirmButton];
      if (input) {
        focusables.unshift(input);
      }

      function close(result) {
        document.removeEventListener("keydown", onKey);
        scrim.remove();
        resolve(result);
      }

      function onKey(event) {
        if (event.key === "Escape") {
          close(false);
          return;
        }
        if (event.key !== "Tab") {
          return;
        }
        var index = focusables.indexOf(document.activeElement);
        if (event.shiftKey && index <= 0) {
          event.preventDefault();
          focusables[focusables.length - 1].focus();
        } else if (!event.shiftKey && index === focusables.length - 1) {
          event.preventDefault();
          focusables[0].focus();
        }
      }

      confirmButton.addEventListener("click", function () {
        if (!input) {
          close(true);
          return;
        }
        var text = input.value.trim();
        var errorBox = scrim.querySelector("#modal-error");
        if (text.length < settings.field.min || text.length > settings.field.max) {
          errorBox.textContent = "Enter " + settings.field.min + " to "
            + settings.field.max + " characters.";
          input.focus();
          return;
        }
        close(text);
      });
      cancelButton.addEventListener("click", function () { close(false); });
      scrim.addEventListener("click", function (event) {
        if (event.target === scrim) {
          close(false);
        }
      });
      document.addEventListener("keydown", onKey);
      if (input) {
        input.focus();
      } else {
        confirmButton.focus();
      }
    });
  }

  /**
   * Runs one AI request and renders either the advisory reply or the fallback banner.
   */
  function aiAction(button, endpoint, payload, panel, onSuccess) {
    setAlert("info", "Requesting AI assistance…");
    return withBusy(button, "Thinking…", function () {
      return api.postJson(endpoint, payload);
    }).then(function (data) {
      if (!data || !data.aiAvailable) {
        var message = data && data.fallbackMessage
          ? data.fallbackMessage
          : "AI assistance is temporarily unavailable. You can continue without it.";
        panel.innerHTML = notice("warning", message);
        setAlert("warning", message);
        return null;
      }
      panel.innerHTML = "<article class=\"ai-card\"><div class=\"ai-card__head\">"
        + "<span class=\"chip\">Advisory only</span><span class=\"tabular muted\">"
        + esc(data.analysisId) + "</span></div><p class=\"ai-card__reply\">"
        + esc(data.reply) + "</p></article>";
      setAlert("success", "AI suggestion received. A human still makes the final decision.");
      if (onSuccess) {
        onSuccess(data);
      }
      return data;
    }).catch(function (error) {
      var message = describe(error);
      panel.innerHTML = notice("warning", message);
      setAlert("error", message);
      return null;
    });
  }

  function signOut() {
    var button = document.getElementById("app-logout");
    if (button) {
      button.disabled = true;
    }
    return api.postJson("/api/auth/logout").catch(function () {
      return null;
    }).then(function () {
      api.clearToken();
      window.location.assign("/login.html?signedout=1");
    });
  }

  function renderShell(meta, user) {
    var navKey = meta.nav === "auto"
      ? (user.role === "STUDENT" ? "student"
        : user.role === "MAINTENANCE_STAFF" ? "staff" : "admin")
      : meta.nav;
    var links = NAV[navKey] || [];
    var navHtml = "";
    for (var i = 0; i < links.length; i++) {
      var isActive = links[i][0] === meta.active;
      navHtml += "<a class=\"side-nav__link" + (isActive ? " is-active" : "")
        + "\" href=\"" + links[i][0] + "\"" + (isActive ? " aria-current=\"page\"" : "")
        + ">" + esc(links[i][1]) + "</a>";
    }

    document.getElementById("app").innerHTML =
      "<div class=\"layout\"><aside class=\"sidebar\" id=\"sidebar\">"
      + "<a class=\"brand brand--side\" href=\"/\" aria-label=\"CampusCare home\">"
      + "<span class=\"brand__mark\" aria-hidden=\"true\">CC</span>"
      + "<span class=\"brand__text\"><strong>CampusCare</strong><small>Report. Track."
      + " Resolve.</small></span></a>"
      + "<nav class=\"side-nav\" aria-label=\"Primary navigation\">"
      + "<p class=\"side-nav__group\">" + esc(ROLE_LABELS[user.role] || "Workspace") + "</p>"
      + navHtml + "</nav>"
      + "<p class=\"sidebar__foot\">University campus service</p></aside>"
      + "<div class=\"workspace\"><header class=\"appbar\">"
      + "<button type=\"button\" class=\"icon-button\" id=\"nav-toggle\" "
      + "aria-label=\"Open navigation\" aria-expanded=\"false\">&#9776;</button>"
      + "<h2 class=\"appbar__title\">" + esc(meta.title) + "</h2>"
      + "<div class=\"appbar__user\"><span class=\"appbar__name\">"
      + esc(user.fullName || user.name || "") + "</span>"
      + "<span class=\"role-chip\">" + esc(ROLE_LABELS[user.role] || user.role) + "</span>"
      + "<button type=\"button\" class=\"button button--text\" id=\"app-logout\">"
      + "Sign out</button></div></header>"
      + "<main class=\"content\"><div id=\"page-alerts\" aria-live=\"polite\"></div>"
      + "<div id=\"page-content\" aria-busy=\"true\">"
      + skeleton(4) + "</div></main></div></div>"
      + "<div class=\"nav-scrim\" id=\"nav-scrim\" hidden></div>";

    var toggle = document.getElementById("nav-toggle");
    var scrim = document.getElementById("nav-scrim");
    toggle.addEventListener("click", function () {
      var open = document.body.classList.toggle("nav-open");
      toggle.setAttribute("aria-expanded", open ? "true" : "false");
      scrim.hidden = !open;
    });
    scrim.addEventListener("click", function () {
      document.body.classList.remove("nav-open");
      toggle.setAttribute("aria-expanded", "false");
      scrim.hidden = true;
    });
    document.getElementById("app-logout").addEventListener("click", signOut);
    return document.getElementById("page-content");
  }

  function roleAllowed(roles, role) {
    for (var i = 0; i < roles.length; i++) {
      if (roles[i] === role) {
        return true;
      }
    }
    return false;
  }

  function initPage() {
    var page = document.body.getAttribute("data-page");
    var meta = PAGES[page];
    var app = document.getElementById("app");
    if (!meta || !app) {
      if (app) {
        app.textContent = "This screen is not available.";
      }
      return;
    }
    if (!api) {
      app.textContent = "The CampusCare API helper could not be loaded.";
      return;
    }

    api.getJson("/api/auth/me").then(function (user) {
      if (!user) {
        window.location.assign("/login.html");
        return;
      }
      var content = renderShell(meta, user);
      if (!roleAllowed(meta.roles, user.role)) {
        content.innerHTML = notice("error", "You do not have permission to view this page.")
          + emptyState("Access restricted",
            "Use the navigation menu for your role.",
            "<a class=\"button button--primary\" href=\"" + user.dashboardRoute
            + "\">Go to my dashboard</a>");
        content.setAttribute("aria-busy", "false");
        return;
      }
      var controller = window.CCPages && window.CCPages[page];
      if (typeof controller !== "function") {
        content.innerHTML = notice("error", "This screen could not be initialised.");
        content.setAttribute("aria-busy", "false");
        return;
      }
      return controller({ user: user, root: content, meta: meta });
    }).catch(function (error) {
      if (!error || error.status !== 401) {
        setAlert("error", describe(error));
      }
    });
  }

  window.CC = Object.freeze({
    api: api,
    CATEGORIES: CATEGORIES,
    STATUSES: STATUSES,
    PRIORITIES: PRIORITIES,
    ROLE_LABELS: ROLE_LABELS,
    esc: esc,
    queryParam: queryParam,
    describe: describe,
    notice: notice,
    alert: setAlert,
    badge: badge,
    metric: metric,
    metricGrid: metricGrid,
    emptyState: emptyState,
    skeleton: skeleton,
    table: table,
    issueTable: issueTable,
    issueSummary: issueSummary,
    timeline: timeline,
    aiCards: aiCards,
    parseCounts: parseCounts,
    countTable: countTable,
    withBusy: withBusy,
    confirmModal: confirmModal,
    aiAction: aiAction
  });

  // The landing page keeps its original health-screen behaviour; role screens
  // are initialised from the data-page attribute on the body element.
  document.addEventListener("DOMContentLoaded", function () {
    if (document.body.getAttribute("data-page")) {
      initPage();
      return;
    }

    var badgeElement = document.getElementById("health-badge");
    var message = document.getElementById("health-message");
    var button = document.getElementById("recheck-health");
    var card = document.getElementById("health-card");
    var sessionBar = document.getElementById("session-bar");
    var sessionMessage = document.getElementById("session-message");
    var sessionDashboard = document.getElementById("session-dashboard");
    var sessionName = document.getElementById("session-name");
    var navLogin = document.getElementById("nav-login");
    var navRegister = document.getElementById("nav-register");
    var navLogout = document.getElementById("nav-logout");

    if (!badgeElement || !message || !button || !card || !api) {
      if (message) {
        message.textContent = "The health screen could not be initialised.";
      }
      return;
    }

    function setStatus(kind, label, text) {
      badgeElement.textContent = label;
      badgeElement.className = "badge badge--" + kind;
      message.textContent = text;
      card.setAttribute("aria-busy", kind === "warning" ? "true" : "false");
    }

    function checkHealth() {
      button.disabled = true;
      button.textContent = "Checking…";
      setStatus("warning", "Checking…", "Contacting the CampusCare API…");
      return api.getJson("/api/health").then(function (data) {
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

    function refreshSession() {
      if (!api.getToken()) {
        sessionBar.hidden = true;
        sessionName.hidden = true;
        if (sessionDashboard) {
          sessionDashboard.hidden = true;
        }
        navLogin.hidden = false;
        navRegister.hidden = false;
        navLogout.hidden = true;
        return Promise.resolve(false);
      }
      return api.getJson("/api/auth/me").then(function (user) {
        if (!user) {
          return false;
        }
        sessionBar.hidden = false;
        sessionMessage.textContent = "Signed in as " + user.fullName
          + " (" + user.role + ").";
        sessionName.textContent = user.fullName;
        sessionName.hidden = false;
        if (sessionDashboard) {
          sessionDashboard.href = user.dashboardRoute || "/";
          sessionDashboard.hidden = false;
        }
        navLogin.hidden = true;
        navRegister.hidden = true;
        navLogout.hidden = false;
        return true;
      }).catch(function () {
        sessionBar.hidden = true;
        if (sessionDashboard) {
          sessionDashboard.hidden = true;
        }
        navLogout.hidden = true;
        navLogin.hidden = false;
        navRegister.hidden = false;
        return false;
      });
    }

    button.addEventListener("click", checkHealth);
    if (navLogout) {
      navLogout.addEventListener("click", signOut);
    }
    refreshSession();
    checkHealth();
  });
})();
