create table notifications (
  search_id uuid not null,
  listing_id uuid not null,
  created_at timestamp with time zone not null,
  constraint notifications_pk primary key (search_id, listing_id),
  constraint notifications_search_fk foreign key (search_id)
    references saved_searches (id) on delete cascade,
  constraint notifications_listing_fk foreign key (listing_id) references listings (id)
);

create index notifications_created on notifications (created_at desc, listing_id desc, search_id desc);
