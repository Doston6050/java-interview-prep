const BASE = ((window.APP_CONFIG && window.APP_CONFIG.apiBase) || "").replace(/\/+$/, "");
const KEY = "jip.session";

let session = load();
let refreshing = null;
let authConfigPromise = null;
let refreshGuard = () => true;
const PUBLIC_AUTH = ["/api/auth/login", "/api/auth/register", "/api/auth/refresh", "/api/auth/logout", "/api/auth/google", "/api/auth/config", "/api/auth/password/"];

export function setRefreshGuard(fn) {
  refreshGuard = fn;
}

function isPublicAuth(path) {
  return PUBLIC_AUTH.some(p => path.startsWith(p));
}

window.addEventListener("storage", e => {
  if (e.key === KEY) {
    session = load();
    listeners.forEach(fn => fn(session));
  }
});
const listeners = new Set();

function load() {
  try {
    return JSON.parse(localStorage.getItem(KEY)) || null;
  } catch {
    return null;
  }
}

function save(value) {
  session = value;
  if (value) {
    localStorage.setItem(KEY, JSON.stringify(value));
  } else {
    localStorage.removeItem(KEY);
  }
  listeners.forEach(fn => fn(session));
}

export class ApiError extends Error {
  constructor(status, body) {
    super(messageOf(status, body));
    this.status = status;
    this.body = body;
  }
}

function messageOf(status, body) {
  if (body && body.fieldErrors && Object.keys(body.fieldErrors).length) {
    return Object.values(body.fieldErrors).join(", ");
  }
  if (body && body.message) {
    return body.message;
  }
  if (status === 0) {
    return "Server bilan aloqa yo'q. Internetni tekshiring.";
  }
  if (status === 429) {
    return "Bugungi AI limiti tugadi. Ertaga yana urinib ko'ring.";
  }
  if (status === 503) {
    return "AI xizmati hozir band. Birozdan keyin urinib ko'ring.";
  }
  return "Xatolik yuz berdi (" + status + ")";
}

export const auth = {
  get user() {
    return session ? session.user : null;
  },
  get loggedIn() {
    return !!session;
  },
  get isAdmin() {
    return !!session && session.user && session.user.role === "ADMIN";
  },
  onChange(fn) {
    listeners.add(fn);
  },
  set(tokens) {
    save({
      accessToken: tokens.accessToken,
      refreshToken: tokens.refreshToken,
      user: tokens.user
    });
  },
  updateUser(patch) {
    if (session) {
      save(Object.assign({}, session, { user: Object.assign({}, session.user, patch) }));
    }
  },
  clear() {
    save(null);
  }
};

async function refresh() {
  if (!session || !session.refreshToken) {
    throw new ApiError(401, null);
  }
  if (!refreshGuard()) {
    throw new ApiError(401, null);
  }
  if (!refreshing) {
    const token = session.refreshToken;
    refreshing = fetch(BASE + "/api/auth/refresh", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ refreshToken: token })
    }).then(async res => {
      if (!res.ok) {
        let body = null;
        try {
          body = await res.json();
        } catch {
          body = null;
        }
        if (body && body.message && body.message.includes("harakat")) {
          sessionStorage.setItem("jip.logoutReason", body.message);
        }
        auth.clear();
        throw new ApiError(401, body);
      }
      auth.set(await res.json());
    }).finally(() => {
      refreshing = null;
    });
  }
  return refreshing;
}

async function send(path, options, retried) {
  const headers = Object.assign({}, options.headers);
  if (session && session.accessToken) {
    headers.Authorization = "Bearer " + session.accessToken;
  }
  let res;
  try {
    res = await fetch(BASE + path, Object.assign({}, options, { headers }));
  } catch {
    throw new ApiError(0, null);
  }
  if (res.status === 401 && !retried && session && !isPublicAuth(path)) {
    await refresh();
    return send(path, options, true);
  }
  if (res.status === 401 && !isPublicAuth(path)) {
    auth.clear();
  }
  return res;
}

async function json(method, path, body) {
  const options = { method, headers: {} };
  if (body !== undefined) {
    options.headers["Content-Type"] = "application/json";
    options.body = JSON.stringify(body);
  }
  const res = await send(path, options, false);
  const text = await res.text();
  let data = null;
  if (text) {
    try {
      data = JSON.parse(text);
    } catch {
      data = { message: text };
    }
  }
  if (!res.ok) {
    throw new ApiError(res.status, data);
  }
  return data;
}

export const api = {
  get: path => json("GET", path),
  post: (path, body) => json("POST", path, body === undefined ? undefined : body),
  put: (path, body) => json("PUT", path, body),
  patch: (path, body) => json("PATCH", path, body),
  del: path => json("DELETE", path),
  async postBlob(path, body) {
    const res = await send(path, { method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify(body) }, false);
    if (!res.ok) {
      let data = null;
      try {
        data = await res.json();
      } catch {
        data = null;
      }
      throw new ApiError(res.status, data);
    }
    return res.blob();
  },
  async blob(path) {
    const res = await send(path, { method: "GET" }, false);
    if (!res.ok) {
      let data = null;
      try {
        data = await res.json();
      } catch {
        data = null;
      }
      throw new ApiError(res.status, data);
    }
    return res.blob();
  },
  async login(email, password) {
    auth.set(await json("POST", "/api/auth/login", { email, password }));
  },
  async register(fullName, email, password) {
    auth.set(await json("POST", "/api/auth/register", { fullName, email, password }));
  },
  async google(credential) {
    auth.set(await json("POST", "/api/auth/google", { credential }));
  },
  authConfig() {
    if (!authConfigPromise) {
      authConfigPromise = json("GET", "/api/auth/config").catch(err => {
        authConfigPromise = null;
        throw err;
      });
    }
    return authConfigPromise;
  },
  async logout() {
    const token = session && session.refreshToken;
    auth.clear();
    if (token) {
      try {
        await fetch(BASE + "/api/auth/logout", {
          method: "POST",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify({ refreshToken: token })
        });
      } catch {
        return;
      }
    }
  }
};
