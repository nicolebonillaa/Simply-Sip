import React, {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useRef,
  useState,
} from "react";
import * as SecureStore from "expo-secure-store";
import axios, { AxiosError, type InternalAxiosRequestConfig } from "axios";
import Constants from "expo-constants";
import { Platform } from "react-native";
import api from "../services/api";

const TOKEN_KEY = "auth_token";
const REFRESH_KEY = "auth_refresh_token";
const USER_KEY = "auth_user";

export type AuthUser = {
  userId: number;
  name: string;
  email: string;
};

type Status = "loading" | "signedOut" | "signedIn";

type SessionResponse = {
  token: string;
  refreshToken: string;
  userId: number;
  name: string;
  email: string;
};

type RetryConfig = InternalAxiosRequestConfig & {
  _sessionRetried?: boolean;
};

type AuthContextValue = {
  status: Status;
  user: AuthUser | null;
  token: string | null;
  login: (email: string, password: string) => Promise<void>;
  register: (name: string, email: string, password: string) => Promise<void>;
  googleLogin: () => Promise<boolean>;
  signOut: () => Promise<void>;
  updateProfileName: (name: string) => Promise<void>;
};

const AuthContext = createContext<AuthContextValue | null>(null);

export const useAuth = () => {
  const context = useContext(AuthContext);
  if (!context) {
    throw new Error("useAuth must be used inside <AuthProvider>");
  }
  return context;
};

export function AuthProvider({ children }: { children: React.ReactNode }) {
  const [status, setStatus] = useState<Status>("loading");
  const [user, setUser] = useState<AuthUser | null>(null);
  const [token, setToken] = useState<string | null>(null);

  const accessRef = useRef<string | null>(null);
  const refreshRef = useRef<string | null>(null);
  const refreshInFlight = useRef<Promise<string> | null>(null);
  const generation = useRef(0);

  const clearLocalSession = useCallback(async () => {
    generation.current += 1;
    accessRef.current = null;
    refreshRef.current = null;
    setToken(null);
    setUser(null);
    setStatus("signedOut");

    await Promise.all([
      SecureStore.deleteItemAsync(TOKEN_KEY),
      SecureStore.deleteItemAsync(REFRESH_KEY),
      SecureStore.deleteItemAsync(USER_KEY),
    ]);
  }, []);

  const saveSession = useCallback(async (data: SessionResponse) => {
    const nextUser: AuthUser = {
      userId: data.userId,
      name: data.name,
      email: data.email,
    };

    await SecureStore.setItemAsync(REFRESH_KEY, data.refreshToken);
    await SecureStore.setItemAsync(TOKEN_KEY, data.token);
    await SecureStore.setItemAsync(USER_KEY, JSON.stringify(nextUser));

    accessRef.current = data.token;
    refreshRef.current = data.refreshToken;
    setToken(data.token);
    setUser(nextUser);
    setStatus("signedIn");
  }, []);

  const renew = useCallback(async (): Promise<string> => {
    if (refreshInFlight.current) return refreshInFlight.current;

    const oldRefresh = refreshRef.current;
    if (!oldRefresh) throw new Error("No refresh token");

    const startingGeneration = generation.current;

    const work = (async () => {
      const response = await api.post<SessionResponse>("/api/auth/refresh", {
        refreshToken: oldRefresh,
      });

      if (generation.current !== startingGeneration) {
        throw new Error("Session changed during refresh");
      }

      await saveSession(response.data);
      return response.data.token;
    })();

    refreshInFlight.current = work;
    try {
      return await work;
    } finally {
      if (refreshInFlight.current === work) {
        refreshInFlight.current = null;
      }
    }
  }, [saveSession]);

  useEffect(() => {
    let active = true;

    void (async () => {
      try {
        const savedRefresh = await SecureStore.getItemAsync(REFRESH_KEY);
        if (!active) return;

        if (!savedRefresh) {
          await clearLocalSession();
          return;
        }

        refreshRef.current = savedRefresh;
        await renew();
      } catch (error) {
        if (!active) return;

        // Network trouble should not erase a usable saved session.
        if (axios.isAxiosError(error) && !error.response) {
          const [savedToken, savedUser] = await Promise.all([
            SecureStore.getItemAsync(TOKEN_KEY),
            SecureStore.getItemAsync(USER_KEY),
          ]);
          if (!active) return;

          if (savedToken && savedUser) {
            accessRef.current = savedToken;
            setToken(savedToken);
            setUser(JSON.parse(savedUser));
            setStatus("signedIn");
            return;
          }
        }

        await clearLocalSession();
      }
    })();

    return () => {
      active = false;
    };
  }, [clearLocalSession, renew]);

  useEffect(() => {
    const requestId = api.interceptors.request.use(async (config) => {
      if (config.url?.startsWith("/api/auth/")) return config;

      // Existing services supply Authorization. Replace their possibly stale
      // token with the latest access token after a refresh.
      if (config.headers?.get("Authorization")) {
        if (!accessRef.current) {
          throw new Error("You are signed out.");
        }
        config.headers.set("Authorization", `Bearer ${accessRef.current}`);
      }
      return config;
    });

    const responseId = api.interceptors.response.use(
      (response) => response,
      async (error: AxiosError) => {
        const original = error.config as RetryConfig | undefined;

        if (
          error.response?.status !== 401 ||
          !original ||
          original._sessionRetried ||
          original.url?.startsWith("/api/auth/") ||
          !original.headers?.get("Authorization")
        ) {
          return Promise.reject(error);
        }

        original._sessionRetried = true;

        try {
          const newAccess = await renew();
          original.headers.set("Authorization", `Bearer ${newAccess}`);
          return api(original);
        } catch (refreshError) {
          // A rejected refresh token ends the session. An offline error does not.
          if (
            axios.isAxiosError(refreshError) &&
            refreshError.response?.status === 401
          ) {
            await clearLocalSession();
          }
          return Promise.reject(refreshError);
        }
      },
    );

    return () => {
      api.interceptors.request.eject(requestId);
      api.interceptors.response.eject(responseId);
    };
  }, [renew, clearLocalSession]);

  const login = async (email: string, password: string) => {
    try {
      const response = await api.post<SessionResponse>("/api/auth/login", {
        email: email.trim(),
        password,
      });
      generation.current += 1;
      await saveSession(response.data);
    } catch (error) {
      if (axios.isAxiosError(error)) {
        if (error.response) {
          throw new Error(
            (error.response.data as { message?: string })?.message ??
              "Unable to log in.",
          );
        }
        throw new Error(
          "Can't reach the server. Check your connection and try again.",
        );
      }
      throw error;
    }
  };

  const register = async (name: string, email: string, password: string) => {
    try {
      const response = await api.post<SessionResponse>("/api/auth/register", {
        name: name.trim(),
        email: email.trim(),
        password,
      });

      generation.current += 1;
      await saveSession(response.data);
    } catch (error) {
      if (axios.isAxiosError(error)) {
        if (error.response) {
          throw new Error(
            (error.response.data as { message?: string })?.message ??
              "Unable to create account.",
          );
        }

        throw new Error(
          "Can't reach the server. Check your connection and try again.",
        );
      }

      throw error;
    }
  };

  const googleLogin = async (): Promise<boolean> => {
    if (Constants.appOwnership === "expo") {
      throw new Error("Google sign-in needs a development build. It is unavailable in Expo Go.");
    }
    if (Platform.OS === "web") {
      throw new Error("Google sign-in is currently available in the iOS and Android apps.");
    }

    const webClientId = process.env.EXPO_PUBLIC_GOOGLE_WEB_CLIENT_ID;
    const iosClientId = process.env.EXPO_PUBLIC_GOOGLE_IOS_CLIENT_ID;
    if (!webClientId || (Platform.OS === "ios" && !iosClientId)) {
      throw new Error("Google sign-in client IDs are missing from the app configuration.");
    }

    // Import the native module only when requested, so Expo Go can still run
    // the email/password screens.
    const { GoogleSignin, isSuccessResponse } =
      await import("@react-native-google-signin/google-signin");
    GoogleSignin.configure({ webClientId, ...(iosClientId ? { iosClientId } : {}) });
    await GoogleSignin.hasPlayServices({ showPlayServicesUpdateDialog: true });
    const result = await GoogleSignin.signIn();
    if (!isSuccessResponse(result)) return false;
    const idToken = result.data.idToken;
    if (!idToken) {
      throw new Error("Google did not return an ID token. Check the Web client ID.");
    }

    try {
      const response = await api.post<SessionResponse>("/api/auth/google", { idToken });
      generation.current += 1;
      await saveSession(response.data);
      return true;
    } catch (error) {
      if (axios.isAxiosError(error)) {
        if (error.response) {
          throw new Error(
            (error.response.data as { message?: string })?.message ??
              "Google sign-in failed.",
          );
        }
        throw new Error("Can't reach the server. Check your connection and try again.");
      }
      throw error;
    }
  };

  const signOut = async () => {
    const value = refreshRef.current;

    // Clear the phone immediately; the button works even when offline.
    await clearLocalSession();

    if (value) {
      try {
        await api.post("/api/auth/logout", { refreshToken: value });
      } catch {
        // If offline, the server token expires after its configured lifetime.
      }
    }
  };

  const updateProfileName = async (name: string) => {
    if (!user) return;
    const nextUser = { ...user, name };
    await SecureStore.setItemAsync(USER_KEY, JSON.stringify(nextUser));
    setUser(nextUser);
  };

  return (
    <AuthContext.Provider
      value={{ status, user, token, login, register, googleLogin, signOut, updateProfileName }}
    >
      {children}
    </AuthContext.Provider>
  );
}
