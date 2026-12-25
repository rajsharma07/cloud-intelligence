"use client";

import { useState, type FormEvent } from "react";
import { Button, ErrorText, Field } from "@/components/ui";
import { request, type ApiError } from "@/lib/api";

export default function LoginPage() {
  const [mode, setMode] = useState<"login" | "register">("login");
  const [error, setError] = useState<string>();
  const [busy, setBusy] = useState(false);
  const creating = mode === "register";

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    setBusy(true);
    setError(undefined);
    try {
      await request("POST", `/api/auth/${mode}`, {
        email: form.get("email"),
        password: form.get("password"),
      });
      window.location.assign(creating ? "/accounts" : "/");
    } catch (e) {
      setError((e as ApiError).message);
      setBusy(false);
    }
  }

  return (
    <main className="mx-auto flex min-h-dvh max-w-sm flex-col justify-center px-5 py-10">
      <p className="font-semibold tracking-tight text-accent">Cloud Intelligence</p>
      <h1 className="mt-2 text-2xl font-semibold tracking-tight text-balance">
        {creating ? "Create your account" : "Sign in to see your cloud costs"}
      </h1>
      {/* "post" keeps the password out of the URL if the form is sent before the page's scripts load. */}
      <form method="post" onSubmit={submit} className="mt-6 space-y-4">
        <Field label="Email" name="email" type="email" autoComplete="email" required />
        <Field
          label={creating ? "Password (at least 10 characters)" : "Password"}
          name="password"
          type="password"
          autoComplete={creating ? "new-password" : "current-password"}
          minLength={creating ? 10 : undefined}
          required
        />
        {error && <ErrorText>{error}</ErrorText>}
        <Button variant="primary" type="submit" disabled={busy} className="h-10 w-full">
          {creating ? "Create account" : "Sign in"}
        </Button>
      </form>
      <p className="mt-5 text-sm text-ink-2">
        {creating ? "Already have an account?" : "New here?"}{" "}
        <button
          className="font-medium text-accent hover:underline"
          onClick={() => {
            setMode(creating ? "login" : "register");
            setError(undefined);
          }}
        >
          {creating ? "Sign in" : "Create an account"}
        </button>
      </p>
    </main>
  );
}
