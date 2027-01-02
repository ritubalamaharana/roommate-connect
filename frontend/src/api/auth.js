import { api, saveTokens, clearSession } from "./client";

export const register = ({ fullName, email, password, role }) =>
  api("/auth/register", { method: "POST", body: { fullName, email, password, role } });

export async function login(email, password) {
  const data = await api("/auth/login", { method: "POST", body: { email, password } });
  saveTokens(data);
  return data.user;
}

export async function logout() {
  clearSession();
  await api("/auth/logout", { method: "POST" }).catch(() => {});
}
