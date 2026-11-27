(function () {
  "use strict";

  window.CCPages = window.CCPages || {};

  var pages = window.CCPages;

  function finish(context) {
    context.root.setAttribute("aria-busy", "false");
  }

  function fail(context, error) {
    window.CC.alert("error", window.CC.describe(error));
    finish(context);
  }

  function isActive(issue) {
    return issue.status === "ASSIGNED" || issue.status === "IN_PROGRESS";
  }

  /**
   * Staff landing view with a focused "needs action" queue.
   */
  pages["staff-dashboard"] = function (context) {
    var cc = window.CC;
    var root = context.root;
    Promise.all([
      cc.api.getJson("/api/staff/issues"),
      cc.api.getJson("/api/staff/work-history")
    ]).then(function (results) {
      var issues = results[0] || [];
      var completed = results[1] || [];
      var awaiting = 0;
      var active = 0;
      for (var i = 0; i < issues.length; i++) {
        if (issues[i].status === "ASSIGNED") {
          awaiting++;
        }
        if (issues[i].status === "IN_PROGRESS") {
          active++;
        }
      }
      var html = cc.metricGrid([
        cc.metric("Assigned to me", issues.length, "Current and past assignments"),
        cc.metric("Awaiting acceptance", awaiting, "Ready for your decision"),
        cc.metric("In progress", active, "Accepted work in progress"),
        cc.metric("Completed", completed.length, "Recorded in your work history")
      ]);
      html += "<section class=\"card\"><div class=\"section-head\">"
        + "<h2>Needs your action</h2><a href=\"/staff-issues.html\">View all</a></div>";
      html += issues.length
        ? cc.issueTable(issues.slice(0, 5), "/staff-task.html?id=")
        : cc.emptyState("No assigned work", "You have no active assignments right now.");
      html += "</section>";
      root.innerHTML = html;
      finish(context);
    }).catch(function (error) {
      fail(context, error);
    });
  };

  /**
   * Assigned work queue. The toggle filters the returned array for display only;
   * ownership is enforced by the backend list endpoint.
   */
  pages["staff-issues"] = function (context) {
    var cc = window.CC;
    var root = context.root;
    root.innerHTML = "<section class=\"card\"><div class=\"section-head\">"
      + "<h2>My assignments</h2><div class=\"segmented\" role=\"group\""
      + " aria-label=\"Assignment filter\">"
      + "<button type=\"button\" class=\"button button--secondary is-selected\""
      + " data-filter=\"active\" aria-pressed=\"true\">Active</button>"
      + "<button type=\"button\" class=\"button button--secondary\""
      + " data-filter=\"completed\" aria-pressed=\"false\">Completed</button>"
      + "</div></div><div id=\"assignment-results\">" + cc.skeleton(4) + "</div></section>";

    var mode = "active";
    function load() {
      var results = document.getElementById("assignment-results");
      results.innerHTML = cc.skeleton(4);
      results.setAttribute("aria-busy", "true");
      return cc.api.getJson("/api/staff/issues").then(function (response) {
        var issues = response || [];
        var shown = [];
        for (var i = 0; i < issues.length; i++) {
          if ((mode === "active" && isActive(issues[i]))
              || (mode === "completed" && !isActive(issues[i]))) {
            shown.push(issues[i]);
          }
        }
        results.innerHTML = shown.length
          ? cc.issueTable(shown, "/staff-task.html?id=")
          : cc.emptyState(mode === "active" ? "No assigned work" : "No completed work",
            mode === "active"
              ? "You have no active assignments right now."
              : "Completed assignments will appear here.");
        results.setAttribute("aria-busy", "false");
      }).catch(function (error) {
        results.innerHTML = cc.notice("error", cc.describe(error));
        results.setAttribute("aria-busy", "false");
      });
    }

    var buttons = document.querySelectorAll("[data-filter]");
    for (var i = 0; i < buttons.length; i++) {
      buttons[i].addEventListener("click", function () {
        mode = this.getAttribute("data-filter");
        for (var j = 0; j < buttons.length; j++) {
          var selected = buttons[j] === this;
          buttons[j].classList.toggle("is-selected", selected);
          buttons[j].setAttribute("aria-pressed", selected ? "true" : "false");
        }
        load();
      });
    }
    load().then(function () { finish(context); });
  };

  /**
   * One assigned task: accept/decline, progress, actions and resolution.
   */
  pages["staff-task"] = function (context) {
    var cc = window.CC;
    var root = context.root;
    var issueId = cc.queryParam("id");
    if (!issueId) {
      root.innerHTML = cc.notice("error", "No task was selected.")
        + cc.emptyState("Task not found", "Choose an issue from your assigned list.",
          "<a class=\"button button--primary\" href=\"/staff-issues.html\">"
          + "Assigned issues</a>");
      finish(context);
      return;
    }

    Promise.all([
      cc.api.getJson("/api/staff/issues/" + encodeURIComponent(issueId)),
      cc.api.getJson("/api/issues/" + encodeURIComponent(issueId) + "/history"),
      cc.api.getJson("/api/issues/" + encodeURIComponent(issueId) + "/ai"),
      cc.api.getJson("/api/staff/work-history")
    ]).then(function (results) {
      var issue = results[0];
      var history = results[1] || [];
      var analyses = results[2] || [];
      var records = results[3] || [];
      var record = null;
      for (var i = 0; i < records.length; i++) {
        if (records[i].issueId === issue.issueId && records[i].state !== "REASSIGNED") {
          record = records[i];
        }
      }

      var html = "<div class=\"page-actions\">"
        + "<a class=\"button button--secondary\" href=\"/staff-issues.html\">"
        + "Back to Assigned issues</a></div>" + cc.issueSummary(issue);

      html += "<section class=\"card\"><h2>Assignment</h2>";
      if (issue.status === "ASSIGNED" && (!record || !record.accepted)) {
        html += "<p class=\"muted\">This task is waiting for your decision.</p>"
          + "<div class=\"form-actions\">"
          + "<button type=\"button\" class=\"button button--primary\" id=\"accept-task\">"
          + "Accept task</button>"
          + "<button type=\"button\" class=\"button button--destructive\" id=\"decline-task\">"
          + "Decline task</button></div>";
      } else if (issue.status === "IN_PROGRESS") {
        html += "<div class=\"assignment-notes\">"
          + "<p><strong>Progress:</strong> " + cc.esc(record && record.progressNote
            ? record.progressNote : "Not recorded yet") + "</p>"
          + "<p><strong>Actions:</strong> " + cc.esc(record && record.actions
            ? record.actions : "Not recorded yet") + "</p></div>"
          + "<form id=\"progress-form\" class=\"form-card\" novalidate>"
          + "<div class=\"field\"><label for=\"progressNote\">Progress note (required)</label>"
          + "<textarea id=\"progressNote\" rows=\"3\" maxlength=\"1000\" required></textarea>"
          + "<span class=\"field-error\" data-error=\"progressNote\" role=\"alert\"></span></div>"
          + "<button type=\"submit\" class=\"button button--secondary\">Save progress</button>"
          + "</form>"
          + "<form id=\"action-form\" class=\"form-card\" novalidate>"
          + "<div class=\"field\"><label for=\"action\">Maintenance action (required)</label>"
          + "<textarea id=\"action\" rows=\"3\" maxlength=\"1000\" required></textarea>"
          + "<span class=\"field-error\" data-error=\"action\" role=\"alert\"></span></div>"
          + "<button type=\"submit\" class=\"button button--secondary\">Add action</button>"
          + "</form>"
          + "<form id=\"resolve-form\" class=\"form-card\" novalidate>"
          + "<div class=\"field\"><label for=\"remarks\">Resolution remarks (required)</label>"
          + "<textarea id=\"remarks\" rows=\"4\" maxlength=\"2000\" required></textarea>"
          + "<span class=\"field-error\" data-error=\"remarks\" role=\"alert\"></span></div>"
          + "<button type=\"submit\" class=\"button button--primary\">Resolve issue</button>"
          + "</form>";
      } else {
        html += "<p class=\"notice notice--success\" role=\"status\">"
          + "This task is " + cc.esc(issue.status) + ". No further updates are required.</p>";
      }
      html += "</section>";

      html += "<section class=\"card\"><h2>Activity history</h2>" + cc.timeline(history)
        + "</section>";
      html += "<section class=\"card\"><div class=\"section-head\">"
        + "<h2>AI analysis</h2><a href=\"/ai-results.html?issueId="
        + encodeURIComponent(issue.issueId) + "\">Open AI results</a></div>"
        + "<button type=\"button\" class=\"button button--secondary\" id=\"summarise\">"
        + "Summarise issue</button><div id=\"ai-result\" class=\"ai-result\""
        + " aria-live=\"polite\"></div>" + cc.aiCards(analyses) + "</section>";
      root.innerHTML = html;

      function reload() {
        window.location.reload();
      }

      function showAssignmentNote(index, label, text) {
        var paragraph = document.querySelectorAll(".assignment-notes p")[index];
        if (paragraph) {
          paragraph.innerHTML = "<strong>" + label + ":</strong> " + cc.esc(text);
        }
      }

      function textError(form, field, message) {
        var element = form.querySelector("[data-error=\"" + field + "\"]");
        if (element) {
          element.textContent = message || "";
        }
      }

      function checkedText(form, field, min, max) {
        var element = document.getElementById(field);
        var text = element.value.trim();
        textError(form, field, "");
        if (text.length < min || text.length > max) {
          textError(form, field, field + " must be " + min + " to " + max + " characters.");
          cc.alert("error", "Please correct the highlighted fields.");
          return "";
        }
        return text;
      }

      var accept = document.getElementById("accept-task");
      if (accept) {
        accept.addEventListener("click", function (event) {
          cc.withBusy(event.currentTarget, "Working…", function () {
            return cc.api.postJson("/api/staff/issues/" + encodeURIComponent(issue.issueId)
              + "/accept");
          }).then(reload).catch(function (error) {
            fail(context, error);
          });
        });
      }

      var decline = document.getElementById("decline-task");
      if (decline) {
        decline.addEventListener("click", function (event) {
          var declineButton = event.currentTarget;
          cc.confirmModal({
            title: "Decline this task",
            message: "The issue will return to UNDER_REVIEW for reassignment.",
            confirmLabel: "Decline task",
            destructive: true,
            field: { label: "Reason", min: 10, max: 500 }
          }).then(function (reason) {
            if (!reason || typeof reason !== "string") {
              return null;
            }
            return cc.withBusy(declineButton, "Working…", function () {
              return cc.api.postJson("/api/staff/issues/" + encodeURIComponent(issue.issueId)
                + "/decline", { reason: reason });
            });
          }).then(function (result) {
            if (result) {
              reload();
            }
          }).catch(function (error) {
            fail(context, error);
          });
        });
      }

      var progressForm = document.getElementById("progress-form");
      if (progressForm) {
        progressForm.addEventListener("submit", function (event) {
          event.preventDefault();
          var note = checkedText(progressForm, "progressNote", 10, 1000);
          if (!note) {
            return;
          }
          cc.withBusy(progressForm.querySelector("button[type=\"submit\"]"), "Saving…",
            function () {
              return cc.api.putJson("/api/staff/issues/" + encodeURIComponent(issue.issueId)
                + "/progress", { progressNote: note });
            }).then(function () {
              cc.alert("success", "Progress updated.");
              showAssignmentNote(0, "Progress", note);
              document.getElementById("progressNote").value = "";
            }).catch(function (error) {
              fail(context, error);
            });
        });
      }

      var actionForm = document.getElementById("action-form");
      if (actionForm) {
        actionForm.addEventListener("submit", function (event) {
          event.preventDefault();
          var action = checkedText(actionForm, "action", 10, 1000);
          if (!action) {
            return;
          }
          cc.withBusy(actionForm.querySelector("button[type=\"submit\"]"), "Adding…",
            function () {
              return cc.api.postJson("/api/staff/issues/" + encodeURIComponent(issue.issueId)
                + "/actions", { action: action });
            }).then(function () {
              cc.alert("success", "Maintenance action recorded.");
              showAssignmentNote(1, "Actions", action);
              document.getElementById("action").value = "";
            }).catch(function (error) {
              fail(context, error);
            });
        });
      }

      var resolveForm = document.getElementById("resolve-form");
      if (resolveForm) {
        resolveForm.addEventListener("submit", function (event) {
          event.preventDefault();
          var remarks = checkedText(resolveForm, "remarks", 10, 2000);
          if (!remarks) {
            return;
          }
          cc.withBusy(resolveForm.querySelector("button[type=\"submit\"]"), "Resolving…",
            function () {
              return cc.api.postJson("/api/staff/issues/" + encodeURIComponent(issue.issueId)
                + "/resolve", { remarks: remarks });
            }).then(reload).catch(function (error) {
              fail(context, error);
            });
        });
      }

      document.getElementById("summarise").addEventListener("click", function (event) {
        cc.aiAction(event.currentTarget, "/api/ai/summary", { issueId: issue.issueId },
          document.getElementById("ai-result"));
      });
      finish(context);
    }).catch(function (error) {
      root.innerHTML = cc.notice("error", cc.describe(error))
        + cc.emptyState("Task unavailable",
          "This issue may no longer be assigned to you.",
          "<a class=\"button button--primary\" href=\"/staff-issues.html\">"
          + "Assigned issues</a>");
      finish(context);
    });
  };

  /**
   * Completed assignments recorded in assignments.txt.
   */
  pages["staff-history"] = function (context) {
    var cc = window.CC;
    var root = context.root;
    cc.api.getJson("/api/staff/work-history").then(function (response) {
      var records = response || [];
      var rows = [];
      for (var i = 0; i < records.length; i++) {
        var record = records[i];
        rows.push([
          "<a href=\"/staff-task.html?id=" + cc.esc(record.issueId) + "\">"
          + cc.esc(record.issueId) + "</a>",
          cc.badge(record.state),
          "<span class=\"tabular\">" + cc.esc(record.assignedAt) + "</span>",
          "<span class=\"tabular\">" + cc.esc(record.completedAt || "—") + "</span>",
          "<span title=\"" + cc.esc(record.resolutionRemarks) + "\">"
          + cc.esc(record.resolutionRemarks || "—") + "</span>"
        ]);
      }
      root.innerHTML = "<section class=\"card\"><h2>Completed work</h2>"
        + (rows.length ? cc.table(["Issue ID", "State", "Assigned", "Completed",
          "Resolution remarks"], rows)
          : cc.emptyState("No completed work yet",
            "Resolved assignments will appear here.")) + "</section>";
      finish(context);
    }).catch(function (error) {
      fail(context, error);
    });
  };
})();
