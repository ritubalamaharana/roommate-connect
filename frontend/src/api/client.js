const BASE = import.meta.env.VITE_API_URL || "http://localhost:8080/api/v1";
let accessToken = null;

localStorage.removeItem("roommate_access");
localStorage.removeItem("roommate_refresh");

export function saveTokens(data) {
  accessToken = data.accessToken;
  localStorage.setItem("roommate_session", "1");
}

export function clearSession() {
  accessToken = null;
  localStorage.removeItem("roommate_session");
}

async function send(path, { method = "GET", body } = {}) {
  const headers = {};
  if (accessToken && !/^\/auth\/(login|register|refresh|logout|verify-email|resend-verification|forgot-password|reset-password)$/.test(path)) {
    headers.Authorization = `Bearer ${accessToken}`;
  }
  const isForm = body instanceof FormData;
  if (body && !isForm) headers["Content-Type"] = "application/json";

  try {
    return await fetch(BASE + path, {
      method,
      headers,
      credentials: "include",
      body: isForm ? body : body && JSON.stringify(body),
    });
  } catch {
    throw new Error("Cannot reach the server. Is the backend running?");
  }
}

let refreshing = null;

function refreshTokens() {
  refreshing ??= (async () => {
    const run = async () => {
      const res = await send("/auth/refresh", { method: "POST" });
      if (!res.ok) return false;
      saveTokens((await res.json()).data);
      return true;
    };
    return navigator.locks ? navigator.locks.request("roommate-refresh", run) : run();
  })().finally(() => {
    refreshing = null;
  });
  return refreshing;
}

export async function api(path, options) {
  if (!accessToken && !path.startsWith("/auth/") && localStorage.getItem("roommate_session")) {
    await refreshTokens();
  }

  let res = await send(path, options);

  if (res.status === 401 && !path.startsWith("/auth/login")) {
    if (await refreshTokens()) {
      res = await send(path, options);
    } else {
      clearSession();
      window.location.assign("/login");
    }
  }

  const json = await res.json().catch(() => null);
  if (!res.ok) {
    const fieldError = json?.data && Object.values(json.data)[0];
    throw new Error(fieldError || json?.message || `Request failed (${res.status})`);
  }
  return json?.data;
}