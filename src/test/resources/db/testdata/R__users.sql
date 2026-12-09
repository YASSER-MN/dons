-- Fixture users. Each hash is bcrypt with cost 4 of the password that the test support names.
insert into users (id, username, display_name, password_hash, created_at, version) values
  ('3f6c1c52-9a47-4c0e-8a0b-2d1e5f7a9b01', 'camille', 'Camille Martin',
   '{bcrypt}$2a$04$48hwkRiJUhM.W2eqHnhLeu.XkWrASd1teLXw5SuvMiA1gGRhBlfRW',
   timestamp with time zone '2026-01-15 10:00:00+00', 0),
  ('8d2e4b6a-1c3f-4e5d-9b7a-6f8e0d2c4a02', 'dominique', 'Dominique Durand',
   '{bcrypt}$2a$04$M4i/28DrimxIQJnTk6V.8.BuJKxMkY7gQTyPIKtoBIYdpTn6js1DW',
   timestamp with time zone '2026-02-20 14:30:00+00', 0);
