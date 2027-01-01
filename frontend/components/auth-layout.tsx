"use client";

import type { ReactNode } from "react";
import { InfrastructureIllustration } from "./infrastructure-illustration";

export function AuthLayout({
  headline,
  description,
  children,
}: {
  headline: string;
  description: string;
  children: ReactNode;
}) {
  return (
    <div className="auth-page">
      <div className="auth-grid" />

      <div className="auth-container">
        {/* Left branding panel */}
        <div className="auth-brand">
          <div className="auth-brand-inner">
            <div className="auth-logo">
              <svg width="32" height="32" viewBox="0 0 32 32" fill="none" aria-hidden="true">
                <rect width="32" height="32" rx="8" fill="#6366F1" fillOpacity="0.15" />
                <path
                  d="M8 16L13 11L18 16L23 11M8 21L13 16L18 21L23 16"
                  stroke="#6366F1"
                  strokeWidth="2"
                  strokeLinecap="round"
                  strokeLinejoin="round"
                />
              </svg>
              <span className="auth-logo-text">Cloud Intelligence</span>
            </div>

            <h1 className="auth-headline">{headline}</h1>
            <p className="auth-description">{description}</p>

            <div className="auth-illustration">
              <InfrastructureIllustration />
              <p className="auth-vision-caption">Our platform vision — integrations are being added progressively.</p>
            </div>

            <div className="auth-features">
              <Feature icon="cost" text="Understand cloud expenditure" />
              <Feature icon="perf" text="Uncover infrastructure inefficiencies" />
              <Feature icon="k8s" text="Connect cost with performance" />
            </div>

            <p className="auth-tagline">Cost &middot; Performance &middot; Intelligence</p>
          </div>
        </div>

        {/* Right form panel */}
        <div className="auth-form-panel">
          <div className="auth-form-inner">{children}</div>
        </div>
      </div>
    </div>
  );
}

function Feature({ icon, text }: { icon: string; text: string }) {
  const icons: Record<string, ReactNode> = {
    cost: (
      <svg width="16" height="16" viewBox="0 0 16 16" fill="none">
        <path d="M3 12V7h3v5M6.5 12V3h3v9M10 12V5.5h3V12" stroke="#34D399" strokeWidth="1.5" strokeLinecap="round" />
      </svg>
    ),
    perf: (
      <svg width="16" height="16" viewBox="0 0 16 16" fill="none">
        <rect x="2" y="3" width="12" height="10" rx="2" stroke="#818CF8" strokeWidth="1.5" />
        <path d="M5 9l2-3 2 2 3-4" stroke="#818CF8" strokeWidth="1.5" strokeLinecap="round" strokeLinejoin="round" />
      </svg>
    ),
    k8s: (
      <svg width="16" height="16" viewBox="0 0 16 16" fill="none">
        <circle cx="8" cy="8" r="6" stroke="#60A5FA" strokeWidth="1.5" />
        <path d="M5 8h6M8 5v6" stroke="#60A5FA" strokeWidth="1.5" strokeLinecap="round" />
      </svg>
    ),
  };

  return (
    <div className="auth-feature">
      <span className="auth-feature-icon">{icons[icon]}</span>
      <span className="auth-feature-text">{text}</span>
    </div>
  );
}
