create table favorites (
  user_id uuid not null,
  listing_id uuid not null,
  added_at timestamp with time zone not null,
  constraint favorites_pk primary key (user_id, listing_id),
  constraint favorites_user_fk foreign key (user_id) references users (id),
  constraint favorites_listing_fk foreign key (listing_id) references listings (id)
);

create index favorites_added on favorites (user_id, added_at desc);
