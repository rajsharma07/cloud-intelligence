"use client";

import { useEffect, useState, type FormEvent } from "react";
import { Button, ErrorText, Field, Panel, SampleTag } from "@/components/ui";
import { request, useApi, type ApiError, type Connection, type ConnectionList, type Provider } from "@/lib/api";
import { PROVIDER_NAMES, timeAgo } from "@/lib/format";

export default function AccountsPage() {
  const { data, error, reload } = useApi<ConnectionList>("/api/connections");
  const [actionError, setActionError] = useState<string>();
  const [removing, setRemoving] = useState<string>();
  const importing = data?.connections.some((c) => c.status === "SYNCING") ?? false;

  useEffect(() => {
    if (!importing) return;
    const timer = setInterval(reload, 1500);
    return () => clearInterval(timer);
  }, [importing, reload]);

  /** Runs one change, then refreshes the list. Returns false if it failed. */
  async function act(method: string, path: string, body?: unknown) {
    setActionError(undefined);
    try {
      await request(method, path, body);
      return true;
    } catch (e) {
      setActionError((e as ApiError).message);
      return false;
    } finally {
      reload();
    }
  }

  if (!data) return error ? <ErrorText>{error.message}</ErrorText> : null;

  const samples = (Object.keys(PROVIDER_NAMES) as Provider[]).filter(
    (p) => !data.connections.some((c) => c.demo && c.provider === p),
  );

  return (
    <div className="space-y-9">
      <div>
        <h1 className="text-2xl font-semibold tracking-tight">Accounts</h1>
        {actionError && (
          <div className="mt-2">
            <ErrorText>{actionError}</ErrorText>
          </div>
        )}
        {data.connections.length > 0 && (
          <Panel className="mt-4 py-1">
            <ul className="divide-y divide-line">
              {data.connections.map((c) => (
                <li key={c.id} className="py-4">
                  <div className="flex flex-wrap items-center justify-between gap-x-6 gap-y-2">
                    <div className="min-w-0">
                      <p className="flex flex-wrap items-center gap-2 font-medium">
                        {c.name} {c.demo && <SampleTag />}
                      </p>
                      <p className="text-sm text-ink-2">
                        {PROVIDER_NAMES[c.provider]}. <StatusText connection={c} />
                      </p>
                    </div>
                    <div className="flex items-center gap-4">
                      {c.status !== "PENDING" && (
                        <Button disabled={c.status === "SYNCING"} onClick={() => act("POST", `/api/connections/${c.id}/sync`)}>
                          Update now
                        </Button>
                      )}
                      {removing === c.id ? (
                        <>
                          <Button className="text-bad" onClick={() => act("DELETE", `/api/connections/${c.id}`)}>
                            Remove account and its data
                          </Button>
                          <Button variant="quiet" onClick={() => setRemoving(undefined)}>
                            Cancel
                          </Button>
                        </>
                      ) : (
                        <Button variant="quiet" onClick={() => setRemoving(c.id)}>
                          Remove
                        </Button>
                      )}
                    </div>
                  </div>
                  {c.status === "PENDING" && <AwsSetup connection={c} onConnected={reload} />}
                </li>
              ))}
            </ul>
          </Panel>
        )}
      </div>

      <section>
        <h2 className="text-lg font-semibold">Connect an AWS account</h2>
        <p className="mt-1 max-w-[70ch] text-ink-2">
          You create a role in AWS that can only read costs. No keys or passwords are stored here. AWS charges $0.01 for each
          Cost Explorer request, and each update makes at least one.
        </p>
        {data.awsConfigured ? (
          <form
            className="mt-4 flex max-w-lg items-end gap-2"
            onSubmit={async (e: FormEvent<HTMLFormElement>) => {
              e.preventDefault();
              const form = e.currentTarget;
              if (await act("POST", "/api/connections/aws", { name: new FormData(form).get("name") })) form.reset();
            }}
          >
            <div className="flex-1">
              <Field label="Name for this account" name="name" maxLength={80} placeholder="Production" required />
            </div>
            <Button variant="primary" type="submit" className="h-10">
              Start
            </Button>
          </form>
        ) : (
          <p className="mt-3 max-w-[70ch]">
            This server has no AWS identity yet. Set <code>AWS_PRINCIPAL_ARN</code> and restart it to turn on AWS connections.
          </p>
        )}
      </section>

      {samples.length > 0 && (
        <section>
          <h2 className="text-lg font-semibold">Try it with sample data</h2>
          <p className="mt-1 max-w-[70ch] text-ink-2">
            Sample accounts have made-up costs, and you can remove them at any time. Azure and Google Cloud only work with
            sample data for now.
          </p>
          <div className="mt-4 flex flex-wrap gap-2">
            {samples.map((p) => (
              <Button key={p} onClick={() => act("POST", "/api/connections/demo", { provider: p })}>
                Add sample {PROVIDER_NAMES[p]}
              </Button>
            ))}
          </div>
        </section>
      )}
    </div>
  );
}

function StatusText({ connection: c }: { connection: Connection }) {
  switch (c.status) {
    case "PENDING":
      return "Setup is not finished.";
    case "SYNCING":
      return "Importing costs…";
    case "ERROR":
      return <span className="text-bad">{c.lastError}</span>;
    case "ACTIVE":
      return `Updated ${timeAgo(c.lastSyncedAt!)}.`;
  }
}

function AwsSetup({ connection, onConnected }: { connection: Connection; onConnected: () => void }) {
  const [error, setError] = useState<string>();
  const [busy, setBusy] = useState(false);

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const roleArn = String(new FormData(event.currentTarget).get("roleArn")).trim();
    setBusy(true);
    setError(undefined);
    try {
      await request("POST", `/api/connections/${connection.id}/role`, { roleArn });
      onConnected();
    } catch (e) {
      setError((e as ApiError).message);
      setBusy(false);
    }
  }

  return (
    <div className="mt-4 max-w-2xl rounded-md bg-plane p-4">
      <ol className="list-decimal space-y-2 pl-5">
        <li>
          <a href={`/api/connections/${connection.id}/template`} className="font-medium text-accent hover:underline">
            Download the role template
          </a>
          . It was made for this connection only.
        </li>
        <li>
          In the AWS account,{" "}
          <a
            href="https://console.aws.amazon.com/cloudformation/home#/stacks/create"
            target="_blank"
            rel="noreferrer"
            className="font-medium text-accent hover:underline"
          >
            create a CloudFormation stack
          </a>{" "}
          and upload the template.
        </li>
        <li>When the stack is ready, copy RoleArn from its Outputs tab and paste it here.</li>
      </ol>
      <form onSubmit={submit} className="mt-4 flex items-end gap-2">
        <div className="flex-1">
          <Field label="Role ARN" name="roleArn" placeholder="arn:aws:iam::123456789012:role/…" required />
        </div>
        <Button variant="primary" type="submit" disabled={busy} className="h-10">
          {busy ? "Checking…" : "Connect"}
        </Button>
      </form>
      {error && (
        <div className="mt-2">
          <ErrorText>{error}</ErrorText>
        </div>
      )}
    </div>
  );
}
