-- Sorts after R__users_listings.sql and R__users_searches.sql, whose rows it names. The rows of
-- support/TestNotifications, on searches of dominique with notify off.
insert into notifications (search_id, listing_id, created_at) values
  ('5a7c9e1b-3d5f-4a2c-8e4b-6c8d0f2a4b06', '6e1f3a9c-4d2b-4c7e-8a5f-3b9d0c1e2f01',
   timestamp with time zone '2026-03-02 09:15:00+00'),
  ('5a7c9e1b-3d5f-4a2c-8e4b-6c8d0f2a4b02', '6e1f3a9c-4d2b-4c7e-8a5f-3b9d0c1e2f01',
   timestamp with time zone '2026-03-02 09:15:00+00'),
  ('5a7c9e1b-3d5f-4a2c-8e4b-6c8d0f2a4b06', '6e1f3a9c-4d2b-4c7e-8a5f-3b9d0c1e2f1a',
   timestamp with time zone '2026-01-10 09:00:00+00'),
  ('5a7c9e1b-3d5f-4a2c-8e4b-6c8d0f2a4b06', '6e1f3a9c-4d2b-4c7e-8a5f-3b9d0c1e2f19',
   timestamp with time zone '2026-01-10 09:00:00+00');
