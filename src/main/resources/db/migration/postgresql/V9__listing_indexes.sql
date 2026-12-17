create extension if not exists pg_trgm;

-- With fastupdate, new entries wait in a list that each search reads whole, and the planner then
-- prefers to read the table.
create index listings_title_text on listings using gin (lower(title) gin_trgm_ops)
  with (fastupdate = off);
create index listings_description_text on listings using gin (lower(description) gin_trgm_ops)
  with (fastupdate = off);

create index listings_available_of_donor on listings (donor_id, published_at desc, id desc)
  where given = false and deleted_at is null;
