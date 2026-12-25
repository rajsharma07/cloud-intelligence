import type { Provider } from "./api";

export const PROVIDER_NAMES: Record<Provider, string> = {
  AWS: "AWS",
  AZURE: "Azure",
  GCP: "Google Cloud",
};

const whole = new Intl.NumberFormat("en-US", { style: "currency", currency: "USD", maximumFractionDigits: 0 });
const exact = new Intl.NumberFormat("en-US", { style: "currency", currency: "USD" });

/** Whole dollars, or cents for small amounts. */
export function dollars(value: number) {
  return (Math.abs(value) >= 100 || value === 0 ? whole : exact).format(value);
}

/** Dates arrive as plain days, so they are shown in UTC to avoid shifting by one. */
export function day(date: string) {
  return new Date(`${date}T00:00:00Z`).toLocaleDateString("en-US", {
    month: "short",
    day: "numeric",
    timeZone: "UTC",
  });
}

export function monthName(month: string) {
  return new Date(`${month}-01T00:00:00Z`).toLocaleDateString("en-US", { month: "long", timeZone: "UTC" });
}

export function dayRange(from: string, to: string) {
  return from === to ? day(from) : `${day(from)} to ${day(to)}`;
}

export function timeAgo(instant: string) {
  const minutes = Math.round((Date.now() - new Date(instant).getTime()) / 60_000);
  if (minutes < 1) return "just now";
  if (minutes < 60) return `${minutes} min ago`;
  const hours = Math.round(minutes / 60);
  return hours < 48 ? `${hours} h ago` : `${Math.round(hours / 24)} days ago`;
}
