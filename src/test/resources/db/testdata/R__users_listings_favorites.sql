-- Runs after R__users_listings.sql: its name sorts after it.
insert into favorites (user_id, listing_id, added_at) values
  ('3f6c1c52-9a47-4c0e-8a0b-2d1e5f7a9b01', '6e1f3a9c-4d2b-4c7e-8a5f-3b9d0c1e2f14',
   timestamp with time zone '2026-04-01 08:00:00+00'),
  ('3f6c1c52-9a47-4c0e-8a0b-2d1e5f7a9b01', '6e1f3a9c-4d2b-4c7e-8a5f-3b9d0c1e2f13',
   timestamp with time zone '2026-04-02 08:00:00+00'),
  ('3f6c1c52-9a47-4c0e-8a0b-2d1e5f7a9b01', '6e1f3a9c-4d2b-4c7e-8a5f-3b9d0c1e2f04',
   timestamp with time zone '2026-04-03 08:00:00+00');
