"use client";

import Link from "next/link";
import { useState } from "react";
import { AiPanel } from "@/components/ai-panel";
import { CostChart } from "@/components/cost-chart";
import { Change, ErrorText, Panel, SampleTag } from "@/components/ui";
import { useApi, type Connection, type ConnectionList, type CostLine, type Dashboard, type Insights, type Provider } from "@/lib/api";
import { day, dollars, monthName, PROVIDER_NAMES } from "@/lib/format";

const PERIODS = [7, 30, 90];
const GROUPS = { PROVIDER: "Provider", ACCOUNT: "Account", SERVICE: "Service" };

const labelFor = (label: string) => PROVIDER_NAMES[label as Provider] ?? label;

export default function OverviewPage() {
  const { data, error } = useApi<ConnectionList>("/api/connections");
  if (error) return <ErrorText>{error.message}</ErrorText>;
  if (!data) return null;
  const connected = data.connections.filter((c) => c.lastSyncedAt);
  if (connected.length === 0) {
    return (
      <div className="max-w-lg py-10">
        <h1 className="text-2xl font-semibold tracking-tight">Connect an account to see its costs</h1>
        <p className="mt-2 text-ink-2">
          Use your own AWS account, or add a sample account to look around first. A new account takes a moment to import.
        </p>
        <Link
          href="/accounts"
          className="mt-5 inline-block rounded-md bg-accent px-4 py-2 text-sm font-medium text-accent-ink hover:opacity-90"
        >
          Connect an account
        </Link>
      </div>
    );
  }
  return <Overview connections={connected} />;
}

function Overview({ connections }: { connections: Connection[] }) {
  const [days, setDays] = useState(30);
  const [groupBy, setGroupBy] = useState<keyof typeof GROUPS>("PROVIDER");
  const [provider, setProvider] = useState("");
  const [connectionId, setConnectionId] = useState("");
  const [service, setService] = useState("");

  const params = new URLSearchParams({ days: String(days), groupBy });
  if (provider) params.set("provider", provider);
  if (connectionId) params.set("connectionId", connectionId);
  if (service) params.set("service", service);
  const { data, error, loading } = useApi<Dashboard>(`/api/dashboard?${params}`);
  const { data: insights } = useApi<Insights>("/api/insights");

  const providers = [...new Set(connections.map((c) => c.provider))];
  const accounts = connections.filter((c) => !provider || c.provider === provider);

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center gap-3">
        <h1 className="text-2xl font-semibold tracking-tight">Overview</h1>
        {connections.some((c) => c.demo) && <SampleTag />}
      </div>

      <AiPanel />

      <div className="flex flex-wrap items-end gap-3">
        <Select label="Period" value={days} onChange={(v) => setDays(Number(v))}>
          {PERIODS.map((p) => (
            <option key={p} value={p}>
              Last {p} days
            </option>
          ))}
        </Select>
        <Select
          label="Provider"
          value={provider}
          onChange={(v) => {
            setProvider(v);
            setConnectionId("");
            setService("");
          }}
        >
          <option value="">All providers</option>
          {providers.map((p) => (
            <option key={p} value={p}>
              {PROVIDER_NAMES[p]}
            </option>
          ))}
        </Select>
        <Select
          label="Account"
          value={connectionId}
          onChange={(v) => {
            setConnectionId(v);
            setService("");
          }}
        >
          <option value="">All accounts</option>
          {accounts.map((c) => (
            <option key={c.id} value={c.id}>
              {c.name}
            </option>
          ))}
        </Select>
        <Select label="Service" value={service} onChange={setService}>
          <option value="">All services</option>
          {data?.serviceOptions.map((s) => (
            <option key={s}>{s}</option>
          ))}
        </Select>
      </div>

      {error && <ErrorText>{error.message}</ErrorText>}
      {data && (
        <div className={`space-y-6 transition-opacity ${loading ? "opacity-60" : ""}`} aria-busy={loading}>
          <Panel>
            <dl className="grid gap-x-10 gap-y-5 sm:grid-cols-[1.4fr_1fr_1fr]">
              <div>
                <dt className="text-sm text-ink-2">
                  Cost, {day(data.from)} to {day(data.to)}
                </dt>
                <dd className="mt-1 text-5xl font-semibold tracking-tight">{dollars(data.total)}</dd>
                <dd className="mt-1.5 text-sm text-ink-2">
                  <Change now={data.total} before={data.previousTotal} />
                  {data.previousTotal !== null && ` from ${dollars(data.previousTotal)} in the ${days} days before`}
                </dd>
              </div>
              <div>
                <dt className="text-sm text-ink-2">Expected for {monthName(data.forecast.month)}</dt>
                <dd className="mt-1 text-2xl font-semibold tracking-tight">{dollars(data.forecast.expected)}</dd>
                <dd className="mt-1 text-sm text-ink-2">{dollars(data.forecast.spentSoFar)} so far</dd>
              </div>
              <div>
                <dt className="text-sm text-ink-2">Possible savings, all accounts</dt>
                <dd className="mt-1 text-2xl font-semibold tracking-tight">
                  {insights ? `${dollars(insights.totalMonthlySaving)} a month` : "…"}
                </dd>
                <dd className="mt-1 text-sm">
                  <Link href="/savings" className="font-medium text-accent hover:underline">
                    See how
                  </Link>
                </dd>
              </div>
            </dl>
          </Panel>

          <Panel>
            <div className="mb-4 flex flex-wrap items-center justify-between gap-3">
              <h2 className="font-semibold">Daily cost by {GROUPS[groupBy].toLowerCase()}</h2>
              <div role="group" aria-label="Group the chart by" className="flex rounded-md border border-line p-0.5">
                {Object.entries(GROUPS).map(([key, label]) => (
                  <button
                    key={key}
                    aria-pressed={groupBy === key}
                    onClick={() => setGroupBy(key as keyof typeof GROUPS)}
                    className="rounded px-3 py-1 text-sm text-ink-2 hover:text-ink aria-pressed:bg-accent-wash aria-pressed:font-medium aria-pressed:text-accent"
                  >
                    {label}
                  </button>
                ))}
              </div>
            </div>
            {data.total > 0 ? (
              <CostChart data={data} labelFor={labelFor} />
            ) : (
              <p className="py-16 text-center text-ink-2">No costs match these filters.</p>
            )}
            <p className="mt-3 text-sm text-ink-2">
              The last two days are left out because providers are still adding costs to them. Credits, refunds and tax are not
              included.
            </p>
          </Panel>

          <div className="grid gap-6 lg:grid-cols-[1.7fr_1fr]">
            <CostTable title="Services" lines={data.services} total={data.total} />
            <CostTable title="Accounts" lines={data.accounts} total={data.total} />
          </div>
        </div>
      )}
    </div>
  );
}

function Select({
  label,
  value,
  onChange,
  children,
}: {
  label: string;
  value: string | number;
  onChange: (value: string) => void;
  children: React.ReactNode;
}) {
  return (
    <label className="text-sm text-ink-2">
      {label}
      <select
        value={value}
        onChange={(e) => onChange(e.target.value)}
        className="mt-1 block h-9 max-w-52 rounded-md border border-line bg-surface px-2 text-ink"
      >
        {children}
      </select>
    </label>
  );
}

function CostTable({ title, lines, total }: { title: string; lines: CostLine[]; total: number }) {
  const [showAll, setShowAll] = useState(false);
  const shown = showAll ? lines : lines.slice(0, 8);
  return (
    <Panel className="self-start">
      <h2 className="font-semibold">{title}</h2>
      <table className="mt-2 w-full text-sm">
        <thead className="text-ink-2">
          <tr className="border-b border-line">
            <th className="py-2 text-left font-medium">Name</th>
            <th className="py-2 pl-3 text-right font-medium">Cost</th>
            <th className="py-2 pl-3 text-right font-medium">Change</th>
          </tr>
        </thead>
        <tbody>
          {shown.map((line) => (
            <tr key={line.key} className="border-b border-line last:border-0">
              <td className="py-2">
                {line.label}
                <span className="block text-ink-2">
                  {PROVIDER_NAMES[line.provider]}
                  {total > 0 && `, ${Math.round((line.cost / total) * 100)}% of cost`}
                </span>
              </td>
              <td className="py-2 pl-3 text-right tabular-nums">{dollars(line.cost)}</td>
              <td className="py-2 pl-3 text-right tabular-nums">
                <Change now={line.cost} before={line.previousCost} />
              </td>
            </tr>
          ))}
        </tbody>
      </table>
      {lines.length > 8 && (
        <button className="mt-3 text-sm font-medium text-accent hover:underline" onClick={() => setShowAll(!showAll)}>
          {showAll ? "Show fewer" : `Show all ${lines.length}`}
        </button>
      )}
    </Panel>
  );
}
