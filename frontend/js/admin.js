(function () {
  "use strict";

  window.CCPages = window.CCPages || {};

  var pages = window.CCPages;

  var TRANSITIONS = {
    SUBMITTED: ["UNDER_REVIEW", "REJECTED"],
    UNDER_REVIEW: ["ASSIGNED", "REJECTED"],
    ASSIGNED: ["IN_PROGRESS", "UNDER_REVIEW"],
    IN_PROGRESS: ["RESOLVED", "ASSIGNED"],
    RESOLVED: ["CLOSED", "IN_PROGRESS"],
    CLOSED: [],
    REJECTED: []
  };

  function finish(context) {
    context.root.setAttribute("aria-busy", "false");
  }

  function fail(context, error) {
    window.CC.alert("error", window.CC.describe(error));
    finish(context);
  }

  function roleLabel(role) {
    return window.CC.ROLE_LABELS[role] || role;
  }

  /**
   * Administrator landing view built from the documented analytics endpoint.
   */
  pages["admin-dashboard"] = function (context) {
    var cc = window.CC;
    var root = context.root;
    Promise.all([
      cc.api.getJson("/api/admin/analytics"),
      cc.api.getJson("/api/admin/issues"),
      cc.api.getJson("/api/admin/feedback"),
      cc.api.getJson("/api/admin/reports")
    ]).then(function (results) {
      var analytics = results[0] || {};
      var issues = results[1] || [];
      var feedback = results[2] || [];
      var reports = results[3] || [];
      var byPriority = cc.parseCounts(analytics.byPriority);
      var critical = 0;
      for (var i = 0; i < byPriority.length; i++) {
        if (byPriority[i].label === "CRITICAL") {
          critical = parseInt(byPriority[i].count, 10) || 0;
        }
      }
      var triage = [];
      for (var j = 0; j < issues.length; j++) {
        if (issues[j].status === "SUBMITTED" || issues[j].status === "UNDER_REVIEW") {
          triage.push(issues[j]);
        }
      }

      var html = cc.metricGrid([
        cc.metric("Total issues", analytics.totalIssues || issues.length,
          "All reports in the queue"),
        cc.metric("Awaiting triage", triage.length, "Submitted or under review"),
        cc.metric("Critical priority", critical, "Highest advisory or assigned priority"),
        cc.metric("Feedback received", feedback.length, "Student reviews to inspect"),
        cc.metric("Reports saved", reports.length, "Generated .txt files")
      ]);
      html += "<section class=\"card\"><div class=\"section-head\">"
        + "<h2>Needs triage</h2><a href=\"/admin-issues.html\">Open all issues</a></div>";
      html += triage.length ? cc.issueTable(triage.slice(0, 5), "/admin-issues.html?id=")
        : cc.emptyState("Queue is clear", "No reports are waiting for review.");
      html += "</section>";
      html += "<div class=\"count-grid\">"
        + cc.countTable(cc.parseCounts(analytics.byStatus), "By status")
        + cc.countTable(cc.parseCounts(analytics.byCategory), "By category")
        + cc.countTable(cc.parseCounts(analytics.byPriority), "By priority") + "</div>";
      html += "<section class=\"action-grid\" aria-label=\"Administration shortcuts\">"
        + "<article class=\"card action-card\"><h2>Users and staff</h2>"
        + "<p>Create maintenance staff and manage active accounts.</p>"
        + "<a class=\"button button--primary\" href=\"/admin-users.html\">Manage users</a>"
        + "</article><article class=\"card action-card\"><h2>Reports and AI</h2>"
        + "<p>Generate evidence files and review advisory insights.</p>"
        + "<a class=\"button button--secondary\" href=\"/admin-reports.html\">Open reports</a>"
        + "</article></section>";
      root.innerHTML = html;
      finish(context);
    }).catch(function (error) {
      fail(context, error);
    });
  };

  /**
   * Full issue queue with triage controls and a selected issue detail panel.
   */
  pages["admin-issues"] = function (context) {
    var cc = window.CC;
    var root = context.root;
    var categoryOptions = "<option value=\"\">All categories</option>";
    for (var c = 0; c < cc.CATEGORIES.length; c++) {
      categoryOptions += "<option value=\"" + cc.esc(cc.CATEGORIES[c]) + "\">"
        + cc.esc(cc.CATEGORIES[c]) + "</option>";
    }
    var statusOptions = "<option value=\"\">All statuses</option>";
    for (var s = 0; s < cc.STATUSES.length; s++) {
      statusOptions += "<option value=\"" + cc.STATUSES[s] + "\">"
        + cc.STATUSES[s] + "</option>";
    }
    var priorityOptions = "<option value=\"\">All priorities</option>";
    for (var p = 0; p < cc.PRIORITIES.length; p++) {
      priorityOptions += "<option value=\"" + cc.PRIORITIES[p] + "\">"
        + cc.PRIORITIES[p] + "</option>";
    }

    root.innerHTML = "<section class=\"card\"><form id=\"admin-filters\" class=\"filter-bar\">"
      + "<div class=\"field\"><label for=\"keyword\">Keyword</label>"
      + "<input id=\"keyword\" type=\"text\" maxlength=\"120\"></div>"
      + "<div class=\"field\"><label for=\"category\">Category</label>"
      + "<select id=\"category\">" + categoryOptions + "</select></div>"
      + "<div class=\"field\"><label for=\"status\">Status</label>"
      + "<select id=\"status\">" + statusOptions + "</select></div>"
      + "<div class=\"field\"><label for=\"priority\">Priority</label>"
      + "<select id=\"priority\">" + priorityOptions + "</select></div>"
      + "<button type=\"submit\" class=\"button button--primary\">Apply filters</button>"
      + "<button type=\"button\" class=\"button button--secondary\" id=\"clear-filters\">"
      + "Clear</button></form></section>"
      + "<section class=\"card\"><div class=\"section-head\"><h2>All issues</h2>"
      + "<span id=\"result-count\" class=\"muted\"></span></div>"
      + "<div id=\"issue-results\">" + cc.skeleton(5) + "</div></section>"
      + "<div id=\"issue-detail\"></div>";

    document.getElementById("keyword").value = cc.queryParam("keyword");
    document.getElementById("category").value = cc.queryParam("category");
    document.getElementById("status").value = cc.queryParam("status");
    document.getElementById("priority").value = cc.queryParam("priority");

    function loadList() {
      var parts = [];
      var keyword = document.getElementById("keyword").value.trim();
      var category = document.getElementById("category").value;
      var status = document.getElementById("status").value;
      var priority = document.getElementById("priority").value;
      if (keyword) {
        parts.push("keyword=" + encodeURIComponent(keyword));
      }
      if (category) {
        parts.push("category=" + encodeURIComponent(category));
      }
      if (status) {
        parts.push("status=" + encodeURIComponent(status));
      }
      if (priority) {
        parts.push("priority=" + encodeURIComponent(priority));
      }
      var results = document.getElementById("issue-results");
      results.innerHTML = cc.skeleton(5);
      return cc.api.getJson("/api/admin/issues" + (parts.length ? "?" + parts.join("&") : ""))
        .then(function (response) {
          var issues = response || [];
          document.getElementById("result-count").textContent = issues.length + " result(s)";
          results.innerHTML = issues.length
            ? cc.issueTable(issues, "/admin-issues.html?id=")
            : cc.emptyState("No issues match these filters",
              "Clear the filters or wait for new reports.");
        }).catch(function (error) {
          results.innerHTML = cc.notice("error", cc.describe(error));
        });
    }

    document.getElementById("admin-filters").addEventListener("submit", function (event) {
      event.preventDefault();
      loadList();
    });
    document.getElementById("clear-filters").addEventListener("click", function () {
      document.getElementById("keyword").value = "";
      document.getElementById("category").value = "";
      document.getElementById("status").value = "";
      document.getElementById("priority").value = "";
      loadList();
    });

    var selected = cc.queryParam("id");
    var detail = document.getElementById("issue-detail");

    function loadDetail(issueId) {
      Promise.all([
        cc.api.getJson("/api/admin/issues/" + encodeURIComponent(issueId)),
        cc.api.getJson("/api/issues/" + encodeURIComponent(issueId) + "/history"),
        cc.api.getJson("/api/admin/users"),
        cc.api.getJson("/api/issues/" + encodeURIComponent(issueId) + "/ai")
      ]).then(function (results) {
        var issue = results[0];
        var history = results[1] || [];
        var users = results[2] || [];
        var analyses = results[3] || [];
        var staffOptions = "<option value=\"\">Select active staff</option>";
        for (var i = 0; i < users.length; i++) {
          if (users[i].role === "MAINTENANCE_STAFF" && users[i].active === true) {
            staffOptions += "<option value=\"" + cc.esc(users[i].userId) + "\">"
              + cc.esc(users[i].fullName) + " (" + cc.esc(users[i].userId) + ")</option>";
          }
        }
        var allowed = TRANSITIONS[issue.status] || [];
        var statusOptionsHtml = "";
        for (var j = 0; j < allowed.length; j++) {
          statusOptionsHtml += "<option value=\"" + allowed[j] + "\">"
            + allowed[j] + "</option>";
        }
        var canAssign = issue.status === "UNDER_REVIEW" || issue.status === "IN_PROGRESS";

        detail.innerHTML = "<section class=\"card detail-section\"><div class=\"section-head\">"
          + "<h2>Review " + cc.esc(issue.issueId) + "</h2>"
          + "<button type=\"button\" class=\"button button--text\" id=\"close-detail\">"
          + "Close</button></div>" + cc.issueSummary(issue)
          + "<div class=\"triage-grid\">"
          + "<form id=\"priority-form\" class=\"form-card\" novalidate>"
          + "<h3>Set final priority</h3>"
          + "<div class=\"field\"><label for=\"final-priority\">Priority</label>"
          + "<select id=\"final-priority\">" + priorityOptions.replace("All priorities",
            "Select priority") + "</select></div>"
          + "<button type=\"submit\" class=\"button button--primary\">Save priority</button>"
          + "</form><form id=\"assign-form\" class=\"form-card\" novalidate>"
          + "<h3>" + (issue.status === "IN_PROGRESS" ? "Reassign technician" : "Assign technician")
          + "</h3><div class=\"field\"><label for=\"staffId\">Maintenance staff</label>"
          + "<select id=\"staffId\">" + staffOptions + "</select></div>"
          + (canAssign ? "<button type=\"submit\" class=\"button button--primary\">"
            + "Assign technician</button>"
            : "<p class=\"muted\">Move this issue to UNDER_REVIEW before assigning.</p>")
          + "</form><form id=\"status-form\" class=\"form-card\" novalidate>"
          + "<h3>Apply status change</h3>"
          + "<div class=\"field\"><label for=\"new-status\">Next status</label>"
          + "<select id=\"new-status\">" + statusOptionsHtml + "</select></div>"
          + "<div class=\"field\"><label for=\"status-note\">Note</label>"
          + "<input id=\"status-note\" type=\"text\" maxlength=\"500\""
          + " placeholder=\"Optional note\"></div>"
          + (allowed.length ? "<button type=\"submit\" class=\"button button--secondary\">"
            + "Apply status</button>" : "<p class=\"muted\">This status is final.</p>")
          + "</form></div>"
          + "<div class=\"form-actions\">"
          + "<button type=\"button\" class=\"button button--secondary\" id=\"suggest-priority\">"
          + "Suggest priority</button>"
          + "<button type=\"button\" class=\"button button--secondary\" id=\"check-duplicates\">"
          + "Check duplicates</button>"
          + "<a class=\"button button--text\" href=\"/ai-results.html?issueId="
          + encodeURIComponent(issue.issueId) + "\">Open AI results</a></div>"
          + "<div id=\"ai-result\" class=\"ai-result\" aria-live=\"polite\"></div>"
          + "<h3>Status and action history</h3>" + cc.timeline(history)
          + "<h3>Stored AI analyses</h3>" + cc.aiCards(analyses) + "</section>";

        document.getElementById("close-detail").addEventListener("click", function () {
          detail.innerHTML = "";
        });

        document.getElementById("priority-form").addEventListener("submit", function (event) {
          event.preventDefault();
          var priority = document.getElementById("final-priority").value;
          if (cc.PRIORITIES.indexOf(priority) < 0) {
            cc.alert("error", "Choose a priority from LOW, MEDIUM, HIGH or CRITICAL.");
            return;
          }
          cc.withBusy(event.target.querySelector("button[type=\"submit\"]"), "Saving…",
            function () {
              return cc.api.putJson("/api/admin/issues/" + encodeURIComponent(issue.issueId)
                + "/priority", { priority: priority });
            }).then(function () {
              cc.alert("success", "Priority updated.");
              loadList();
              loadDetail(issue.issueId);
            }).catch(function (error) {
              fail(context, error);
            });
        });

        document.getElementById("assign-form").addEventListener("submit", function (event) {
          event.preventDefault();
          var staffId = document.getElementById("staffId").value;
          if (!staffId) {
            cc.alert("error", "Select an active maintenance staff member.");
            return;
          }
          cc.confirmModal({
            title: issue.status === "IN_PROGRESS" ? "Reassign this issue" : "Assign this issue",
            message: "The selected staff member will own this task.",
            confirmLabel: "Assign technician"
          }).then(function (confirmed) {
            if (!confirmed) {
              return null;
            }
            return cc.withBusy(event.target.querySelector("button[type=\"submit\"]"),
              "Assigning…", function () {
                return cc.api.postJson("/api/admin/issues/" + encodeURIComponent(issue.issueId)
                  + "/assign", { staffId: staffId });
              });
          }).then(function (result) {
            if (result) {
              cc.alert("success", "Issue assigned.");
              loadList();
              loadDetail(issue.issueId);
            }
          }).catch(function (error) {
            fail(context, error);
          });
        });

        document.getElementById("status-form").addEventListener("submit", function (event) {
          event.preventDefault();
          var newStatus = document.getElementById("new-status").value;
          if (allowed.indexOf(newStatus) < 0) {
            cc.alert("error", "Choose a permitted next status.");
            return;
          }
          cc.withBusy(event.target.querySelector("button[type=\"submit\"]"), "Applying…",
            function () {
              return cc.api.putJson("/api/admin/issues/" + encodeURIComponent(issue.issueId)
                + "/status", {
                status: newStatus,
                note: document.getElementById("status-note").value.trim()
              });
            }).then(function () {
              cc.alert("success", "Status updated.");
              loadList();
              loadDetail(issue.issueId);
            }).catch(function (error) {
              fail(context, error);
            });
        });

        document.getElementById("suggest-priority").addEventListener("click", function (event) {
          cc.aiAction(event.currentTarget, "/api/ai/priority", { issueId: issue.issueId },
            document.getElementById("ai-result"));
        });
        document.getElementById("check-duplicates").addEventListener("click", function (event) {
          cc.aiAction(event.currentTarget, "/api/ai/duplicates", { issueId: issue.issueId },
            document.getElementById("ai-result"));
        });
      }).catch(function (error) {
        detail.innerHTML = cc.notice("error", cc.describe(error));
      });
    }

    loadList().then(function () {
      if (selected) {
        loadDetail(selected);
      }
      finish(context);
    });
  };

  /**
   * Creates maintenance staff or administrator accounts and toggles staff status.
   */
  pages["admin-staff"] = function (context) {
    var cc = window.CC;
    var root = context.root;
    root.innerHTML = "<section class=\"card\"><h2>Create maintenance staff</h2>"
      + "<form id=\"staff-form\" class=\"form-card\" novalidate>"
      + "<div class=\"field-grid\">"
      + "<div class=\"field\"><label for=\"fullName\">Full name (required)</label>"
      + "<input id=\"fullName\" type=\"text\" maxlength=\"100\" required>"
      + "<span class=\"field-error\" data-error=\"fullName\" role=\"alert\"></span></div>"
      + "<div class=\"field\"><label for=\"email\">Email (required)</label>"
      + "<input id=\"email\" type=\"email\" maxlength=\"120\" required>"
      + "<span class=\"field-error\" data-error=\"email\" role=\"alert\"></span></div></div>"
      + "<div class=\"field-grid\">"
      + "<div class=\"field\"><label for=\"password\">Password (required)</label>"
      + "<input id=\"password\" type=\"password\" required>"
      + "<span class=\"field-error\" data-error=\"password\" role=\"alert\"></span></div>"
      + "<div class=\"field\"><label for=\"confirmPassword\">Confirm password (required)</label>"
      + "<input id=\"confirmPassword\" type=\"password\" required></div></div>"
      + "<div class=\"field-grid\">"
      + "<div class=\"field\"><label for=\"specialty\">Specialty</label>"
      + "<input id=\"specialty\" type=\"text\" maxlength=\"100\"></div>"
      + "<div class=\"field\"><label for=\"maxConcurrent\">Maximum concurrent jobs</label>"
      + "<input id=\"maxConcurrent\" type=\"number\" min=\"1\" max=\"5\" value=\"2\"></div></div>"
      + "<p class=\"muted\">Accounts are always created with the Maintenance staff role.</p>"
      + "<button type=\"submit\" class=\"button button--primary\" id=\"create-staff\">"
      + "Create staff account</button></form></section>"
      + "<section class=\"card\"><h2>Create administrator</h2>"
      + "<form id=\"admin-form\" class=\"form-card\" novalidate>"
      + "<div class=\"field-grid\">"
      + "<div class=\"field\"><label for=\"admin-name\">Full name (required)</label>"
      + "<input id=\"admin-name\" type=\"text\" maxlength=\"100\" required>"
      + "<span class=\"field-error\" data-admin-error=\"fullName\" role=\"alert\"></span></div>"
      + "<div class=\"field\"><label for=\"admin-email\">Email (required)</label>"
      + "<input id=\"admin-email\" type=\"email\" maxlength=\"120\" required>"
      + "<span class=\"field-error\" data-admin-error=\"email\" role=\"alert\"></span></div></div>"
      + "<div class=\"field-grid\">"
      + "<div class=\"field\"><label for=\"admin-password\">Password (required)</label>"
      + "<input id=\"admin-password\" type=\"password\" required>"
      + "<span class=\"field-error\" data-admin-error=\"password\" role=\"alert\"></span></div>"
      + "<div class=\"field\"><label for=\"admin-confirm\">Confirm password (required)</label>"
      + "<input id=\"admin-confirm\" type=\"password\" required></div></div>"
      + "<div class=\"field-grid\">"
      + "<div class=\"field\"><label for=\"admin-department\">Department (required)</label>"
      + "<input id=\"admin-department\" type=\"text\" maxlength=\"100\" required></div>"
      + "<div class=\"field\"><label for=\"admin-clearance\">Clearance level (1–5)</label>"
      + "<input id=\"admin-clearance\" type=\"number\" min=\"1\" max=\"5\" value=\"1\"></div></div>"
      + "<p class=\"muted\">Only an administrator can create another administrator.</p>"
      + "<button type=\"submit\" class=\"button button--primary\" id=\"create-admin\">"
      + "Create administrator account</button></form></section>"
      + "<section class=\"card\"><div class=\"section-head\"><h2>Maintenance staff</h2>"
      + "<a href=\"/admin-users.html\">View all users</a></div>"
      + "<div id=\"staff-list\">" + cc.skeleton(3) + "</div></section>";

    function loadStaff() {
      cc.api.getJson("/api/admin/users").then(function (response) {
        var users = response || [];
        var rows = [];
        for (var i = 0; i < users.length; i++) {
          if (users[i].role !== "MAINTENANCE_STAFF") {
            continue;
          }
          var userId = cc.esc(users[i].userId);
          rows.push([
            "<span class=\"tabular\">" + userId + "</span>",
            cc.esc(users[i].fullName),
            cc.esc(users[i].email),
            cc.badge(users[i].active ? "true" : "false"),
            "<button type=\"button\" class=\"button button--text\" data-status-user=\""
            + userId + "\" data-active=\"" + (users[i].active ? "true" : "false") + "\">"
            + (users[i].active ? "Deactivate" : "Activate") + "</button>"
          ]);
        }
        var list = document.getElementById("staff-list");
        list.innerHTML = rows.length
          ? cc.table(["Staff ID", "Name", "Email", "Active", "Action"], rows)
          : cc.emptyState("No staff accounts yet",
            "Create a maintenance staff account to receive assignments.");
        var buttons = list.querySelectorAll("[data-status-user]");
        for (var j = 0; j < buttons.length; j++) {
          buttons[j].addEventListener("click", function () {
            changeStatus(this.getAttribute("data-status-user"),
              this.getAttribute("data-active") !== "true", this);
          });
        }
      }).catch(function (error) {
        document.getElementById("staff-list").innerHTML =
          cc.notice("error", cc.describe(error));
      });
    }

    function changeStatus(userId, activate, button) {
      cc.confirmModal({
        title: activate ? "Activate account" : "Deactivate account",
        message: activate ? "This staff member can receive new assignments."
          : "This staff member will no longer receive new assignments.",
        confirmLabel: activate ? "Activate" : "Deactivate",
        destructive: !activate
      }).then(function (confirmed) {
        if (!confirmed) {
          return null;
        }
        return cc.withBusy(button, "Working…", function () {
          return cc.api.putJson("/api/admin/users/" + encodeURIComponent(userId)
            + "/status", { active: activate });
        });
      }).then(function (result) {
        if (result) {
          cc.alert("success", "Account status updated.");
          loadStaff();
        }
      }).catch(function (error) {
        fail(context, error);
      });
    }

    document.getElementById("staff-form").addEventListener("submit", function (event) {
      event.preventDefault();
      var form = event.target;
      var password = document.getElementById("password").value;
      var confirmation = document.getElementById("confirmPassword").value;
      var email = document.getElementById("email").value.trim();
      var name = document.getElementById("fullName").value.trim();
      var valid = true;
      function fieldError(id, message) {
        var element = form.querySelector("[data-error=\"" + id + "\"]");
        if (element) {
          element.textContent = message || "";
        }
      }
      fieldError("fullName", "");
      fieldError("email", "");
      fieldError("password", "");
      if (name.length < 3) {
        fieldError("fullName", "Enter at least 3 characters.");
        valid = false;
      }
      if (email.indexOf("@") < 0 || email.length < 5) {
        fieldError("email", "Enter a valid campus email address.");
        valid = false;
      }
      if (password.length < 8 || !/[A-Za-z]/.test(password) || !/[0-9]/.test(password)) {
        fieldError("password", "Use at least 8 characters with a letter and a digit.");
        valid = false;
      }
      if (password !== confirmation) {
        cc.alert("error", "Passwords do not match.");
        return;
      }
      if (!valid) {
        cc.alert("error", "Please correct the highlighted fields.");
        return;
      }
      cc.withBusy(document.getElementById("create-staff"), "Creating…", function () {
        return cc.api.postJson("/api/admin/users", {
          fullName: name,
          email: email,
          password: password,
          confirmPassword: confirmation,
          specialty: document.getElementById("specialty").value.trim(),
          maxConcurrent: parseInt(document.getElementById("maxConcurrent").value, 10) || 2
        });
      }).then(function () {
        cc.alert("success", "Maintenance staff account created.");
        form.reset();
        loadStaff();
      }).catch(function (error) {
        fail(context, error);
      });
    });

    document.getElementById("admin-form").addEventListener("submit", function (event) {
      event.preventDefault();
      var form = event.target;
      var name = document.getElementById("admin-name").value.trim();
      var email = document.getElementById("admin-email").value.trim();
      var password = document.getElementById("admin-password").value;
      var confirmation = document.getElementById("admin-confirm").value;
      var department = document.getElementById("admin-department").value.trim();
      var clearance = parseInt(document.getElementById("admin-clearance").value, 10);
      function setError(field, message) {
        var element = form.querySelector("[data-admin-error=\"" + field + "\"]");
        if (element) {
          element.textContent = message || "";
        }
      }
      setError("fullName", "");
      setError("email", "");
      setError("password", "");
      var valid = true;
      if (name.length < 3) {
        setError("fullName", "Enter at least 3 characters.");
        valid = false;
      }
      if (email.indexOf("@") < 0 || email.length < 5) {
        setError("email", "Enter a valid campus email address.");
        valid = false;
      }
      if (password.length < 8 || !/[A-Za-z]/.test(password) || !/[0-9]/.test(password)) {
        setError("password", "Use at least 8 characters with a letter and a digit.");
        valid = false;
      }
      if (password !== confirmation) {
        cc.alert("error", "Passwords do not match.");
        return;
      }
      if (department.length < 2 || !isFinite(clearance) || clearance < 1 || clearance > 5) {
        cc.alert("error", "Enter a department and a clearance level from 1 to 5.");
        return;
      }
      if (!valid) {
        cc.alert("error", "Please correct the highlighted fields.");
        return;
      }
      cc.withBusy(document.getElementById("create-admin"), "Creating…", function () {
        return cc.api.postJson("/api/admin/administrators", {
          fullName: name,
          email: email,
          password: password,
          confirmPassword: confirmation,
          department: department,
          clearanceLevel: clearance
        });
      }).then(function () {
        cc.alert("success", "Administrator account created.");
        form.reset();
        loadStaff();
      }).catch(function (error) {
        fail(context, error);
      });
    });

    loadStaff();
    finish(context);
  };

  /**
   * Full user roster across all roles with status control.
   */
  pages["admin-users"] = function (context) {
    var cc = window.CC;
    var root = context.root;
    root.innerHTML = "<section class=\"card\"><div class=\"section-head\">"
      + "<h2>All users</h2><a href=\"/admin-staff.html\">Create staff / admin account</a></div>"
      + "<div class=\"segmented\" role=\"group\" aria-label=\"Role filter\">"
      + "<button type=\"button\" class=\"button button--secondary is-selected\""
      + " data-role-filter=\"ALL\" aria-pressed=\"true\">All</button>"
      + "<button type=\"button\" class=\"button button--secondary\""
      + " data-role-filter=\"STUDENT\" aria-pressed=\"false\">Students</button>"
      + "<button type=\"button\" class=\"button button--secondary\""
      + " data-role-filter=\"MAINTENANCE_STAFF\" aria-pressed=\"false\">Staff</button>"
      + "<button type=\"button\" class=\"button button--secondary\""
      + " data-role-filter=\"ADMINISTRATOR\" aria-pressed=\"false\">Administrators</button>"
      + "</div><div id=\"user-list\">" + cc.skeleton(5) + "</div></section>";

    var filter = "ALL";
    function load() {
      cc.api.getJson("/api/admin/users").then(function (response) {
        var users = response || [];
        var rows = [];
        for (var i = 0; i < users.length; i++) {
          if (filter !== "ALL" && users[i].role !== filter) {
            continue;
          }
          var userId = cc.esc(users[i].userId);
          var isSelf = users[i].userId === context.user.userId;
          rows.push([
            "<span class=\"tabular\">" + userId + "</span>",
            cc.esc(users[i].fullName),
            cc.esc(users[i].email),
            cc.esc(roleLabel(users[i].role)),
            cc.badge(users[i].active ? "true" : "false"),
            isSelf ? "<span class=\"muted\">Your account</span>"
              : "<button type=\"button\" class=\"button button--text\" data-user-id=\""
                + userId + "\" data-active=\"" + (users[i].active ? "true" : "false")
                + "\">" + (users[i].active ? "Deactivate" : "Activate") + "</button>"
          ]);
        }
        var list = document.getElementById("user-list");
        list.innerHTML = rows.length ? cc.table(["User ID", "Name", "Email", "Role",
          "Active", "Action"], rows)
          : cc.emptyState("No users found", "Adjust the role filter.");
        var buttons = list.querySelectorAll("[data-user-id]");
        for (var j = 0; j < buttons.length; j++) {
          buttons[j].addEventListener("click", function () {
            var id = this.getAttribute("data-user-id");
            var activate = this.getAttribute("data-active") !== "true";
            var button = this;
            cc.confirmModal({
              title: activate ? "Activate account" : "Deactivate account",
              message: "The backend protects the last active administrator.",
              confirmLabel: activate ? "Activate" : "Deactivate",
              destructive: !activate
            }).then(function (confirmed) {
              if (!confirmed) {
                return null;
              }
              return cc.withBusy(button, "Working…", function () {
                return cc.api.putJson("/api/admin/users/" + encodeURIComponent(id)
                  + "/status", { active: activate });
              });
            }).then(function (result) {
              if (result) {
                cc.alert("success", "Account status updated.");
                load();
              }
            }).catch(function (error) {
              fail(context, error);
            });
          });
        }
      }).catch(function (error) {
        document.getElementById("user-list").innerHTML = cc.notice("error", cc.describe(error));
      });
    }

    var buttons = document.querySelectorAll("[data-role-filter]");
    for (var i = 0; i < buttons.length; i++) {
      buttons[i].addEventListener("click", function () {
        filter = this.getAttribute("data-role-filter");
        for (var j = 0; j < buttons.length; j++) {
          var selected = buttons[j] === this;
          buttons[j].classList.toggle("is-selected", selected);
          buttons[j].setAttribute("aria-pressed", selected ? "true" : "false");
        }
        load();
      });
    }
    load();
    finish(context);
  };

  /**
   * Analytics counts, report generation and saved report listing.
   */
  pages["admin-reports"] = function (context) {
    var cc = window.CC;
    var root = context.root;
    root.innerHTML = "<section class=\"card\"><div class=\"section-head\">"
      + "<h2>Generate a report</h2><button type=\"button\" class=\"button button--secondary\""
      + " id=\"refresh-analytics\">Refresh analytics</button></div>"
      + "<div id=\"analytics\"></div>"
      + "<form id=\"report-form\" class=\"form-card\" novalidate>"
      + "<div class=\"field\"><label for=\"reportType\">Report type</label>"
      + "<select id=\"reportType\"><option value=\"issues\">Issues</option>"
      + "<option value=\"analytics\">Analytics</option>"
      + "<option value=\"ai-summary\">AI campus summary</option></select></div>"
      + "<p class=\"muted\">The ai-summary report uses advisory AI and remains useful"
      + " when AI is unavailable.</p>"
      + "<button type=\"submit\" class=\"button button--primary\" id=\"generate-report\">"
      + "Generate report</button></form></section>"
      + "<section class=\"card\"><div class=\"section-head\"><h2>Saved reports</h2>"
      + "<button type=\"button\" class=\"button button--secondary\" id=\"refresh-reports\">"
      + "Refresh list</button></div><div id=\"report-list\">" + cc.skeleton(3)
      + "</div></section>";

    function loadAnalytics() {
      cc.api.getJson("/api/admin/analytics").then(function (data) {
        document.getElementById("analytics").innerHTML = "<div class=\"count-grid\">"
          + cc.countTable(cc.parseCounts(data.byStatus), "By status")
          + cc.countTable(cc.parseCounts(data.byCategory), "By category")
          + cc.countTable(cc.parseCounts(data.byPriority), "By priority") + "</div>";
      }).catch(function (error) {
        document.getElementById("analytics").innerHTML = cc.notice("error", cc.describe(error));
      });
    }

    function loadReports() {
      cc.api.getJson("/api/admin/reports").then(function (response) {
        var files = response || [];
        var rows = [];
        for (var i = 0; i < files.length; i++) {
          rows.push(["<span class=\"tabular\">" + cc.esc(files[i]) + "</span>",
            "reports/" + cc.esc(files[i]),
            "<button type=\"button\" class=\"button button--secondary\" data-download-report=\""
            + cc.esc(files[i]) + "\">Download</button>"]);
        }
        var list = document.getElementById("report-list");
        list.innerHTML = rows.length
          ? cc.table(["File name", "Location", "Action"], rows)
          : cc.emptyState("No reports yet",
            "Generate your first report using the controls above.");
        var buttons = list.querySelectorAll("[data-download-report]");
        for (var j = 0; j < buttons.length; j++) {
          buttons[j].addEventListener("click", function () {
            downloadReport(this.getAttribute("data-download-report"), this);
          });
        }
      }).catch(function (error) {
        document.getElementById("report-list").innerHTML = cc.notice("error", cc.describe(error));
      });
    }

    function downloadReport(fileName, button) {
      cc.withBusy(button, "Downloading…", function () {
        return cc.api.getText("/api/admin/reports/" + encodeURIComponent(fileName));
      }).then(function (text) {
        var blob = new Blob([text], { type: "text/plain;charset=utf-8" });
        var url = window.URL.createObjectURL(blob);
        var link = document.createElement("a");
        link.href = url;
        link.download = fileName;
        document.body.appendChild(link);
        link.click();
        document.body.removeChild(link);
        window.URL.revokeObjectURL(url);
      }).catch(function (error) {
        fail(context, error);
      });
    }

    document.getElementById("refresh-analytics").addEventListener("click", loadAnalytics);
    document.getElementById("refresh-reports").addEventListener("click", loadReports);
    document.getElementById("report-form").addEventListener("submit", function (event) {
      event.preventDefault();
      var type = document.getElementById("reportType").value;
      if (["issues", "analytics", "ai-summary"].indexOf(type) < 0) {
        cc.alert("error", "Choose a valid report type.");
        return;
      }
      cc.withBusy(document.getElementById("generate-report"), "Generating…", function () {
        return cc.api.postJson("/api/admin/reports", { reportType: type });
      }).then(function (result) {
        cc.alert("success", "Report saved: " + result.fileName + ".");
        loadReports();
      }).catch(function (error) {
        fail(context, error);
      });
    });
    loadAnalytics();
    loadReports();
    finish(context);
  };

  /**
   * Advisory insights and the full stored AI analysis history.
   */
  pages["admin-ai"] = function (context) {
    var cc = window.CC;
    var root = context.root;
    root.innerHTML = "<section class=\"ai-grid\">"
      + "<article class=\"card\"><h2>Maintenance insights</h2>"
      + "<p class=\"muted\">Advisory themes from the current issue queue.</p>"
      + "<button type=\"button\" class=\"button button--primary\" id=\"insights-button\">"
      + "Generate insights</button><div id=\"insights-result\" class=\"ai-result\""
      + " aria-live=\"polite\"></div></article>"
      + "<article class=\"card\"><h2>Campus summary</h2>"
      + "<p class=\"muted\">Advisory campus-wide narrative for management.</p>"
      + "<button type=\"button\" class=\"button button--secondary\" id=\"campus-button\">"
      + "Generate summary</button><div id=\"campus-result\" class=\"ai-result\""
      + " aria-live=\"polite\"></div></article></section>"
      + "<section class=\"card\"><h2>Issue-specific assistance</h2>"
      + "<div class=\"field\"><label for=\"issueId\">Issue ID</label>"
      + "<input id=\"issueId\" type=\"text\" maxlength=\"20\" placeholder=\"ISS0001\"></div>"
      + "<div class=\"form-actions\">"
      + "<button type=\"button\" class=\"button button--secondary\" id=\"priority-button\">"
      + "Suggest priority</button>"
      + "<button type=\"button\" class=\"button button--secondary\" id=\"duplicates-button\">"
      + "Check duplicates</button></div>"
      + "<div id=\"issue-ai-result\" class=\"ai-result\" aria-live=\"polite\"></div></section>"
      + "<section class=\"card\"><div class=\"section-head\"><h2>Analysis history</h2>"
      + "<button type=\"button\" class=\"button button--secondary\" id=\"refresh-ai\">"
      + "Refresh</button></div><div id=\"ai-history\">" + cc.skeleton(4) + "</div></section>";

    function loadHistory() {
      cc.api.getJson("/api/admin/ai/history").then(function (response) {
        var analyses = response || [];
        var rows = [];
        for (var i = 0; i < analyses.length; i++) {
          var item = analyses[i];
          rows.push([
            "<span class=\"tabular\">" + cc.esc(item.analysisId) + "</span>",
            "<a href=\"/ai-results.html?issueId=" + encodeURIComponent(item.issueId)
            + "\">" + cc.esc(item.issueId || "—") + "</a>",
            cc.esc(item.feature),
            "<span title=\"" + cc.esc(item.reply) + "\">"
            + cc.esc(String(item.reply).slice(0, 80)) + "</span>",
            "<span class=\"tabular\">" + cc.esc(item.createdAt) + "</span>"
          ]);
        }
        document.getElementById("ai-history").innerHTML = rows.length
          ? cc.table(["Analysis ID", "Issue", "Feature", "Reply", "Created"], rows)
          : cc.emptyState("No AI history", "AI analyses will appear here after use.");
      }).catch(function (error) {
        document.getElementById("ai-history").innerHTML = cc.notice("error", cc.describe(error));
      });
    }

    document.getElementById("insights-button").addEventListener("click", function (event) {
      cc.aiAction(event.currentTarget, "/api/ai/insights", {},
        document.getElementById("insights-result")).then(loadHistory);
    });
    document.getElementById("campus-button").addEventListener("click", function (event) {
      cc.aiAction(event.currentTarget, "/api/ai/campus-summary", {},
        document.getElementById("campus-result")).then(loadHistory);
    });
    document.getElementById("priority-button").addEventListener("click", function (event) {
      var issueId = document.getElementById("issueId").value.trim();
      if (!issueId) {
        cc.alert("error", "Enter an issue ID first.");
        return;
      }
      cc.aiAction(event.currentTarget, "/api/ai/priority", { issueId: issueId },
        document.getElementById("issue-ai-result")).then(loadHistory);
    });
    document.getElementById("duplicates-button").addEventListener("click", function (event) {
      var issueId = document.getElementById("issueId").value.trim();
      if (!issueId) {
        cc.alert("error", "Enter an issue ID first.");
        return;
      }
      cc.aiAction(event.currentTarget, "/api/ai/duplicates", { issueId: issueId },
        document.getElementById("issue-ai-result")).then(loadHistory);
    });
    document.getElementById("refresh-ai").addEventListener("click", loadHistory);
    loadHistory();
    finish(context);
  };

  /**
   * Administrator review of student feedback.
   */
  pages["admin-feedback"] = function (context) {
    var cc = window.CC;
    var root = context.root;
    cc.api.getJson("/api/admin/feedback").then(function (response) {
      var feedback = response || [];
      var rows = [];
      for (var i = 0; i < feedback.length; i++) {
        var item = feedback[i];
        rows.push([
          "<span class=\"tabular\">" + cc.esc(item.feedbackId) + "</span>",
          "<a href=\"/admin-issues.html?id=" + encodeURIComponent(item.issueId)
          + "\">" + cc.esc(item.issueId) + "</a>",
          cc.esc(item.studentId),
          "<span class=\"tabular\">" + cc.esc(item.rating) + " / 5</span>",
          cc.esc(item.comment || "—"),
          "<span class=\"tabular\">" + cc.esc(item.submittedAt) + "</span>"
        ]);
      }
      root.innerHTML = "<section class=\"card\"><h2>Student feedback</h2>"
        + (rows.length ? cc.table(["Feedback ID", "Issue", "Student", "Rating", "Comment",
          "Submitted"], rows)
          : cc.emptyState("No feedback yet",
            "Student reviews appear here after an issue is resolved."))
        + "</section>";
      finish(context);
    }).catch(function (error) {
      fail(context, error);
    });
  };
})();
