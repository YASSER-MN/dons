create table conversations (
  id uuid not null,
  listing_id uuid,
  lot_id uuid,
  donor_id uuid not null,
  taker_id uuid not null,
  created_at timestamp with time zone not null,
  last_message_at timestamp with time zone not null,
  version bigint not null,
  constraint conversations_pk primary key (id),
  constraint conversations_listing_fk foreign key (listing_id) references listings (id),
  constraint conversations_lot_fk foreign key (lot_id) references lots (id) on delete set null,
  constraint conversations_donor_fk foreign key (donor_id) references users (id),
  constraint conversations_taker_fk foreign key (taker_id) references users (id),
  constraint conversations_listing_taker_unique unique (listing_id, taker_id),
  constraint conversations_lot_taker_unique unique (lot_id, taker_id),
  constraint conversations_one_subject check (listing_id is null or lot_id is null),
  constraint conversations_two_participants check (donor_id <> taker_id)
);

create index conversations_of_donor on conversations (donor_id, last_message_at desc, id desc);
create index conversations_of_taker on conversations (taker_id, last_message_at desc, id desc);

create table messages (
  id uuid not null,
  conversation_id uuid not null,
  author_id uuid not null,
  text varchar(4000) not null,
  created_at timestamp with time zone not null,
  constraint messages_pk primary key (id),
  constraint messages_conversation_fk foreign key (conversation_id) references conversations (id),
  constraint messages_author_fk foreign key (author_id) references users (id)
);

create index messages_of_conversation on messages (conversation_id, created_at desc, id desc);
