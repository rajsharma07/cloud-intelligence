import type { ComponentProps, ReactNode } from "react";

export function Button({
  variant = "secondary",
  className = "",
  ...props
}: ComponentProps<"button"> & { variant?: "primary" | "secondary" | "quiet" }) {
  const styles = {
    primary: "bg-accent px-3.5 text-accent-ink hover:opacity-90",
    secondary: "border border-line bg-surface px-3.5 hover:bg-plane",
    quiet: "text-ink-2 hover:text-ink hover:underline",
  }[variant];
  return (
    <button
      className={`min-h-9 rounded-md text-sm font-medium disabled:cursor-default disabled:opacity-50 ${styles} ${className}`}
      {...props}
    />
  );
}

export function Panel({ children, className = "" }: { children: ReactNode; className?: string }) {
  return <section className={`rounded-lg border border-line bg-surface p-5 ${className}`}>{children}</section>;
}

export function Field({ label, ...props }: ComponentProps<"input"> & { label: string }) {
  return (
    <label className="block text-sm font-medium">
      {label}
      <input
        className="mt-1.5 block h-10 w-full rounded-md border border-line bg-surface px-3 text-[15px] font-normal placeholder:text-ink-2"
        {...props}
      />
    </label>
  );
}

export function ErrorText({ children }: { children: ReactNode }) {
  return (
    <p role="alert" className="text-sm text-bad">
      {children}
    </p>
  );
}

/** Cost going up is shown as bad, with an arrow and words so color is not the only cue. */
export function Change({ now, before }: { now: number; before: number | null }) {
  if (before === null) return <span className="text-ink-2">No earlier data</span>;
  if (before === 0) return <span className="text-ink-2">{now === 0 ? "No change" : "New"}</span>;
  const percent = Math.round(((now - before) / before) * 100);
  if (percent === 0) return <span className="text-ink-2">No change</span>;
  return (
    <span className={`whitespace-nowrap ${percent > 0 ? "text-bad" : "text-good"}`}>
      <span aria-hidden>{percent > 0 ? "↑" : "↓"}</span> {Math.abs(percent)}%
      <span className="sr-only">{percent > 0 ? " more" : " less"} than before</span>
    </span>
  );
}

export function SampleTag() {
  return <span className="rounded bg-warn-wash px-1.5 py-0.5 text-xs font-medium whitespace-nowrap">Sample data</span>;
}
