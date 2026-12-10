import { isAxiosError } from "axios";
import api from "./api";

function message(error: unknown, fallback: string): Error {
  if (isAxiosError(error)) {
    if (!error.response) {
      return new Error("Can't reach the server. Check your connection and try again.");
    }
    const response = error.response.data as { message?: string } | undefined;
    return new Error(response?.message ?? fallback);
  }
  return error instanceof Error ? error : new Error(fallback);
}

export async function requestPasswordReset(email: string): Promise<void> {
  try {
    await api.post("/api/auth/password/forgot", { email: email.trim().toLowerCase() });
  } catch (error) {
    throw message(error, "Couldn't send a reset code.");
  }
}

export async function resetPassword(
  email: string,
  code: string,
  newPassword: string,
): Promise<void> {
  try {
    await api.post("/api/auth/password/reset", {
      email: email.trim().toLowerCase(),
      code: code.trim(),
      newPassword,
    });
  } catch (error) {
    throw message(error, "Couldn't reset your password.");
  }
}
