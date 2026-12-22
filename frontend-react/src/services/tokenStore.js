// The access token lives in memory only, never in localStorage, so a script
// injection cannot read a long-lived credential. The refresh token is an
// HttpOnly cookie set by the identity service and is never visible here.
let accessToken = null;
const listeners = new Set();

export const tokenStore = {
  get: () => accessToken,
  set(token) {
    accessToken = token || null;
    listeners.forEach((fn) => fn(accessToken));
  },
  clear() {
    this.set(null);
  },
  subscribe(fn) {
    listeners.add(fn);
    return () => listeners.delete(fn);
  },
};
