create table listings (
  id uuid not null,
  donor_id uuid not null,
  title varchar(120) not null,
  description varchar(4000) not null,
  item_condition varchar(20) not null,
  zone varchar(2) not null,
  delivery varchar(20) not null,
  published_at timestamp with time zone not null,
  updated_at timestamp with time zone not null,
  given boolean not null,
  deleted_at timestamp with time zone,
  version bigint not null,
  constraint listings_pk primary key (id),
  constraint listings_donor_fk foreign key (donor_id) references users (id)
);

create table listing_keywords (
  listing_id uuid not null,
  position integer not null,
  keyword varchar(30) not null,
  constraint listing_keywords_pk primary key (listing_id, position),
  constraint listing_keywords_unique unique (listing_id, keyword),
  constraint listing_keywords_listing_fk foreign key (listing_id) references listings (id)
);
