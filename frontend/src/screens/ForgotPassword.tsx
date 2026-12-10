import React, { useState } from "react";
import {
  ActivityIndicator,
  Alert,
  Pressable,
  ScrollView,
  StyleSheet,
  Text,
  TextInput,
  View,
} from "react-native";
import { Feather } from "@expo/vector-icons";
import { useNavigation } from "@react-navigation/native";
import { useTheme, type Theme } from "../theme/ThemeProvider";
import { requestPasswordReset, resetPassword } from "../services/passwordReset";

const EMAIL_PATTERN = /^\S+@\S+\.\S+$/;

export default function ForgotPassword() {
  const navigation = useNavigation();
  const { theme } = useTheme();
  const styles = createStyles(theme);
  const [step, setStep] = useState<"email" | "code">("email");
  const [email, setEmail] = useState("");
  const [code, setCode] = useState("");
  const [password, setPassword] = useState("");
  const [confirmPassword, setConfirmPassword] = useState("");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const sendCode = async () => {
    if (busy) return;
    setError(null);
    if (!EMAIL_PATTERN.test(email.trim())) {
      setError("Enter a valid email address.");
      return;
    }
    setBusy(true);
    try {
      await requestPasswordReset(email);
      setStep("code");
    } catch (caught) {
      setError(caught instanceof Error ? caught.message : "Couldn't send a code.");
    } finally {
      setBusy(false);
    }
  };

  const savePassword = async () => {
    if (busy) return;
    setError(null);
    if (!/^\d{8}$/.test(code.trim())) {
      setError("Enter the 8-digit code from your email.");
    } else if (password.length < 8 || password.length > 100) {
      setError("Use a password between 8 and 100 characters.");
    } else if (password !== confirmPassword) {
      setError("New passwords do not match.");
    } else {
      setBusy(true);
      try {
        await resetPassword(email, code, password);
        Alert.alert("Password updated", "Log in with your new password.", [
          { text: "OK", onPress: () => navigation.goBack() },
        ]);
      } catch (caught) {
        setError(caught instanceof Error ? caught.message : "Couldn't reset your password.");
      } finally {
        setBusy(false);
      }
    }
  };

  return (
    <ScrollView
      style={styles.container}
      contentContainerStyle={styles.content}
      keyboardShouldPersistTaps="handled"
    >
      <Pressable
        onPress={() => navigation.goBack()}
        style={styles.back}
        accessibilityRole="button"
        accessibilityLabel="Back"
      >
        <Feather name="arrow-left" size={24} color={theme.icon} />
      </Pressable>

      <View style={styles.iconCircle}>
        <Feather name={step === "email" ? "mail" : "lock"} size={30} color={theme.icon} />
      </View>
      <Text style={styles.title}>
        {step === "email" ? "Forgot Password?" : "Check Your Email"}
      </Text>
      <Text style={styles.description}>
        {step === "email"
          ? "Enter your email and we'll send a code to reset your password."
          : "If an account exists for this email, a code will arrive shortly. It expires in 10 minutes."}
      </Text>

      {step === "email" ? (
        <>
          <Text style={styles.label}>Email</Text>
          <TextInput
            style={styles.input}
            value={email}
            onChangeText={setEmail}
            placeholder="Enter your email"
            placeholderTextColor={theme.subtext}
            keyboardType="email-address"
            autoCapitalize="none"
            autoCorrect={false}
            accessibilityLabel="Email"
          />
        </>
      ) : (
        <>
          <Text style={styles.emailText}>{email.trim()}</Text>
          <Text style={styles.label}>Reset Code</Text>
          <TextInput
            style={styles.input}
            value={code}
            onChangeText={setCode}
            placeholder="8-digit code"
            placeholderTextColor={theme.subtext}
            keyboardType="number-pad"
            maxLength={8}
            accessibilityLabel="Reset code"
          />
          <Text style={styles.label}>New Password</Text>
          <TextInput
            style={styles.input}
            value={password}
            onChangeText={setPassword}
            placeholder="At least 8 characters"
            placeholderTextColor={theme.subtext}
            secureTextEntry
            autoCapitalize="none"
            autoCorrect={false}
            accessibilityLabel="New password"
          />
          <Text style={styles.label}>Confirm New Password</Text>
          <TextInput
            style={styles.input}
            value={confirmPassword}
            onChangeText={setConfirmPassword}
            placeholder="Enter your new password again"
            placeholderTextColor={theme.subtext}
            secureTextEntry
            autoCapitalize="none"
            autoCorrect={false}
            accessibilityLabel="Confirm new password"
          />
        </>
      )}

      {error && <Text style={styles.error} accessibilityRole="alert">{error}</Text>}
      <Pressable
        style={[styles.button, busy && styles.disabled]}
        onPress={step === "email" ? sendCode : savePassword}
        disabled={busy}
        accessibilityRole="button"
        accessibilityState={{ disabled: busy }}
      >
        {busy
          ? <ActivityIndicator color={theme.buttonText} />
          : <Text style={styles.buttonText}>
              {step === "email" ? "Send Reset Code" : "Update Password"}
            </Text>}
      </Pressable>
      {step === "code" && (
        <Pressable
          style={styles.changeEmail}
          onPress={() => { setStep("email"); setError(null); setCode(""); }}
          accessibilityRole="button"
        >
          <Text style={styles.changeEmailText}>Use another email</Text>
        </Pressable>
      )}
    </ScrollView>
  );
}

const createStyles = (theme: Theme) =>
  StyleSheet.create({
    container: { flex: 1, backgroundColor: theme.background },
    content: { flexGrow: 1, padding: 24, paddingTop: 55 },
    back: { alignSelf: "flex-start", padding: 8, marginLeft: -8, marginBottom: 52 },
    iconCircle: {
      width: 64, height: 64, borderRadius: 32,
      alignItems: "center", justifyContent: "center",
      backgroundColor: theme.chip, marginBottom: 24,
    },
    title: { fontSize: 30, fontWeight: "700", color: theme.text, marginBottom: 10 },
    description: { fontSize: 16, lineHeight: 24, color: theme.subtext, marginBottom: 32 },
    emailText: { fontSize: 16, color: theme.text, marginBottom: 24 },
    label: { fontSize: 16, fontWeight: "600", color: theme.text, marginBottom: 8 },
    input: {
      borderWidth: 1, borderColor: theme.inputBorder, borderRadius: 8,
      paddingHorizontal: 14, paddingVertical: 14, fontSize: 16,
      color: theme.text, marginBottom: 22,
    },
    error: { color: "#D9534F", fontSize: 14, marginBottom: 14 },
    button: {
      backgroundColor: theme.button, paddingVertical: 16,
      borderRadius: 8, alignItems: "center", marginTop: 4,
    },
    disabled: { opacity: 0.6 },
    buttonText: { color: theme.buttonText, fontSize: 17, fontWeight: "600" },
    changeEmail: { padding: 16, alignItems: "center" },
    changeEmailText: { color: theme.button, fontSize: 16, fontWeight: "600" },
  });
