import { createContext, useCallback, useEffect, useMemo, useState } from "react";
import { authService } from "../services/authService";
import { refreshAccessToken, setSessionExpiredHandler } from "../services/apiClient";
import { tokenStore } from "../services/tokenStore";
import { hasAnyRole, ROLES } from "../config/roles";
import { toApiError } from "../utils/errors";

export const AuthContext = createContext(null);

// Dev-only sign-in without a backend. Vite replaces import.meta.env at build
// time, so production builds without the flag drop this branch.
export const MOCK_AUTH_ENABLED = import.meta.env.DEV && import.meta.env.VITE_AUTH_MOCK === "true";

function mockUser(role) {
  return {
    userId: "USR-DEV",
    username: "dev.user",
    displayName: "Dev User",
    roles: [role in ROLES ? role : ROLES.AML_ANALYST],
    mfaEnabled: false,
  };
}

/**
 * status: "loading" while the session is restored, then "authenticated",
 * "mfa_required" (password accepted, second factor pending) or "anonymous".
 */
export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const [status, setStatus] = useState("loading");
  const [mfaChallenge, setMfaChallenge] = useState(null);
  const [sessionNotice, setSessionNotice] = useState(null);

  const resetToAnonymous = useCallback((notice = null) => {
    tokenStore.clear();
    setUser(null);
    setMfaChallenge(null);
    setStatus("anonymous");
    setSessionNotice(notice);
  }, []);

  // Restore the session on load: the HttpOnly refresh cookie (if any) buys a
  // new access token, then /auth/me returns the profile and roles.
  useEffect(() => {
    let active = true;
    setSessionExpiredHandler(() => resetToAnonymous("expired"));
    if (MOCK_AUTH_ENABLED) {
      setStatus("anonymous");
      return () => {
        active = false;
      };
    }
    refreshAccessToken()
      .then(() => authService.me())
      .then((res) => {
        if (!active) return;
        setUser(res.data);
        setStatus("authenticated");
      })
      .catch(() => {
        if (active) {
          tokenStore.clear();
          setStatus("anonymous");
        }
      });
    return () => {
      active = false;
      setSessionExpiredHandler(null);
    };
  }, [resetToAnonymous]);

  const completeLogin = useCallback(async (data) => {
    tokenStore.set(data.accessToken);
    const profile = data.user ?? (await authService.me()).data;
    setUser(profile);
    setMfaChallenge(null);
    setSessionNotice(null);
    setStatus("authenticated");
    return profile;
  }, []);

  const login = useCallback(
    async ({ username, password, mockRole }) => {
      if (MOCK_AUTH_ENABLED) {
        const profile = mockUser(mockRole);
        tokenStore.set("dev-mock-token");
        setUser(profile);
        setStatus("authenticated");
        setSessionNotice(null);
        return { status: "authenticated", user: profile };
      }
      try {
        const res = await authService.login({ username, password });
        if (res.data?.mfaRequired) {
          setMfaChallenge({ challengeId: res.data.challengeId, methods: res.data.methods ?? ["TOTP"] });
          setStatus("mfa_required");
          return { status: "mfa_required" };
        }
        const profile = await completeLogin(res.data);
        return { status: "authenticated", user: profile };
      } catch (error) {
        throw toApiError(error);
      }
    },
    [completeLogin],
  );

  const verifyMfa = useCallback(
    async (code) => {
      if (!mfaChallenge) throw toApiError(new Error("No MFA challenge"));
      try {
        const res = await authService.verifyMfa({ challengeId: mfaChallenge.challengeId, code });
        const profile = await completeLogin(res.data);
        return { status: "authenticated", user: profile };
      } catch (error) {
        throw toApiError(error);
      }
    },
    [mfaChallenge, completeLogin],
  );

  const logout = useCallback(async () => {
    try {
      if (!MOCK_AUTH_ENABLED) await authService.logout();
    } catch {
      // Clear the local session even if the server call fails.
    } finally {
      resetToAnonymous("signed_out");
    }
  }, [resetToAnonymous]);

  const value = useMemo(
    () => ({
      user,
      status,
      isAuthenticated: status === "authenticated",
      mfaChallenge,
      sessionNotice,
      login,
      verifyMfa,
      logout,
      cancelMfa: () => resetToAnonymous(),
      hasAnyRole: (roles) => hasAnyRole(user, roles),
    }),
    [user, status, mfaChallenge, sessionNotice, login, verifyMfa, logout, resetToAnonymous],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}
