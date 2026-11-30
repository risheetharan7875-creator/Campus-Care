(function () {
  "use strict";

  var TOKEN_KEY = "campuscare.token";
  var USER_KEY = "campuscare.user";
  var LOGIN_PATH = "/login.html";

  /**
   * Error object carrying the backend status, code and invalid field.
   * The message is taken from the server's safe error body, not from a stack
   * trace, so it can be shown directly in the page.
   */
  function ApiError(status, code, message, field) {
    this.name = "ApiError";
    this.status = status || 0;
    this.code = code || "";
    this.message = message || "Request failed.";
    this.field = field || "";
  }
  ApiError.prototype = Object.create(Error.prototype);
  ApiError.prototype.constructor = ApiError;

  function getToken() {
    return window.localStorage.getItem(TOKEN_KEY) || "";
  }

  function setToken(token) {
    window.localStorage.setItem(TOKEN_KEY, token || "");
  }

  function clearToken() {
    window.localStorage.removeItem(TOKEN_KEY);
    window.localStorage.removeItem(USER_KEY);
  }

  function setUser(user) {
    if (user) {
      window.localStorage.setItem(USER_KEY, JSON.stringify(user));
    } else {
      window.localStorage.removeItem(USER_KEY);
    }
  }

  function getUser() {
    var raw = window.localStorage.getItem(USER_KEY);
    if (!raw) {
      return null;
    }
    try {
      return JSON.parse(raw);
    } catch (error) {
      return null;
    }
  }

  function readError(response) {
    return response.json().then(function (body) {
      var detail = body && body.error ? body.error : {};
      return new ApiError(
        response.status,
        detail.code || "",
        detail.message || "Request failed.",
        detail.field || ""
      );
    }).catch(function () {
      return new ApiError(response.status, "", "Request failed.");
    });
  }

  function redirectToLogin() {
    clearToken();
    var path = window.location.pathname;
    if (path !== LOGIN_PATH && path !== "/register.html") {
      window.location.assign(LOGIN_PATH);
    }
  }

  /**
   * Sends one fetch request with the current bearer token.
   * A 401 clears the session and redirects to the sign-in screen unless the
   * caller is the sign-in form itself.
   */
  function requestJson(path, options) {
    var settings = options || {};
    var headers = { Accept: "application/json" };
    var body = settings.body;

    if (body !== undefined && body !== null) {
      if (typeof body !== "string") {
        body = JSON.stringify(body);
      }
      headers["Content-Type"] = "application/json; charset=utf-8";
    }

    var token = getToken();
    if (token) {
      headers.Authorization = "Bearer " + token;
    }

    return window.fetch(path, {
      method: settings.method || "GET",
      headers: headers,
      body: body || null
    }).then(function (response) {
      if (!response.ok) {
        return readError(response).then(function (error) {
          if (error.status === 401 && !settings.skipAuthRedirect) {
            redirectToLogin();
          }
          throw error;
        });
      }
      return response.json().catch(function () {
        return null;
      });
    });
  }

  function getJson(path, options) {
    var settings = options || {};
    settings.method = "GET";
    return requestJson(path, settings);
  }

  function postJson(path, data, options) {
    var settings = options || {};
    settings.method = "POST";
    settings.body = data === undefined ? null : data;
    return requestJson(path, settings);
  }

  function putJson(path, data, options) {
    var settings = options || {};
    settings.method = "PUT";
    settings.body = data === undefined ? null : data;
    return requestJson(path, settings);
  }

  function deleteJson(path, options) {
    var settings = options || {};
    settings.method = "DELETE";
    return requestJson(path, settings);
  }

  /**
   * Gets a UTF-8 text response such as a saved report download.
   * Errors use the same safe ApiError shape as JSON calls.
   */
  function getText(path, options) {
    var settings = options || {};
    var headers = { Accept: "text/plain, application/json" };
    var token = getToken();
    if (token) {
      headers.Authorization = "Bearer " + token;
    }
    return window.fetch(path, {
      method: "GET",
      headers: headers
    }).then(function (response) {
      if (!response.ok) {
        return readError(response).then(function (error) {
          if (error.status === 401 && !settings.skipAuthRedirect) {
            redirectToLogin();
          }
          throw error;
        });
      }
      return response.text();
    });
  }

  window.CampusCareApi = Object.freeze({
    ApiError: ApiError,
    getJson: getJson,
    postJson: postJson,
    putJson: putJson,
    deleteJson: deleteJson,
    getText: getText,
    requestJson: requestJson,
    getToken: getToken,
    setToken: setToken,
    clearToken: clearToken,
    getUser: getUser,
    setUser: setUser,
    redirectToLogin: redirectToLogin
  });
})();
