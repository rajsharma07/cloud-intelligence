"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import type { ReactNode } from "react";
import { request, useApi } from "@/lib/api";
import { Button, ErrorText } from "./ui";

const PAGES = [
  { href: "/", label: "Overview" },
  { href: "/savings", label: "Savings" },
  { href: "/accounts", label: "Accounts" },
];

export function Shell({ children }: { children: ReactNode }) {
  const path = usePathname();
  const { data: user, error } = useApi<{ email: string }>("/api/auth/me");

  async function signOut() {
    await request("POST", "/api/auth/logout").catch(() => undefined);
    // A full page load clears everything the last user loaded.
    // eslint-disable-next-line @next/next/no-location-assign-relative-destination
    window.location.assign("/login");
  }

  return (
    <>
      <header className="border-b border-line bg-surface">
        <div className="mx-auto flex max-w-6xl flex-wrap items-center gap-x-8 gap-y-1 px-4 py-2 sm:px-6">
          <span className="font-semibold tracking-tight">Cloud Intelligence</span>
          <nav className="order-last -ml-3 flex w-full gap-1 sm:order-none sm:ml-0 sm:w-auto">
            {PAGES.map((page) => (
              <Link
                key={page.href}
                href={page.href}
                aria-current={path === page.href ? "page" : undefined}
                className="rounded-md px-3 py-1.5 text-sm text-ink-2 hover:text-ink aria-[current=page]:bg-accent-wash aria-[current=page]:font-medium aria-[current=page]:text-accent"
              >
                {page.label}
              </Link>
            ))}
          </nav>
          <div className="ml-auto flex min-w-0 items-center gap-4 text-sm">
            <span className="hidden truncate text-ink-2 md:block">{user?.email}</span>
            <Button variant="quiet" onClick={signOut}>
              Sign out
            </Button>
          </div>
        </div>
      </header>
      <main className="mx-auto max-w-6xl px-4 py-7 sm:px-6">
        {error && <ErrorText>{error.message}</ErrorText>}
        {user && children}
      </main>
    </>
  );
}
