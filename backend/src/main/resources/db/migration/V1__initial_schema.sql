create table workspace (
    id         uuid primary key default gen_random_uuid(),
    name       text        not null,
    created_at timestamptz not null default now()
);

create table app_user (
    id            uuid primary key default gen_random_uuid(),
    workspace_id  uuid        not null references workspace (id) on delete cascade,
    email         text        not null unique,
    password_hash text        not null,
    failed_logins int         not null default 0,
    locked_until  timestamptz,
    created_at    timestamptz not null default now()
);

create table cloud_connection (
    id             uuid primary key default gen_random_uuid(),
    workspace_id   uuid        not null references workspace (id) on delete cascade,
    provider       text        not null check (provider in ('AWS', 'AZURE', 'GCP')),
    name           text        not null,
    demo           boolean     not null,
    status         text        not null check (status in ('PENDING', 'SYNCING', 'ACTIVE', 'ERROR')),
    -- Live AWS connections only. The external ID is generated here, never supplied by the user.
    external_id    text unique,
    role_arn       text,
    last_synced_at timestamptz,
    last_error     text,
    created_at     timestamptz not null default now()
);
create index on cloud_connection (workspace_id);

create table usage_cost_daily (
    connection_id uuid           not null references cloud_connection (id) on delete cascade,
    usage_date    date           not null,
    service       text           not null,
    region        text           not null,
    usage_type    text           not null,
    cost_usd      numeric(18, 6) not null,
    quantity      numeric(24, 6) not null,
    unit          text           not null,
    primary key (connection_id, usage_date, service, region, usage_type)
);

create table ai_summary (
    workspace_id uuid primary key references workspace (id) on delete cascade,
    facts_hash   text        not null,
    content      text        not null,
    created_at   timestamptz not null default now()
);

create table ai_request_count (
    workspace_id uuid not null references workspace (id) on delete cascade,
    day          date not null,
    requests     int  not null,
    primary key (workspace_id, day)
);
