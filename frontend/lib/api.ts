"use client";

import { useCallback, useEffect, useState } from "react";

export type Provider = "AWS" | "AZURE" | "GCP";

export type Connection = {
  id: string;
  provider: Provider;
  name: string;
  demo: boolean;
  status: "PENDING" | "SYNCING" | "ACTIVE" | "ERROR";
  roleArn: string | null;
  lastSyncedAt: string | null;
  lastError: string | null;
};

export type ConnectionList = { awsConfigured: boolean; connections: Connection[] };

export type CostLine = {
  key: string;
  label: string;
  provider: Provider;
  cost: number;
  previousCost: number | null;
};

export type Dashboard = {
  from: string;
  to: string;
  total: number;
  previousTotal: number | null;
  forecast: { month: string; spentSoFar: number; expected: number };
  dates: string[];
  series: { key: string; label: string; values: number[] }[];
  services: CostLine[];
  accounts: CostLine[];
  serviceOptions: string[];
};

export type Insights = {
  from: string;
  to: string;
  totalMonthlySaving: number;
  recommendations: {
    rule: string;
    title: string;
    action: string;
    account: string;
    provider: Provider;
    region: string;
    monthlyCost: number;
    monthlySaving: number | null;
    calculation: string;
    effort: "LOW" | "MEDIUM" | "HIGH";
  }[];
  anomalies: {
    account: string;
    provider: Provider;
    service: string;
    from: string;
    to: string;
    usualDailyCost: number;
    highestDailyCost: number;
    extraCost: number;
  }[];
};

export type Summary = {
  aiConfigured: boolean;
  writtenByAi: boolean;
  headline: string;
  points: string[];
};

export class ApiError extends Error {
  constructor(
    readonly status: number,
    message: string,
  ) {
    super(message);
  }
}

function csrfCookie() {
  return document.cookie.match(/(?:^|; )XSRF-TOKEN=([^;]+)/)?.[1];
}

export async function request<T>(method: string, path: string, body?: unknown): Promise<T> {
  const headers: Record<string, string> = {};
  if (method !== "GET") {
    if (!csrfCookie()) await fetch("/api/auth/csrf");
    headers["X-XSRF-TOKEN"] = decodeURIComponent(csrfCookie() ?? "");
  }
  if (body !== undefined) headers["Content-Type"] = "application/json";

  let response: Response;
  try {
    response = await fetch(path, { method, headers, body: body === undefined ? undefined : JSON.stringify(body) });
  } catch {
    throw new ApiError(0, "Can't reach the server. Check your connection and try again.");
  }
  if (!response.ok) {
    const problem = await response.json().catch(() => null);
    throw new ApiError(response.status, problem?.detail ?? "Something went wrong. Try again.");
  }
  const text = await response.text();
  return (text ? JSON.parse(text) : undefined) as T;
}

/** Loads a GET endpoint. The previous result stays available while a new path loads. */
export function useApi<T>(path: string) {
  const [version, setVersion] = useState(0);
  const [state, setState] = useState<{ key: string; data?: T; error?: ApiError }>({ key: "" });
  const key = `${path}#${version}`;

  useEffect(() => {
    let current = true;
    request<T>("GET", path).then(
      (data) => current && setState({ key, data }),
      (error: ApiError) => {
        if (!current) return;
        // eslint-disable-next-line @next/next/no-location-assign-relative-destination -- clears loaded data
        if (error.status === 401) window.location.assign("/login");
        else setState((old) => ({ key, data: old.data, error }));
      },
    );
    return () => {
      current = false;
    };
  }, [path, key]);

  const reload = useCallback(() => setVersion((v) => v + 1), []);
  return { data: state.data, error: state.error, loading: state.key !== key, reload };
}
