create table lots (
  id uuid not null,
  creator_id uuid not null,
  donor_id uuid not null,
  created_at timestamp with time zone not null,
  version bigint not null,
  constraint lots_pk primary key (id),
  constraint lots_creator_fk foreign key (creator_id) references users (id),
  constraint lots_donor_fk foreign key (donor_id) references users (id)
);

create index lots_created_by on lots (creator_id, created_at desc, id desc);
create index lots_of_donor on lots (donor_id, created_at desc, id desc);

create table lot_items (
  lot_id uuid not null,
  listing_id uuid not null,
  added_at timestamp with time zone not null,
  constraint lot_items_pk primary key (lot_id, listing_id),
  constraint lot_items_lot_fk foreign key (lot_id) references lots (id) on delete cascade,
  constraint lot_items_listing_fk foreign key (listing_id) references listings (id)
);

create index lot_items_listing on lot_items (listing_id);
