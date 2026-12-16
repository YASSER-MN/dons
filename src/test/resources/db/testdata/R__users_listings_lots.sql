-- Runs after R__users_listings.sql: its name sorts after it. The last two lots share their instant.
insert into lots (id, creator_id, donor_id, created_at, version) values
  ('9c3e5a7b-2d4f-4b6a-8c1e-5f7a9b1d3c01', '3f6c1c52-9a47-4c0e-8a0b-2d1e5f7a9b01',
   '3f6c1c52-9a47-4c0e-8a0b-2d1e5f7a9b01', timestamp with time zone '2026-06-10 08:00:00+00', 0),
  ('9c3e5a7b-2d4f-4b6a-8c1e-5f7a9b1d3c02', '8d2e4b6a-1c3f-4e5d-9b7a-6f8e0d2c4a02',
   '3f6c1c52-9a47-4c0e-8a0b-2d1e5f7a9b01', timestamp with time zone '2026-06-11 08:00:00+00', 2),
  ('9c3e5a7b-2d4f-4b6a-8c1e-5f7a9b1d3c03', '8d2e4b6a-1c3f-4e5d-9b7a-6f8e0d2c4a02',
   '8d2e4b6a-1c3f-4e5d-9b7a-6f8e0d2c4a02', timestamp with time zone '2026-06-09 08:00:00+00', 0),
  ('9c3e5a7b-2d4f-4b6a-8c1e-5f7a9b1d3c04', '8d2e4b6a-1c3f-4e5d-9b7a-6f8e0d2c4a02',
   '8d2e4b6a-1c3f-4e5d-9b7a-6f8e0d2c4a02', timestamp with time zone '2026-06-09 08:00:00+00', 0);

insert into lot_items (lot_id, listing_id, added_at) values
  ('9c3e5a7b-2d4f-4b6a-8c1e-5f7a9b1d3c01', '6e1f3a9c-4d2b-4c7e-8a5f-3b9d0c1e2f1a',
   timestamp with time zone '2026-06-10 08:00:00+00'),
  ('9c3e5a7b-2d4f-4b6a-8c1e-5f7a9b1d3c01', '6e1f3a9c-4d2b-4c7e-8a5f-3b9d0c1e2f19',
   timestamp with time zone '2026-06-10 08:00:00+00'),
  ('9c3e5a7b-2d4f-4b6a-8c1e-5f7a9b1d3c02', '6e1f3a9c-4d2b-4c7e-8a5f-3b9d0c1e2f1a',
   timestamp with time zone '2026-06-11 08:00:00+00'),
  ('9c3e5a7b-2d4f-4b6a-8c1e-5f7a9b1d3c02', '6e1f3a9c-4d2b-4c7e-8a5f-3b9d0c1e2f02',
   timestamp with time zone '2026-06-11 09:00:00+00'),
  ('9c3e5a7b-2d4f-4b6a-8c1e-5f7a9b1d3c02', '6e1f3a9c-4d2b-4c7e-8a5f-3b9d0c1e2f04',
   timestamp with time zone '2026-06-11 10:00:00+00'),
  ('9c3e5a7b-2d4f-4b6a-8c1e-5f7a9b1d3c03', '6e1f3a9c-4d2b-4c7e-8a5f-3b9d0c1e2f03',
   timestamp with time zone '2026-06-09 08:00:00+00'),
  ('9c3e5a7b-2d4f-4b6a-8c1e-5f7a9b1d3c04', '6e1f3a9c-4d2b-4c7e-8a5f-3b9d0c1e2f13',
   timestamp with time zone '2026-06-09 08:00:00+00');
