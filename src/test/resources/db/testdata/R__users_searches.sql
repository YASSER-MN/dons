-- Runs after R__users.sql: its name sorts after it. The last two rows share their instant.
insert into saved_searches
  (id, owner_id, text, zone, item_condition, delivery, notify, created_at, version) values
  ('5a7c9e1b-3d5f-4a2c-8e4b-6c8d0f2a4b01', '3f6c1c52-9a47-4c0e-8a0b-2d1e5f7a9b01',
   'vélo', '63', null, null, true, timestamp with time zone '2026-05-02 08:00:00+00', 0),
  ('5a7c9e1b-3d5f-4a2c-8e4b-6c8d0f2a4b02', '8d2e4b6a-1c3f-4e5d-9b7a-6f8e0d2c4a02',
   null, null, null, null, false, timestamp with time zone '2026-05-02 08:00:00+00', 0),
  ('5a7c9e1b-3d5f-4a2c-8e4b-6c8d0f2a4b04', '3f6c1c52-9a47-4c0e-8a0b-2d1e5f7a9b01',
   null, '15', 'good', null, true, timestamp with time zone '2026-05-01 08:00:00+00', 0),
  ('5a7c9e1b-3d5f-4a2c-8e4b-6c8d0f2a4b03', '3f6c1c52-9a47-4c0e-8a0b-2d1e5f7a9b01',
   null, '43', null, null, true, timestamp with time zone '2026-05-01 08:00:00+00', 0),
  ('5a7c9e1b-3d5f-4a2c-8e4b-6c8d0f2a4b05', '8d2e4b6a-1c3f-4e5d-9b7a-6f8e0d2c4a02',
   'lampe', null, null, null, false, timestamp with time zone '2026-04-30 08:00:00+00', 0),
  ('5a7c9e1b-3d5f-4a2c-8e4b-6c8d0f2a4b06', '8d2e4b6a-1c3f-4e5d-9b7a-6f8e0d2c4a02',
   null, '43', null, null, false, timestamp with time zone '2026-04-29 08:00:00+00', 0);

insert into saved_search_keywords (search_id, position, keyword) values
  ('5a7c9e1b-3d5f-4a2c-8e4b-6c8d0f2a4b01', 0, 'velo'),
  ('5a7c9e1b-3d5f-4a2c-8e4b-6c8d0f2a4b01', 1, 'enfant');
