create table saved_searches (
  id uuid not null,
  owner_id uuid not null,
  text varchar(100),
  zone varchar(2),
  item_condition varchar(20),
  delivery varchar(20),
  notify boolean not null,
  created_at timestamp with time zone not null,
  version bigint not null,
  constraint saved_searches_pk primary key (id),
  constraint saved_searches_owner_fk foreign key (owner_id) references users (id)
);

create index saved_searches_created on saved_searches (owner_id, created_at desc, id desc);

create table saved_search_keywords (
  search_id uuid not null,
  position integer not null,
  keyword varchar(30) not null,
  constraint saved_search_keywords_pk primary key (search_id, position),
  constraint saved_search_keywords_unique unique (search_id, keyword),
  constraint saved_search_keywords_search_fk foreign key (search_id)
    references saved_searches (id) on delete cascade
);
