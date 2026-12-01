create table tasks (
    id bigserial primary key,
    title varchar(200) not null,
    description varchar(2000),
    status varchar(20) not null default 'NEW',
    priority varchar(20) not null default 'MEDIUM',
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now(),
    completed_at timestamptz,
    constraint chk_task_status check ( status in('NEW', 'IN_PROGRESS', 'DONE', 'CANCELLED') ),
    constraint chk_task_priority check ( priority in('LOW', 'MEDIUM', 'HIGH', 'CRITICAL') )
);

create index idx_task_status on tasks(status);