-- Demo listings of the dev profile, all given by alice. Flyway runs repeatable migrations in the
-- order of their descriptions: this name sorts after R__users.sql, whose rows the listings reference.
insert into listings (id, donor_id, title, description, item_condition, zone, delivery,
    published_at, updated_at, given, deleted_at, version) values
  ('c7a1e5f0-2b3d-4e6f-8a9b-0c1d2e3f4a01', 'a1f0c3d2-5b6e-4a7f-8c9d-0e1f2a3b4c01',
   'Vélo de ville', 'Un vélo de ville à trois vitesses, pneus neufs.', 'good', '63', 'hand',
   timestamp with time zone '2026-03-05 09:00:00+00',
   timestamp with time zone '2026-03-05 09:00:00+00', false, null, 0),
  ('c7a1e5f0-2b3d-4e6f-8a9b-0c1d2e3f4a02', 'a1f0c3d2-5b6e-4a7f-8c9d-0e1f2a3b4c01',
   'Bibliothèque', 'Une bibliothèque blanche à quatre étagères.', 'very-good', '63',
   'hand', timestamp with time zone '2026-03-06 10:30:00+00',
   timestamp with time zone '2026-03-06 10:30:00+00', false, null, 0),
  ('c7a1e5f0-2b3d-4e6f-8a9b-0c1d2e3f4a03', 'a1f0c3d2-5b6e-4a7f-8c9d-0e1f2a3b4c01',
   'Cafetière', 'Une cafetière à piston de un litre.', 'fair', '03', 'shipping',
   timestamp with time zone '2026-02-14 08:00:00+00',
   timestamp with time zone '2026-02-20 18:00:00+00', true, null, 1);

insert into listing_keywords (listing_id, position, keyword) values
  ('c7a1e5f0-2b3d-4e6f-8a9b-0c1d2e3f4a01', 0, 'velo'),
  ('c7a1e5f0-2b3d-4e6f-8a9b-0c1d2e3f4a01', 1, 'ville');
