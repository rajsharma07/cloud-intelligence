"use client";

import { BarChart } from "echarts/charts";
import { GridComponent, TooltipComponent } from "echarts/components";
import { init, use as register } from "echarts/core";
import { SVGRenderer } from "echarts/renderers";
import { useEffect, useMemo, useRef, useState } from "react";
import type { Dashboard } from "@/lib/api";
import { day, dollars } from "@/lib/format";
import { Button } from "./ui";

register([BarChart, GridComponent, TooltipComponent, SVGRenderer]);

const PROVIDER_COLORS: Record<string, string> = {
  AZURE: "--series-1",
  AWS: "--series-2",
  GCP: "--series-3",
  other: "--series-other",
};
const SLOTS = ["--series-1", "--series-2", "--series-3", "--series-4", "--series-5"];

type Colors = Record<string, string>;

/** Keeps the color of every series that stays on screen, and gives new ones a free color. */
function assignColors(keys: string[], previous: Colors): Colors {
  const colors: Colors = {};
  for (const key of keys) {
    const known = PROVIDER_COLORS[key] ?? previous[key];
    if (known) colors[key] = known;
  }
  for (const key of keys) {
    if (!colors[key]) {
      const used = Object.values(colors);
      colors[key] = SLOTS.find((slot) => !used.includes(slot)) ?? "--series-other";
    }
  }
  return colors;
}

function escapeHtml(text: string) {
  return text.replace(/[&<>"']/g, (c) => `&#${c.charCodeAt(0)};`);
}

export function CostChart({ data, labelFor }: { data: Dashboard; labelFor: (label: string) => string }) {
  const [asTable, setAsTable] = useState(false);
  const [colors, setColors] = useState<Colors>({});
  const keys = data.series.map((s) => s.key);
  if (keys.some((key) => !colors[key])) {
    setColors(assignColors(keys, colors));
  }

  return (
    <div>
      <div className="flex flex-wrap items-center justify-between gap-x-6 gap-y-2">
        <ul className="flex flex-wrap gap-x-5 gap-y-1 text-sm text-ink-2">
          {data.series.map((s) => (
            <li key={s.key} className="flex items-center gap-2">
              <span className="size-2.5 rounded-xs" style={{ background: `var(${colors[s.key]})` }} />
              {labelFor(s.label)}
            </li>
          ))}
        </ul>
        <Button variant="quiet" onClick={() => setAsTable(!asTable)}>
          {asTable ? "Show chart" : "Show table"}
        </Button>
      </div>
      {asTable ? <Table data={data} labelFor={labelFor} /> : <Bars data={data} colors={colors} labelFor={labelFor} />}
    </div>
  );
}

function Bars({ data, colors, labelFor }: { data: Dashboard; colors: Colors; labelFor: (label: string) => string }) {
  const element = useRef<HTMLDivElement>(null);
  const [dark, setDark] = useState(false);

  useEffect(() => {
    const query = window.matchMedia("(prefers-color-scheme: dark)");
    const update = () => setDark(query.matches);
    update();
    query.addEventListener("change", update);
    return () => query.removeEventListener("change", update);
  }, []);

  useEffect(() => {
    const node = element.current!;
    const chart = init(node, null, { renderer: "svg" });
    const observer = new ResizeObserver(() => chart.resize());
    observer.observe(node);

    const css = getComputedStyle(document.documentElement);
    const color = (name: string) => css.getPropertyValue(name).trim();
    const text = { color: color("--ink-2"), fontFamily: "inherit", fontSize: 12 };

    chart.setOption({
      animation: false,
      grid: { left: 10, right: 4, top: 14, bottom: 6, outerBoundsMode: "same", outerBoundsContain: "axisLabel" },
      tooltip: {
        trigger: "axis",
        axisPointer: { type: "shadow", shadowStyle: { color: color("--ink"), opacity: 0.06 } },
        backgroundColor: color("--surface"),
        borderColor: color("--line"),
        textStyle: { color: color("--ink"), fontFamily: "inherit", fontSize: 13 },
        formatter: (items: { dataIndex: number }[]) => {
          const index = items[0].dataIndex;
          const total = data.series.reduce((sum, s) => sum + s.values[index], 0);
          const row = (mark: string, name: string, value: number) =>
            `<div style="display:flex;gap:20px;justify-content:space-between"><span>${mark}${escapeHtml(name)}</span><b style="font-weight:600;font-variant-numeric:tabular-nums">${dollars(value)}</b></div>`;
          return (
            row("", day(data.dates[index]), total) +
            data.series
              .map((s) =>
                row(
                  `<i style="display:inline-block;width:9px;height:9px;border-radius:2px;margin-right:8px;background:${color(colors[s.key])}"></i>`,
                  labelFor(s.label),
                  s.values[index],
                ),
              )
              .join("")
          );
        },
      },
      xAxis: {
        type: "category",
        data: data.dates.map(day),
        axisTick: { show: false },
        axisLine: { lineStyle: { color: color("--axis") } },
        axisLabel: { ...text, hideOverlap: true },
      },
      yAxis: {
        type: "value",
        splitNumber: 4,
        axisLabel: { ...text, formatter: (value: number) => dollars(value) },
        splitLine: { lineStyle: { color: color("--line") } },
      },
      series: data.series.map((s, index) => ({
        type: "bar",
        stack: "cost",
        name: s.label,
        data: s.values,
        barMaxWidth: 24,
        barCategoryGap: "25%",
        itemStyle: {
          color: color(colors[s.key]),
          borderColor: color("--surface"),
          borderWidth: data.dates.length > 60 ? 0.5 : 1,
          borderRadius: index === data.series.length - 1 ? [4, 4, 0, 0] : 0,
        },
      })),
    });

    return () => {
      observer.disconnect();
      chart.dispose();
    };
  }, [data, colors, dark, labelFor]);

  return (
    <div
      ref={element}
      role="img"
      aria-label={`Daily cost from ${day(data.from)} to ${day(data.to)}. Use Show table for the values.`}
      className="mt-3 h-72 w-full"
    />
  );
}

function Table({ data, labelFor }: { data: Dashboard; labelFor: (label: string) => string }) {
  const rows = useMemo(() => data.dates.map((date, i) => ({ date, values: data.series.map((s) => s.values[i]) })), [data]);
  return (
    <div className="mt-3 h-72 overflow-auto">
      <table className="w-full text-right text-sm tabular-nums">
        <thead className="sticky top-0 bg-surface text-ink-2">
          <tr className="border-b border-line">
            <th className="py-2 text-left font-medium">Day</th>
            {data.series.map((s) => (
              <th key={s.key} className="py-2 pl-4 font-medium">
                {labelFor(s.label)}
              </th>
            ))}
            <th className="py-2 pl-4 font-medium">Total</th>
          </tr>
        </thead>
        <tbody>
          {rows.toReversed().map((row) => (
            <tr key={row.date} className="border-b border-line">
              <td className="py-1.5 text-left whitespace-nowrap">{day(row.date)}</td>
              {row.values.map((value, i) => (
                <td key={data.series[i].key} className="py-1.5 pl-4">
                  {dollars(value)}
                </td>
              ))}
              <td className="py-1.5 pl-4 font-medium">{dollars(row.values.reduce((a, b) => a + b, 0))}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}
