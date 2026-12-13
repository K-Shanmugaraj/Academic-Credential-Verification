import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useState,
  type ReactNode,
} from 'react';
import {
  clearStoredAccessToken,
  fetchCurrentUser,
  getStoredAccessToken,
  loginUser,
  registerUser,
  setStoredAccessToken,
  setUnauthorizedHandler,
} from '../services/api';
import type {
  LoginPayload,
  RegisterPayload,
  Role,
  UserProfile,
} from '../types/auth';

interface AuthContextValue {
  user: UserProfile | null;
  isAuthenticated: boolean;
  isLoading: boolean;
  sessionNotice: string | null;
  clearSessionNotice: () => void;
  login: (payload: LoginPayload) => Promise<UserProfile>;
  register: (payload: RegisterPayload) => Promise<UserProfile>;
  logout: () => void;
}

const AuthContext = createContext<AuthContextValue | undefined>(undefined);

export function getDashboardPathForRole(role: Role): string {
  switch (role) {
    case 'ADMIN':
      return '/admin/dashboard';
    case 'INSTITUTION':
      return '/institution/dashboard';
    case 'STUDENT':
      return '/student/dashboard';
    case 'VERIFIER':
      return '/verifier/dashboard';
  }
}

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<UserProfile | null>(null);
  const [isLoading, setIsLoading] = useState<boolean>(true);
  const [sessionNotice, setSessionNotice] = useState<string | null>(null);

  const handleExpiredSession = useCallback(() => {
    clearStoredAccessToken();
    setUser(null);
    setSessionNotice('Your session has expired or is no longer valid. Please sign in again.');
  }, []);

  useEffect(() => {
    setUnauthorizedHandler(handleExpiredSession);
    return () => setUnauthorizedHandler(null);
  }, [handleExpiredSession]);

  useEffect(() => {
    let active = true;

    async function hydrateSession() {
      const token = getStoredAccessToken();
      if (!token) {
        if (active) {
          setIsLoading(false);
        }
        return;
      }

      try {
        const currentUser = await fetchCurrentUser();
        if (active) {
          setUser(currentUser);
        }
      } catch {
        clearStoredAccessToken();
        if (active) {
          setUser(null);
        }
      } finally {
        if (active) {
          setIsLoading(false);
        }
      }
    }

    void hydrateSession();
    return () => {
      active = false;
    };
  }, []);

  const login = useCallback(async (payload: LoginPayload): Promise<UserProfile> => {
    const auth = await loginUser(payload);
    setStoredAccessToken(auth.accessToken);
    setUser(auth.user);
    setSessionNotice(null);
    return auth.user;
  }, []);

  const register = useCallback(async (payload: RegisterPayload): Promise<UserProfile> => {
    const auth = await registerUser(payload);
    setStoredAccessToken(auth.accessToken);
    setUser(auth.user);
    setSessionNotice(null);
    return auth.user;
  }, []);

  const logout = useCallback(() => {
    clearStoredAccessToken();
    setUser(null);
    setSessionNotice(null);
  }, []);

  const clearSessionNotice = useCallback(() => {
    setSessionNotice(null);
  }, []);

  const value = useMemo<AuthContextValue>(
    () => ({
      user,
      isAuthenticated: user !== null,
      isLoading,
      sessionNotice,
      clearSessionNotice,
      login,
      register,
      logout,
    }),
    [user, isLoading, sessionNotice, clearSessionNotice, login, register, logout]
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthContextValue {
  const context = useContext(AuthContext);
  if (!context) {
    throw new Error('useAuth must be used within an AuthProvider');
  }
  return context;
}
