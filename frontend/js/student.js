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

  /**
   * Student landing view: counts from the owned array and quick actions.
   */
  pages["student-dashboard"] = function (context) {
    var cc = window.CC;
    var root = context.root;
    return cc.api.getJson("/api/issues/mine").then(function (response) {
      var issues = response || [];
      var open = 0;
      var active = 0;
      var awaiting = 0;
      for (var i = 0; i < issues.length; i++) {
        var status = issues[i].status;
        if (status === "SUBMITTED" || status === "UNDER_REVIEW" || status === "ASSIGNED") {
          open++;
        }
        if (status === "ASSIGNED" || status === "IN_PROGRESS") {
          active++;
        }
        if (status === "RESOLVED" || status === "CLOSED") {
          awaiting++;
        }
      }

      var html = cc.metricGrid([
        cc.metric("My issues", issues.length, "All reports you submitted"),
        cc.metric("Open", open, "Waiting for review or assignment"),
        cc.metric("In progress", active, "Assigned to maintenance staff"),
        cc.metric("Resolved", awaiting, "Ready for your feedback")
      ]);
      html += "<section class=\"action-grid\" aria-label=\"Quick actions\">"
        + "<article class=\"card action-card\"><h2>Report a problem</h2>"
        + "<p>Submit a broken facility and track it from submission to resolution.</p>"
        + "<a class=\"button button--primary\" href=\"/submit-issue.html\">Submit report</a>"
        + "</article><article class=\"card action-card\"><h2>Review a repair</h2>"
        + "<p>Rate a resolved issue so the administration can review your feedback.</p>"
        + "<a class=\"button button--secondary\" href=\"/feedback.html\">Give feedback</a>"
        + "</article></section>";
      html += "<section class=\"card\"><div class=\"section-head\">"
        + "<h2>Recent reports</h2><a href=\"/student-issues.html\">View all</a></div>";
      html += issues.length
        ? cc.issueTable(issues.slice(0, 5), "/student-issue-detail.html?id=")
        : cc.emptyState("No issues yet", "Submit your first campus report.",
          "<a class=\"button button--primary\" href=\"/submit-issue.html\">Submit report</a>");
      html += "</section>";
      root.innerHTML = html;
      finish(context);
    }).catch(function (error) {
      fail(context, error);
    });
  };

  /**
   * New issue form with advisory AI and mirrored (non-authoritative) validation.
   */
  pages["submit-issue"] = function (context) {
    var cc = window.CC;
    var root = context.root;
    var options = "";
    for (var i = 0; i < cc.CATEGORIES.length; i++) {
      options += "<option value=\"" + cc.esc(cc.CATEGORIES[i]) + "\">"
        + cc.esc(cc.CATEGORIES[i]) + "</option>";
    }

    root.innerHTML = "<div class=\"submit-layout\">"
      + "<form id=\"issue-form\" class=\"card form-card\" novalidate>"
      + "<h2>Report details</h2>"
      + "<div class=\"field\"><label for=\"title\">Title (required)</label>"
      + "<input id=\"title\" name=\"title\" type=\"text\" maxlength=\"120\" required>"
      + "<span class=\"field-error\" data-error=\"title\" role=\"alert\"></span></div>"
      + "<div class=\"field\"><label for=\"description\">Description (required)</label>"
      + "<textarea id=\"description\" name=\"description\" rows=\"6\" maxlength=\"2000\""
      + " required></textarea><span class=\"field-hint\" id=\"description-count\">"
      + "0 / 2000 characters</span>"
      + "<span class=\"field-error\" data-error=\"description\" role=\"alert\"></span></div>"
      + "<div class=\"field-grid\">"
      + "<div class=\"field\"><label for=\"category\">Category (required)</label>"
      + "<select id=\"category\" name=\"category\" required><option value=\"\">"
      + "Select a category</option>" + options + "</select>"
      + "<span class=\"field-error\" data-error=\"category\" role=\"alert\"></span></div>"
      + "<div class=\"field\"><label for=\"location\">Location (required)</label>"
      + "<input id=\"location\" name=\"location\" type=\"text\" maxlength=\"120\" required>"
      + "<span class=\"field-error\" data-error=\"location\" role=\"alert\"></span></div></div>"
      + "<div class=\"form-actions\"><button type=\"submit\" class=\"button button--primary\""
      + " id=\"submit-issue\">Submit report</button>"
      + "<a class=\"button button--secondary\" href=\"/student-issues.html\">Cancel</a>"
      + "</div></form>"
      + "<aside class=\"card ai-panel\" aria-labelledby=\"ai-panel-title\">"
      + "<h2 id=\"ai-panel-title\">AI assistance</h2>"
      + "<p class=\"muted\">Advisory only. Your report and its priority are decided by"
      + " people, not by AI.</p>"
      + "<div class=\"form-actions\">"
      + "<button type=\"button\" class=\"button button--secondary\" id=\"suggest-category\">"
      + "Suggest category</button>"
      + "<button type=\"button\" class=\"button button--secondary\" id=\"suggest-summary\">"
      + "Summarise draft</button></div>"
      + "<div id=\"ai-result\" class=\"ai-result\" aria-live=\"polite\"></div></aside></div>";

    var form = document.getElementById("issue-form");
    var description = document.getElementById("description");
    var resultPanel = document.getElementById("ai-result");
    description.addEventListener("input", function () {
      document.getElementById("description-count").textContent =
        description.value.length + " / 2000 characters";
    });

    function value(id) {
      return document.getElementById(id).value.trim();
    }

    function setFieldError(field, message) {
      var element = form.querySelector("[data-error=\"" + field + "\"]");
      if (element) {
        element.textContent = message || "";
      }
    }

    function payload() {
      return {
        title: value("title"),
        description: value("description"),
        category: value("category"),
        location: value("location")
      };
    }

    function clearErrors() {
      setFieldError("title", "");
      setFieldError("description", "");
      setFieldError("category", "");
      setFieldError("location", "");
    }

    function validText(data) {
      var ok = true;
      clearErrors();
      if (data.title.length < 5 || data.title.length > 120) {
        setFieldError("title", "Title must be 5 to 120 characters.");
        ok = false;
      }
      if (data.description.length < 10 || data.description.length > 2000) {
        setFieldError("description", "Description must be 10 to 2000 characters.");
        ok = false;
      }
      if (!ok) {
        cc.alert("error", "Please correct the highlighted fields.");
      }
      return ok;
    }

    function valid(data) {
      var ok = validText(data);
      if (cc.CATEGORIES.indexOf(data.category) < 0) {
        setFieldError("category", "Choose one of the eight campus categories.");
        ok = false;
      }
      if (data.location.length < 3 || data.location.length > 120) {
        setFieldError("location", "Location must be 3 to 120 characters.");
        ok = false;
      }
      if (!ok) {
        cc.alert("error", "Please correct the highlighted fields.");
      }
      return ok;
    }

    function aiPayload() {
      return { title: value("title"), description: value("description") };
    }

    document.getElementById("suggest-category").addEventListener("click", function (event) {
      if (!validText(aiPayload())) {
        return;
      }
      cc.aiAction(event.currentTarget, "/api/ai/category", aiPayload(), resultPanel);
    });

    document.getElementById("suggest-summary").addEventListener("click", function (event) {
      if (!validText(aiPayload())) {
        return;
      }
      cc.aiAction(event.currentTarget, "/api/ai/summary", aiPayload(), resultPanel);
    });

    form.addEventListener("submit", function (event) {
      event.preventDefault();
      var data = payload();
      if (!valid(data)) {
        return;
      }
      cc.withBusy(document.getElementById("submit-issue"), "Submitting…", function () {
        return cc.api.postJson("/api/issues", data);
      }).then(function (created) {
        window.location.assign("/student-issue-detail.html?id=" + created.issueId
          + "&created=1");
      }).catch(function (error) {
        fail(context, error);
      });
    });

    finish(context);
  };

  /**
   * Own issues with backend-enforced keyword, category and status filters.
   */
  pages["student-issues"] = function (context) {
    var cc = window.CC;
    var root = context.root;
    var options = "<option value=\"\">All categories</option>";
    for (var c = 0; c < cc.CATEGORIES.length; c++) {
      options += "<option value=\"" + cc.esc(cc.CATEGORIES[c]) + "\">"
        + cc.esc(cc.CATEGORIES[c]) + "</option>";
    }
    var statusOptions = "<option value=\"\">All statuses</option>";
    for (var s = 0; s < cc.STATUSES.length; s++) {
      statusOptions += "<option value=\"" + cc.STATUSES[s] + "\">"
        + cc.STATUSES[s] + "</option>";
    }

    root.innerHTML = "<section class=\"card\"><form id=\"issue-filters\" class=\"filter-bar\">"
      + "<div class=\"field\"><label for=\"keyword\">Keyword</label>"
      + "<input id=\"keyword\" type=\"text\" maxlength=\"120\"></div>"
      + "<div class=\"field\"><label for=\"category\">Category</label>"
      + "<select id=\"category\">" + options + "</select></div>"
      + "<div class=\"field\"><label for=\"status\">Status</label>"
      + "<select id=\"status\">" + statusOptions + "</select></div>"
      + "<button type=\"submit\" class=\"button button--primary\">Apply filters</button>"
      + "<button type=\"button\" class=\"button button--secondary\" id=\"clear-filters\">"
      + "Clear</button></form></section>"
      + "<section class=\"card\"><div class=\"section-head\"><h2>My reports</h2>"
      + "<span id=\"result-count\" class=\"muted\"></span></div>"
      + "<div id=\"issue-results\">" + cc.skeleton(4) + "</div></section>";

    document.getElementById("keyword").value = cc.queryParam("keyword");
    document.getElementById("category").value = cc.queryParam("category");
    document.getElementById("status").value = cc.queryParam("status");

    function load() {
      var parts = [];
      var keyword = document.getElementById("keyword").value.trim();
      var category = document.getElementById("category").value;
      var status = document.getElementById("status").value;
      if (keyword) {
        parts.push("keyword=" + encodeURIComponent(keyword));
      }
      if (category) {
        parts.push("category=" + encodeURIComponent(category));
      }
      if (status) {
        parts.push("status=" + encodeURIComponent(status));
      }
      var path = "/api/issues/mine" + (parts.length ? "?" + parts.join("&") : "");
      var results = document.getElementById("issue-results");
      results.innerHTML = cc.skeleton(4);
      results.setAttribute("aria-busy", "true");
      return cc.api.getJson(path).then(function (response) {
        var issues = response || [];
        document.getElementById("result-count").textContent = issues.length + " result(s)";
        results.innerHTML = issues.length
          ? cc.issueTable(issues, "/student-issue-detail.html?id=")
          : cc.emptyState("No matching issues",
            "Try changing your filters or submit a new report.",
            "<a class=\"button button--primary\" href=\"/submit-issue.html\">"
            + "Submit report</a>");
        results.setAttribute("aria-busy", "false");
      }).catch(function (error) {
        results.innerHTML = cc.notice("error", cc.describe(error));
        results.setAttribute("aria-busy", "false");
      });
    }

    document.getElementById("issue-filters").addEventListener("submit", function (event) {
      event.preventDefault();
      load();
    });
    document.getElementById("clear-filters").addEventListener("click", function () {
      document.getElementById("keyword").value = "";
      document.getElementById("category").value = "";
      document.getElementById("status").value = "";
      load();
    });
    if (cc.queryParam("withdrawn") === "1") {
      cc.alert("success", "Report withdrawn.");
    }
    load().then(function () { finish(context); });
  };

  /**
   * One owned issue with history, advisory AI and a feedback entry point.
   */
  pages["student-issue-detail"] = function (context) {
    var cc = window.CC;
    var root = context.root;
    var issueId = cc.queryParam("id");
    if (!issueId) {
      root.innerHTML = cc.notice("error", "No issue was selected.")
        + cc.emptyState("Issue not found", "Return to your issue list and choose a report.",
          "<a class=\"button button--primary\" href=\"/student-issues.html\">My issues</a>");
      finish(context);
      return;
    }

    Promise.all([
      cc.api.getJson("/api/issues/" + encodeURIComponent(issueId)),
      cc.api.getJson("/api/issues/" + encodeURIComponent(issueId) + "/history"),
      cc.api.getJson("/api/issues/" + encodeURIComponent(issueId) + "/ai")
    ]).then(function (results) {
      var issue = results[0];
      var history = results[1] || [];
      var analyses = results[2] || [];
      var html = "<div class=\"page-actions\">"
        + "<a class=\"button button--secondary\" href=\"/student-issues.html\">"
        + "Back to My issues</a>";
      if (issue.status === "RESOLVED" || issue.status === "CLOSED") {
        html += "<a class=\"button button--primary\" href=\"/feedback.html?issueId="
          + encodeURIComponent(issue.issueId) + "\">Give feedback</a>";
      }
      html += "</div>";
      html += cc.issueSummary(issue);
      var canEdit = issue.status === "SUBMITTED";
      if (canEdit) {
        var categoryOptions = "";
        for (var c = 0; c < cc.CATEGORIES.length; c++) {
          categoryOptions += "<option value=\"" + cc.esc(cc.CATEGORIES[c]) + "\""
            + (cc.CATEGORIES[c] === issue.category ? " selected" : "") + ">"
            + cc.esc(cc.CATEGORIES[c]) + "</option>";
        }
        html += "<section class=\"card\"><div class=\"section-head\">"
          + "<h2>Manage your report</h2><div class=\"inline-actions\">"
          + "<button type=\"button\" class=\"button button--secondary\" id=\"edit-issue\">"
          + "Edit report</button>"
          + "<button type=\"button\" class=\"button button--destructive\" id=\"withdraw-issue\">"
          + "Withdraw report</button></div></div>"
          + "<form id=\"edit-issue-form\" class=\"form-card\" hidden novalidate>"
          + "<div class=\"field\"><label for=\"edit-title\">Title (5–120 characters)</label>"
          + "<input id=\"edit-title\" type=\"text\" maxlength=\"120\" required>"
          + "<span class=\"field-error\" data-error=\"title\" role=\"alert\"></span></div>"
          + "<div class=\"field\"><label for=\"edit-description\">Description</label>"
          + "<textarea id=\"edit-description\" rows=\"5\" maxlength=\"2000\" required></textarea>"
          + "<span class=\"field-error\" data-error=\"description\" role=\"alert\"></span></div>"
          + "<div class=\"field-grid\"><div class=\"field\">"
          + "<label for=\"edit-category\">Category</label>"
          + "<select id=\"edit-category\">" + categoryOptions + "</select></div>"
          + "<div class=\"field\"><label for=\"edit-location\">Location</label>"
          + "<input id=\"edit-location\" type=\"text\" maxlength=\"120\" required>"
          + "<span class=\"field-error\" data-error=\"location\" role=\"alert\"></span></div></div>"
          + "<div class=\"form-actions\"><button type=\"submit\" class=\"button button--primary\""
          + " id=\"save-issue\">Save changes</button></div></form>"
          + "<p class=\"muted\">Editing and withdrawal are available only while the report is"
          + " still SUBMITTED. Withdrawal removes the report and its history.</p></section>";
      }
      html += "<section class=\"card\"><h2>Status and action history</h2>"
        + cc.timeline(history) + "</section>";
      html += "<section class=\"card\"><div class=\"section-head\">"
        + "<h2>AI analysis</h2><a href=\"/ai-results.html?issueId="
        + encodeURIComponent(issue.issueId) + "\">Open AI results</a></div>"
        + "<button type=\"button\" class=\"button button--secondary\" id=\"summarise\">"
        + "Summarise issue</button><div id=\"ai-result\" class=\"ai-result\""
        + " aria-live=\"polite\"></div>" + cc.aiCards(analyses) + "</section>";
      root.innerHTML = html;
      if (cc.queryParam("created") === "1") {
        cc.alert("success", "Issue submitted successfully.");
      }
      if (canEdit) {
        document.getElementById("edit-title").value = issue.title || "";
        document.getElementById("edit-description").value = issue.description || "";
        document.getElementById("edit-category").value = issue.category || "Other";
        document.getElementById("edit-location").value = issue.location || "";
        var editForm = document.getElementById("edit-issue-form");
        document.getElementById("edit-issue").addEventListener("click", function () {
          editForm.hidden = !editForm.hidden;
        });
        document.getElementById("withdraw-issue").addEventListener("click", function (event) {
          cc.confirmModal({
            title: "Withdraw report",
            message: "This permanently removes the report and its history.",
            confirmLabel: "Withdraw",
            destructive: true
          }).then(function (confirmed) {
            if (!confirmed) {
              return null;
            }
            return cc.withBusy(event.currentTarget, "Withdrawing…", function () {
              return cc.api.deleteJson("/api/issues/" + encodeURIComponent(issue.issueId));
            });
          }).then(function (result) {
            if (result) {
              window.location.assign("/student-issues.html?withdrawn=1");
            }
          }).catch(function (error) {
            fail(context, error);
          });
        });
        editForm.addEventListener("submit", function (event) {
          event.preventDefault();
          var form = event.target;
          var title = document.getElementById("edit-title").value.trim();
          var description = document.getElementById("edit-description").value.trim();
          var location = document.getElementById("edit-location").value.trim();
          function setError(field, message) {
            var element = form.querySelector("[data-error=\"" + field + "\"]");
            if (element) {
              element.textContent = message || "";
            }
          }
          setError("title", "");
          setError("description", "");
          setError("location", "");
          if (title.length < 5 || title.length > 120) {
            setError("title", "Use 5 to 120 characters.");
          }
          if (description.length < 10 || description.length > 2000) {
            setError("description", "Use 10 to 2000 characters.");
          }
          if (location.length < 3 || location.length > 120) {
            setError("location", "Use 3 to 120 characters.");
          }
          if (title.length < 5 || title.length > 120 || description.length < 10
              || description.length > 2000 || location.length < 3 || location.length > 120) {
            return;
          }
          cc.withBusy(document.getElementById("save-issue"), "Saving…", function () {
            return cc.api.putJson("/api/issues/" + encodeURIComponent(issue.issueId), {
              title: title,
              description: description,
              category: document.getElementById("edit-category").value,
              location: location
            });
          }).then(function () {
            cc.alert("success", "Your report has been updated.");
            window.location.reload();
          }).catch(function (error) {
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
        + cc.emptyState("Issue unavailable",
          "The issue may not exist or may belong to another student.",
          "<a class=\"button button--primary\" href=\"/student-issues.html\">My issues</a>");
      finish(context);
    });
  };

  /**
   * Feedback form for resolved or closed issues owned by the student.
   */
  pages["feedback"] = function (context) {
    var cc = window.CC;
    var root = context.root;
    root.innerHTML = "<section class=\"card\"><h2>Eligible issues</h2>"
      + "<div id=\"eligible-list\">" + cc.skeleton(3) + "</div></section>"
      + "<section class=\"card\"><h2>Your feedback</h2>"
      + "<form id=\"feedback-form\" class=\"form-card\" novalidate>"
      + "<div class=\"field\"><label for=\"issueId\">Issue (required)</label>"
      + "<select id=\"issueId\" name=\"issueId\" required></select>"
      + "<span class=\"field-error\" data-error=\"issueId\" role=\"alert\"></span></div>"
      + "<fieldset class=\"rating-field\"><legend>Rating (required)</legend>"
      + "<div class=\"rating-options\" id=\"rating-options\"></div>"
      + "<span class=\"field-error\" data-error=\"rating\" role=\"alert\"></span></fieldset>"
      + "<div class=\"field\"><label for=\"comment\">Comment</label>"
      + "<textarea id=\"comment\" name=\"comment\" rows=\"4\" maxlength=\"1000\"></textarea>"
      + "<span class=\"field-hint\">Optional, up to 1000 characters</span></div>"
      + "<button type=\"submit\" class=\"button button--primary\" id=\"submit-feedback\">"
      + "Submit feedback</button></form></section>";

    var ratingHtml = "";
    for (var r = 1; r <= 5; r++) {
      ratingHtml += "<label class=\"rating-option\"><input type=\"radio\" name=\"rating\" value=\""
        + r + "\"> " + r + "</label>";
    }
    document.getElementById("rating-options").innerHTML = ratingHtml;

    cc.api.getJson("/api/issues/mine").then(function (response) {
      var eligible = [];
      var issues = response || [];
      for (var i = 0; i < issues.length; i++) {
        if (issues[i].status === "RESOLVED" || issues[i].status === "CLOSED") {
          eligible.push(issues[i]);
        }
      }
      var select = document.getElementById("issueId");
      var list = "";
      for (var j = 0; j < eligible.length; j++) {
        var item = eligible[j];
        list += "<p class=\"eligible-row\"><button type=\"button\" class=\"link-button\""
          + " data-issue=\"" + cc.esc(item.issueId) + "\">"
          + cc.esc(item.title) + "</button> " + cc.badge(item.status) + "</p>";
        var option = document.createElement("option");
        option.value = item.issueId;
        option.textContent = item.issueId + " — " + item.title;
        select.appendChild(option);
      }
      document.getElementById("eligible-list").innerHTML = eligible.length ? list
        : cc.emptyState("Nothing to review yet",
          "Feedback becomes available once your issue is resolved.");
      var preselect = cc.queryParam("issueId");
      if (preselect) {
        select.value = preselect;
      }
      var buttons = document.querySelectorAll("[data-issue]");
      for (var k = 0; k < buttons.length; k++) {
        buttons[k].addEventListener("click", function () {
          select.value = this.getAttribute("data-issue");
          select.scrollIntoView({ behavior: "smooth", block: "center" });
        });
      }
      finish(context);
    }).catch(function (error) {
      fail(context, error);
    });

    document.getElementById("feedback-form").addEventListener("submit", function (event) {
      event.preventDefault();
      var issueId = document.getElementById("issueId").value;
      var checked = document.querySelector("input[name=\"rating\"]:checked");
      var rating = checked ? parseInt(checked.value, 10) : 0;
      if (!issueId || rating < 1 || rating > 5) {
        cc.alert("error", "Choose an issue and a rating from 1 to 5.");
        return;
      }
      cc.withBusy(document.getElementById("submit-feedback"), "Submitting…", function () {
        return cc.api.postJson("/api/issues/" + encodeURIComponent(issueId) + "/feedback", {
          rating: rating,
          comment: document.getElementById("comment").value.trim()
        });
      }).then(function () {
        cc.alert("success", "Thank you. Your feedback has been recorded.");
        document.getElementById("feedback-form").reset();
      }).catch(function (error) {
        fail(context, error);
      });
    });
  };

  /**
   * Own-profile view with editable name/college and immutable identity fields.
   */
  pages["profile"] = function (context) {
    var cc = window.CC;
    var root = context.root;
    root.innerHTML = "<section class=\"card\">" + cc.skeleton(4) + "</section>";

    return cc.api.getJson("/api/profile").then(function (profile) {
      if (!profile) {
        fail(context, null);
        return;
      }
      root.innerHTML = "<div class=\"submit-layout\">"
        + "<form id=\"profile-form\" class=\"card form-card\" novalidate>"
        + "<h2>Your details</h2>"
        + "<div class=\"field\"><label for=\"fullName\">Full name (required)</label>"
        + "<input id=\"fullName\" name=\"fullName\" type=\"text\" maxlength=\"100\" required>"
        + "<span class=\"field-error\" data-error=\"fullName\" role=\"alert\"></span></div>"
        + "<div class=\"field\"><label for=\"residentialCollege\">Residential college"
        + " (required)</label>"
        + "<input id=\"residentialCollege\" name=\"residentialCollege\" type=\"text\""
        + " maxlength=\"100\" required>"
        + "<span class=\"field-error\" data-error=\"residentialCollege\" role=\"alert\"></span></div>"
        + "<div class=\"field-grid\">"
        + "<div class=\"field\"><label for=\"email\">Institutional email (immutable)</label>"
        + "<input id=\"email\" type=\"text\" readonly></div>"
        + "<div class=\"field\"><label for=\"matricNumber\">Matric number (immutable)</label>"
        + "<input id=\"matricNumber\" type=\"text\" readonly></div></div>"
        + "<div class=\"form-actions\"><button type=\"submit\" class=\"button button--primary\""
        + " id=\"save-profile\">Save changes</button>"
        + "<a class=\"button button--secondary\" href=\"/student-dashboard.html\">Cancel</a>"
        + "</div></form>"
        + "<aside class=\"card ai-panel\" aria-labelledby=\"profile-summary-title\">"
        + "<h2 id=\"profile-summary-title\">Account</h2>"
        + "<p class=\"muted\">Your role and identity are managed by the university"
        + " and the administrator. Only your name and college can be changed here.</p>"
        + "<dl class=\"detail-list\"><dt>User ID</dt><dd id=\"profile-id\">—</dd>"
        + "<dt>Role</dt><dd id=\"profile-role\">—</dd></dl>"
        + "</aside></div>";

      document.getElementById("fullName").value = profile.fullName || "";
      document.getElementById("residentialCollege").value = profile.residentialCollege || "";
      document.getElementById("email").value = profile.email || "";
      document.getElementById("matricNumber").value = profile.matricNumber || "—";
      document.getElementById("profile-id").textContent = profile.userId || "—";
      document.getElementById("profile-role").textContent =
        cc.ROLE_LABELS[profile.role] || profile.role || "—";

      document.getElementById("profile-form").addEventListener("submit", function (event) {
        event.preventDefault();
        var name = document.getElementById("fullName").value.trim();
        var college = document.getElementById("residentialCollege").value.trim();
        if (!name || !college) {
          cc.alert("error", "Enter both your full name and residential college.");
          return;
        }
        cc.withBusy(document.getElementById("save-profile"), "Saving…", function () {
          return cc.api.putJson("/api/profile", {
            fullName: name,
            residentialCollege: college
          });
        }).then(function (updated) {
          cc.alert("success", "Your profile has been updated.");
          if (updated) {
            document.getElementById("fullName").value = updated.fullName || name;
            document.getElementById("residentialCollege").value =
              updated.residentialCollege || college;
          }
        }).catch(function (error) {
          fail(context, error);
        });
      });
      finish(context);
    }).catch(function (error) {
      fail(context, error);
    });
  };
})();
