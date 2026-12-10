import { isAxiosError } from "axios";
import api from "./api";
import { getCurrentUser } from "./users";
import type { User } from "../types";

export type SignInMethod = "password" | "google";

export interface AccountProfile {
  id: number;
  name: string;
  username: string;
  email: string;
  signInMethod: SignInMethod;
  photoUri: string | null;
}

export interface UpdateAccountInput {
  name: string;
  username: string;
}

const photoUrlFor = (path: string | null | undefined) =>
  path ? `${api.defaults.baseURL}${path}` : null;

const toProfile = (me: User): AccountProfile => ({
  id: me.id,
  name: me.name,
  username: me.username ?? "",
  email: me.email,
  signInMethod: me.signInMethod ?? "password",
  photoUri: photoUrlFor(me.photoUrl),
});

function friendlyError(error: unknown, fallback: string): Error {
  if (isAxiosError(error)) {
    if (error.response) {
      return new Error(error.response.data?.message ?? fallback);
    }
    return new Error("Can't reach the server. Check your connection and try again.");
  }
  return error instanceof Error ? error : new Error(fallback);
}

export async function getAccount(token: string): Promise<AccountProfile> {
  try {
    return toProfile(await getCurrentUser(token));
  } catch (error) {
    throw friendlyError(error, "Couldn't load your account.");
  }
}

export async function updateAccount(
  token: string,
  input: UpdateAccountInput,
): Promise<AccountProfile> {
  try {
    const { data } = await api.put<User>("/api/users/me", input, {
      headers: { Authorization: `Bearer ${token}` },
    });
    return toProfile(data);
  } catch (error) {
    throw friendlyError(error, "Couldn't save your account.");
  }
}

export async function updatePhoto(
  token: string,
  photoUri: string | null,
): Promise<AccountProfile> {
  const headers = { Authorization: `Bearer ${token}` };
  try {
    if (photoUri) {
      const form = new FormData();
      form.append("photo", {
        uri: photoUri,
        name: "photo.jpg",
        type: "image/jpeg",
      } as unknown as Blob);
      const { data } = await api.post<User>("/api/users/me/photo", form, {
        headers: { ...headers, "Content-Type": "multipart/form-data" },
      });
      return toProfile(data);
    }
    const { data } = await api.delete<User>("/api/users/me/photo", { headers });
    return toProfile(data);
  } catch (error) {
    throw friendlyError(error, "Couldn't save your photo.");
  }
}

export async function changePassword(
  token: string,
  currentPassword: string,
  newPassword: string,
): Promise<void> {
  try {
    await api.post("/api/users/me/password", { currentPassword, newPassword }, {
      headers: { Authorization: `Bearer ${token}` },
    });
  } catch (error) {
    throw friendlyError(error, "Couldn't change your password.");
  }
}

export async function deleteAccount(token: string): Promise<void> {
  try {
    await api.delete("/api/users/me", {
      headers: { Authorization: `Bearer ${token}` },
    });
  } catch (error) {
    throw friendlyError(error, "Couldn't delete your account.");
  }
}
