# Cloud Intelligence

Connect cloud accounts, see what they cost in one dashboard, and get explained ways to spend less.

## Run it

You need Docker.

```sh
docker compose up --build
```

Open http://localhost:3000, create an account and add the sample accounts. No cloud account or API key is needed for this.

## Turn on AI

Copy `.env.example` to `.env`, set `ANTHROPIC_API_KEY`, and run `docker compose up` again. Without a key, the app writes a
short summary with fixed rules and says so.

Claude receives costs, service names, the names you gave your accounts, and the savings found. It never receives cloud
account IDs, role ARNs or email addresses. All figures are calculated by the app, and Claude only explains them. Each
workspace can make 50 AI requests a day (`AI_DAILY_REQUEST_LIMIT`). The default model, `claude-opus-5-6`, needs an
Anthropic organization with 30-day data retention. Set `AI_MODEL` to use another one.

## Connect a real AWS account

The server needs its own AWS identity, which customers' roles then trust.

1. Create an IAM user or role for the server that is allowed to call `sts:AssumeRole`.
2. In `.env`, set `AWS_PRINCIPAL_ARN` to its ARN and add its credentials. On AWS, use a role attached to the server instead of keys.
3. In the app, open Accounts, start an AWS connection and follow the three steps shown.

The customer's role can only call `ce:GetCostAndUsage`. The app checks that the role demands this connection's own external
ID, and refuses roles that don't. AWS charges $0.01 per Cost Explorer request. Cost Explorer must be turned on in the account.

## Develop

Needs Java 25, Node.js 22 and Docker.

```sh
docker compose up -d db
cd backend && ./gradlew bootRun      # http://localhost:8080
cd frontend && npm install && npm run dev   # http://localhost:3000
cd backend && ./gradlew test         # starts its own PostgreSQL in Docker
```

## How it works

| Part | Where | What it does |
|---|---|---|
| Accounts | `backend/.../connection` | Stores connections, checks AWS roles |
| Import | `backend/.../usage` | Loads 185 days at first, then reloads from the start of last month every day at 06:00 UTC |
| Savings | `backend/.../insight` | Savings rules and unusual spend checks |
| AI | `backend/.../ai` | Sends calculated facts to Claude |
| Website | `frontend` | Next.js, forwards `/api` to the backend |

To add a provider, implement `UsageSource`. Everything after it works on the same `UsageRow` shape.

## Not in this version

- Azure and Google Cloud only have sample data.
- One user per workspace: no invitations, password reset, email verification or company sign-in.
- One backend server only. Sign-ins are lost when it restarts, and imports run inside it rather than in a queue.
- Only accounts billed in US dollars.
- No resource-level data, so the app sees what was charged but not which server it was for.
- No HTTPS or deployment setup. Before putting it online, serve it over HTTPS, set `COOKIE_SECURE=true` in `.env`, and
  change `DATABASE_PASSWORD`.
