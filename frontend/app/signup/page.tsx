"use client";

import { useState, type FormEvent } from "react";
import { AuthLayout } from "@/components/auth-layout";
import { request, type ApiError } from "@/lib/api";
import Link from "next/link";

export default function SignupPage() {
  const [error, setError] = useState<string>();
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
  const [busy, setBusy] = useState(false);
  const [showPassword, setShowPassword] = useState(false);
  const [showConfirm, setShowConfirm] = useState(false);
  const [password, setPassword] = useState("");
  const [confirmPassword, setConfirmPassword] = useState("");

  const hasMinLength = password.length >= 10;

  function validateFields(form: FormData): boolean {
    const errors: Record<string, string> = {};
    const email = (form.get("email") as string).trim();
    const pw = form.get("password") as string;
    const confirm = form.get("confirmPassword") as string;

    if (!email) errors.email = "Enter an email address.";
    if (!pw) {
      errors.password = "Enter a password.";
    } else if (pw.length < 10) {
      errors.password = "Use a password of at least 10 characters.";
    }
    if (!confirm) {
      errors.confirmPassword = "Confirm your password.";
    } else if (pw !== confirm) {
      errors.confirmPassword = "Passwords do not match.";
    }

    setFieldErrors(errors);
    return Object.keys(errors).length === 0;
  }

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = new FormData(event.currentTarget);

    if (!validateFields(form)) return;

    const email = (form.get("email") as string).trim();
    const pw = form.get("password") as string;

    setBusy(true);
    setError(undefined);
    try {
      await request("POST", "/api/auth/register", { email, password: pw });
      window.location.assign("/accounts");
    } catch (e) {
      setError((e as ApiError).message);
      setBusy(false);
    }
  }

  return (
    <AuthLayout
      headline="Every resource. Every insight."
      description="A unified view of infrastructure cost and performance."
    >
      <h2 className="auth-form-title">Create your account</h2>
      <p className="auth-form-subtitle">Get started with Cloud Intelligence.</p>

      <form method="post" onSubmit={submit} className="auth-form">
        <div className="auth-field">
          <label htmlFor="signup-email" className="auth-label">
            Work email
          </label>
          <input
            id="signup-email"
            name="email"
            type="email"
            autoComplete="email"
            required
            placeholder="you@company.com"
            className={`auth-input ${fieldErrors.email ? "auth-input-error" : ""}`}
          />
          {fieldErrors.email && <span className="auth-field-error">{fieldErrors.email}</span>}
        </div>

        <div className="auth-field">
          <label htmlFor="signup-password" className="auth-label">
            Password
          </label>
          <div className="auth-password-wrapper">
            <input
              id="signup-password"
              name="password"
              type={showPassword ? "text" : "password"}
              autoComplete="new-password"
              required
              minLength={10}
              placeholder="At least 10 characters"
              className={`auth-input auth-input-password ${fieldErrors.password ? "auth-input-error" : ""}`}
              value={password}
              onChange={(e) => {
                setPassword(e.target.value);
                setFieldErrors((prev) => {
                  const next = { ...prev };
                  delete next.password;
                  return next;
                });
              }}
            />
            <button
              type="button"
              className="auth-password-toggle"
              onClick={() => setShowPassword(!showPassword)}
              aria-label={showPassword ? "Hide password" : "Show password"}
            >
              {showPassword ? <EyeOffIcon /> : <EyeIcon />}
            </button>
          </div>
          {fieldErrors.password && <span className="auth-field-error">{fieldErrors.password}</span>}
          {password.length > 0 && !fieldErrors.password && (
            <div className="auth-password-strength">
              <div className={`auth-strength-bar ${hasMinLength ? "auth-strength-good" : "auth-strength-weak"}`} />
              <span className="auth-strength-text">
                {hasMinLength ? "Meets requirements" : `${10 - password.length} more character${10 - password.length === 1 ? "" : "s"} needed`}
              </span>
            </div>
          )}
        </div>

        <div className="auth-field">
          <label htmlFor="signup-confirm" className="auth-label">
            Confirm password
          </label>
          <div className="auth-password-wrapper">
            <input
              id="signup-confirm"
              name="confirmPassword"
              type={showConfirm ? "text" : "password"}
              autoComplete="new-password"
              required
              placeholder="Re-enter your password"
              className={`auth-input auth-input-password ${fieldErrors.confirmPassword ? "auth-input-error" : ""}`}
              value={confirmPassword}
              onChange={(e) => {
                setConfirmPassword(e.target.value);
                setFieldErrors((prev) => {
                  const next = { ...prev };
                  delete next.confirmPassword;
                  return next;
                });
              }}
            />
            <button
              type="button"
              className="auth-password-toggle"
              onClick={() => setShowConfirm(!showConfirm)}
              aria-label={showConfirm ? "Hide password" : "Show password"}
            >
              {showConfirm ? <EyeOffIcon /> : <EyeIcon />}
            </button>
          </div>
          {fieldErrors.confirmPassword && <span className="auth-field-error">{fieldErrors.confirmPassword}</span>}
          {confirmPassword.length > 0 && !fieldErrors.confirmPassword && password === confirmPassword && (
            <span className="auth-field-success">Passwords match</span>
          )}
        </div>

        {error && (
          <p role="alert" className="auth-error">
            {error}
          </p>
        )}

        <button type="submit" disabled={busy} className="auth-submit">
          {busy ? <span className="auth-spinner" /> : "Create account"}
        </button>
      </form>

      <p className="auth-switch">
        Already registered?{" "}
        <Link href="/login" className="auth-switch-link">
          Sign in
        </Link>
      </p>
    </AuthLayout>
  );
}

function EyeIcon() {
  return (
    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
      <path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z" />
      <circle cx="12" cy="12" r="3" />
    </svg>
  );
}

function EyeOffIcon() {
  return (
    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
      <path d="M17.94 17.94A10.07 10.07 0 0112 20c-7 0-11-8-11-8a18.45 18.45 0 015.06-5.94M9.9 4.24A9.12 9.12 0 0112 4c7 0 11 8 11 8a18.5 18.5 0 01-2.16 3.19m-6.72-1.07a3 3 0 11-4.24-4.24" />
      <line x1="1" y1="1" x2="23" y2="23" />
    </svg>
  );
}
