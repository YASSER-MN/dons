-- Runs after R__users_listings_lots.sql: its name sorts after it.
insert into conversations (id, listing_id, lot_id, donor_id, taker_id, created_at,
    last_message_at, version) values
  ('2b7d9f1a-6c3e-4a5b-9d8f-1e0c4b6a5d01', '6e1f3a9c-4d2b-4c7e-8a5f-3b9d0c1e2f03', null,
   '8d2e4b6a-1c3f-4e5d-9b7a-6f8e0d2c4a02', '3f6c1c52-9a47-4c0e-8a0b-2d1e5f7a9b01',
   timestamp with time zone '2026-06-12 08:00:00+00',
   timestamp with time zone '2026-06-12 09:00:00+00', 0),
  ('2b7d9f1a-6c3e-4a5b-9d8f-1e0c4b6a5d02', null, '9c3e5a7b-2d4f-4b6a-8c1e-5f7a9b1d3c02',
   '3f6c1c52-9a47-4c0e-8a0b-2d1e5f7a9b01', '8d2e4b6a-1c3f-4e5d-9b7a-6f8e0d2c4a02',
   timestamp with time zone '2026-06-11 18:00:00+00',
   timestamp with time zone '2026-06-11 18:00:00+00', 0);

-- The last two messages of the first conversation share their instant.
insert into messages (id, conversation_id, author_id, text, created_at) values
  ('4f8a2c6e-0b1d-4e3f-8a7c-9d5b3f1e7a01', '2b7d9f1a-6c3e-4a5b-9d8f-1e0c4b6a5d01',
   '3f6c1c52-9a47-4c0e-8a0b-2d1e5f7a9b01', 'Bonjour, la table est-elle encore disponible ?',
   timestamp with time zone '2026-06-12 08:00:00+00'),
  ('4f8a2c6e-0b1d-4e3f-8a7c-9d5b3f1e7a02', '2b7d9f1a-6c3e-4a5b-9d8f-1e0c4b6a5d01',
   '8d2e4b6a-1c3f-4e5d-9b7a-6f8e0d2c4a02', 'Oui, elle est <b>disponible</b>.',
   timestamp with time zone '2026-06-12 09:00:00+00'),
  ('4f8a2c6e-0b1d-4e3f-8a7c-9d5b3f1e7a03', '2b7d9f1a-6c3e-4a5b-9d8f-1e0c4b6a5d01',
   '8d2e4b6a-1c3f-4e5d-9b7a-6f8e0d2c4a02', 'Passez samedi à 10 h.',
   timestamp with time zone '2026-06-12 09:00:00+00'),
  ('4f8a2c6e-0b1d-4e3f-8a7c-9d5b3f1e7a04', '2b7d9f1a-6c3e-4a5b-9d8f-1e0c4b6a5d02',
   '3f6c1c52-9a47-4c0e-8a0b-2d1e5f7a9b01', 'Bonjour, quand passez-vous prendre le lot ?',
   timestamp with time zone '2026-06-11 18:00:00+00');
