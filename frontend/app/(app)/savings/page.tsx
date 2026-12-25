"use client";

import { ErrorText, Panel } from "@/components/ui";
import { useApi, type Insights } from "@/lib/api";
import { day, dayRange, dollars, PROVIDER_NAMES } from "@/lib/format";

const EFFORT = { LOW: "Quick fix", MEDIUM: "Some work", HIGH: "Bigger project" };

export default function SavingsPage() {
  const { data, error } = useApi<Insights>("/api/insights");
  if (error) return <ErrorText>{error.message}</ErrorText>;
  if (!data) return <p className="text-ink-2">Looking for savings…</p>;

  return (
    <div className="space-y-9">
      <div>
        <h1 className="text-2xl font-semibold tracking-tight">
          {data.totalMonthlySaving > 0
            ? `You could save about ${dollars(data.totalMonthlySaving)} a month`
            : "No savings with a known amount yet"}
        </h1>
        <p className="mt-1.5 max-w-[70ch] text-ink-2">
          Estimates based on your bills from {day(data.from)} to {day(data.to)}. They use list prices, so check them against any
          discounts you already have.
        </p>
      </div>

      <section>
        <h2 className="text-lg font-semibold">Unusual spending</h2>
        {data.anomalies.length === 0 ? (
          <p className="mt-2 text-ink-2">Nothing unusual in the last 14 days.</p>
        ) : (
          <Panel className="mt-3 py-1">
            <ul className="divide-y divide-line">
              {data.anomalies.map((a) => (
                <li key={`${a.account}${a.service}${a.from}`} className="flex flex-wrap justify-between gap-x-8 gap-y-1 py-3.5">
                  <div>
                    <p className="font-medium">{a.service}</p>
                    <p className="text-sm text-ink-2">
                      {a.account}, {dayRange(a.from, a.to)}
                    </p>
                  </div>
                  <div className="sm:text-right">
                    <p className="font-medium text-bad">{dollars(a.extraCost)} more than usual</p>
                    <p className="text-sm text-ink-2">
                      Up to {dollars(a.highestDailyCost)} a day, normally {dollars(a.usualDailyCost)}
                    </p>
                  </div>
                </li>
              ))}
            </ul>
          </Panel>
        )}
      </section>

      <section>
        <h2 className="text-lg font-semibold">Ways to save</h2>
        {data.recommendations.length === 0 && (
          <p className="mt-2 text-ink-2">Nothing found. Commitment savings need 30 days of history.</p>
        )}
        <ul className="mt-3 space-y-3">
          {data.recommendations.map((r) => (
            <li key={`${r.rule}${r.account}${r.region}${r.title}`}>
              <Panel className="grid gap-x-10 gap-y-3 sm:grid-cols-[1fr_11rem]">
                <div>
                  <h3 className="font-semibold">{r.title}</h3>
                  <p className="mt-1 max-w-[70ch]">{r.action}</p>
                  <p className="mt-2 max-w-[70ch] text-sm text-ink-2">{r.calculation}</p>
                </div>
                <div className="text-sm sm:text-right">
                  <p className="text-xl font-semibold tracking-tight">
                    {r.monthlySaving === null ? "Unknown" : dollars(r.monthlySaving)}
                  </p>
                  <p className="text-ink-2">
                    {r.monthlySaving === null ? "saving" : "saved"}, of {dollars(r.monthlyCost)} a month
                  </p>
                  <p className="mt-2">{EFFORT[r.effort]}</p>
                  <p className="text-ink-2">
                    {r.account === `Sample ${PROVIDER_NAMES[r.provider]}`
                      ? r.account
                      : `${r.account} (${PROVIDER_NAMES[r.provider]})`}
                  </p>
                  <p className="text-ink-2">{r.region}</p>
                </div>
              </Panel>
            </li>
          ))}
        </ul>
      </section>
    </div>
  );
}
