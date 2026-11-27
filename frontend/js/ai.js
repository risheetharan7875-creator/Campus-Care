(function () {
  "use strict";

  window.CCPages = window.CCPages || {};

  /**
   * Shared advisory AI screen. Controls are filtered by role for convenience;
   * every endpoint is independently guarded by the Java backend.
   */
  window.CCPages["ai-results"] = function (context) {
    var cc = window.CC;
    var root = context.root;
    var role = context.user.role;
    var issueId = cc.queryParam("issueId");
    var canCategory = role === "STUDENT" || role === "ADMINISTRATOR";
    var canPriority = role === "ADMINISTRATOR";
    var canSummary = true;
    var canDuplicates = role === "ADMINISTRATOR";
    var canInsights = role === "ADMINISTRATOR";

    var html = "<section class=\"card\"><div class=\"section-head\">"
      + "<h2>Issue context</h2><span class=\"muted\">Advisory only — a person decides</span>"
      + "</div><div class=\"field\"><label for=\"issueId\">Issue ID</label>"
      + "<input id=\"issueId\" type=\"text\" maxlength=\"20\" value=\"" + cc.esc(issueId)
      + "\" placeholder=\"ISS0001\"></div>"
      + "<div class=\"form-actions\" id=\"ai-controls\">";

    if (canCategory) {
      html += "<button type=\"button\" class=\"button button--secondary\""
        + " data-ai=\"category\">Suggest category</button>";
    }
    if (canSummary) {
      html += "<button type=\"button\" class=\"button button--secondary\""
        + " data-ai=\"summary\">Summarise issue</button>";
    }
    if (canPriority) {
      html += "<button type=\"button\" class=\"button button--secondary\""
        + " data-ai=\"priority\">Suggest priority</button>";
      html += "<button type=\"button\" class=\"button button--secondary\""
        + " data-ai=\"duplicates\">Check duplicates</button>";
      html += "<button type=\"button\" class=\"button button--secondary\""
        + " data-ai=\"insights\">Maintenance insights</button>";
      html += "<button type=\"button\" class=\"button button--secondary\""
        + " data-ai=\"campus-summary\">Campus summary</button>";
    }
    html += "</div><div id=\"ai-result\" class=\"ai-result\" aria-live=\"polite\"></div></section>";
    html += "<section class=\"card\"><div class=\"section-head\">"
      + "<h2>Stored analyses</h2><button type=\"button\" class=\"button button--secondary\""
      + " id=\"refresh-ai\">Refresh</button></div>"
      + "<div id=\"ai-history\">" + cc.skeleton(3) + "</div></section>";
    html += "<div class=\"page-actions\"><a class=\"button button--secondary\" href=\""
      + (role === "STUDENT" ? "/student-issues.html"
        : role === "MAINTENANCE_STAFF" ? "/staff-issues.html" : "/admin-issues.html")
      + "\">Back to issues</a></div>";
    root.innerHTML = html;

    var endpoints = {
      category: "/api/ai/category",
      priority: "/api/ai/priority",
      summary: "/api/ai/summary",
      duplicates: "/api/ai/duplicates",
      insights: "/api/ai/insights",
      "campus-summary": "/api/ai/campus-summary"
    };

    function currentPayload(feature) {
      var id = document.getElementById("issueId").value.trim();
      if (feature === "insights" || feature === "campus-summary") {
        return {};
      }
      if (!id && feature !== "duplicates") {
        cc.alert("error", "Enter an issue ID first.");
        return null;
      }
      return id ? { issueId: id } : {};
    }

    function loadHistory() {
      var id = document.getElementById("issueId").value.trim();
      var path = id ? "/api/issues/" + encodeURIComponent(id) + "/ai"
        : role === "ADMINISTRATOR" ? "/api/admin/ai/history" : "";
      var target = document.getElementById("ai-history");
      if (!path) {
        target.innerHTML = cc.emptyState("No issue selected",
          "Enter an issue ID to see its analyses, or view your own issue list.");
        return Promise.resolve();
      }
      target.innerHTML = cc.skeleton(3);
      target.setAttribute("aria-busy", "true");
      return cc.api.getJson(path).then(function (response) {
        target.innerHTML = cc.aiCards(response || []);
        target.setAttribute("aria-busy", "false");
      }).catch(function (error) {
        target.innerHTML = cc.notice("error", cc.describe(error));
        target.setAttribute("aria-busy", "false");
      });
    }

    var buttons = document.querySelectorAll("[data-ai]");
    for (var i = 0; i < buttons.length; i++) {
      buttons[i].addEventListener("click", function (event) {
        var feature = this.getAttribute("data-ai");
        var payload = currentPayload(feature);
        if (!payload) {
          return;
        }
        cc.aiAction(event.currentTarget, endpoints[feature], payload,
          document.getElementById("ai-result")).then(loadHistory);
      });
    }
    document.getElementById("refresh-ai").addEventListener("click", loadHistory);
    loadHistory().then(function () {
      root.setAttribute("aria-busy", "false");
    });
  };
})();
