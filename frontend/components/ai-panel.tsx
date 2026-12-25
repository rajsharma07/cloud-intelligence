"use client";

import { useState, type FormEvent } from "react";
import { request, useApi, type ApiError, type Summary } from "@/lib/api";
import { Button, ErrorText, Panel } from "./ui";

export function AiPanel() {
  const { data: summary, error } = useApi<Summary>("/api/ai/summary");
  const [question, setQuestion] = useState("");
  const [reply, setReply] = useState<{ question: string; answer?: string; error?: string }>();
  const busy = reply !== undefined && !reply.answer && !reply.error;

  async function ask(event: FormEvent) {
    event.preventDefault();
    const asked = question.trim();
    if (!asked) return;
    setReply({ question: asked });
    setQuestion("");
    try {
      const { answer } = await request<{ answer: string }>("POST", "/api/ai/ask", { question: asked });
      setReply({ question: asked, answer });
    } catch (e) {
      setReply({ question: asked, error: (e as ApiError).message });
    }
  }

  return (
    <Panel>
      {error && <ErrorText>{error.message}</ErrorText>}
      {!summary && !error && <p className="text-ink-2">Reading your costs…</p>}
      {summary && (
        <>
          <h2 className="max-w-[60ch] text-lg font-semibold tracking-tight text-pretty">{summary.headline}</h2>
          <ul className="mt-2 max-w-[75ch] list-disc space-y-1 pl-5">
            {summary.points.map((point) => (
              <li key={point}>{point}</li>
            ))}
          </ul>
          <p className="mt-3 text-sm text-ink-2">
            {summary.writtenByAi
              ? "Written by Claude from the figures on this page. All accounts, last 30 days."
              : "Written by fixed rules, not AI. All accounts, last 30 days."}
          </p>
          {summary.aiConfigured ? (
            <form onSubmit={ask} className="mt-4 flex gap-2 border-t border-line pt-4">
              <input
                value={question}
                onChange={(e) => setQuestion(e.target.value)}
                maxLength={500}
                aria-label="Ask about your costs"
                placeholder="Ask about your costs, such as: what should I fix first?"
                className="h-10 min-w-0 flex-1 rounded-md border border-line bg-surface px-3 placeholder:text-ink-2"
              />
              <Button variant="primary" type="submit" disabled={busy || !question.trim()} className="h-10">
                Ask
              </Button>
            </form>
          ) : (
            <p className="mt-4 border-t border-line pt-4 text-sm text-ink-2">
              To get AI explanations and ask questions, set <code>ANTHROPIC_API_KEY</code> on the server.
            </p>
          )}
          {reply && (
            <div className="mt-4 max-w-[75ch]" aria-live="polite">
              <p className="font-medium">{reply.question}</p>
              {busy && <p className="mt-1 text-ink-2">Thinking…</p>}
              {reply.answer && <p className="mt-1 whitespace-pre-line">{reply.answer}</p>}
              {reply.error && <ErrorText>{reply.error}</ErrorText>}
            </div>
          )}
        </>
      )}
    </Panel>
  );
}
