-- Demo accounts of the dev profile. Each hash is bcrypt of the user name followed by "-password".
insert into users (id, username, display_name, password_hash, created_at, version) values
  ('a1f0c3d2-5b6e-4a7f-8c9d-0e1f2a3b4c01', 'alice', 'Alice',
   '{bcrypt}$2a$10$hnEmR6r/Q8AAnBdCWTTLzeS.kq10sLuJ9SiErwp8DBBwQ9MrIlDK.',
   timestamp with time zone '2026-03-01 09:00:00+00', 0),
  ('b2e1d4c3-6a7f-4b8e-9d0c-1f2e3d4c5b02', 'bob', 'Bob',
   '{bcrypt}$2a$10$umL6.GABS7jnQxExLPngkuSzViBE7.UbieDJnICsB3GM8PlgaYUKC',
   timestamp with time zone '2026-03-02 09:00:00+00', 0);
