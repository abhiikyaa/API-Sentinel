import { createContext, useCallback, useContext, useEffect, useState } from 'react';
import { api } from '../api/client';

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const [loading, setLoading] = useState(true);
  const [offlineError, setOfflineError] = useState(null);

  const refreshSession = useCallback(async () => {
    setLoading(true);
    setOfflineError(null);
    try {
      await api.getCsrf();
      const me = await api.me();
      setUser(me);
    } catch (err) {
      if (err?.offline) {
        setOfflineError(err.message);
      }
      setUser(null);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    refreshSession();
  }, [refreshSession]);

  const login = useCallback(async (email, password) => {
    const profile = await api.login(email, password);
    setUser(profile);
    setOfflineError(null);
    return profile;
  }, []);

  const logout = useCallback(async () => {
    try {
      await api.logout();
    } finally {
      setUser(null);
    }
  }, []);

  const isAdmin = Boolean(user?.roles?.includes('ADMIN'));

  return (
    <AuthContext.Provider value={{ user, isAdmin, loading, offlineError, login, logout, refreshSession }}>
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error('useAuth must be used inside AuthProvider');
  }
  return ctx;
}
