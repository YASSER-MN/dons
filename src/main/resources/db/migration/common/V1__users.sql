create table users (
  id uuid not null,
  username varchar(30) not null,
  display_name varchar(60) not null,
  password_hash varchar(100) not null,
  created_at timestamp with time zone not null,
  version bigint not null,
  constraint users_pk primary key (id),
  constraint users_username_unique unique (username)
);
