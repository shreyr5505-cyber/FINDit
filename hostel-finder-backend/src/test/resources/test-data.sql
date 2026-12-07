-- Fixtures for the "test" profile (H2). Loaded after Hibernate creates the schema.
--
-- 1) Accounts that existing integration tests reference by e-mail but never create.
--    They previously relied on rows that happened to exist in a developer's local MySQL.
--    The test classes mint JWTs for these users directly and never log in as them, so the
--    stored password is a deliberately invalid placeholder (not a BCrypt hash, not a secret).
INSERT INTO users (full_name, email, password, role) VALUES
    ('Test Owner',   'owner@test.com',              '!fixture-account-not-for-login', 'OWNER'),
    ('Test Student', 'shreyansh.student@gmail.com', '!fixture-account-not-for-login', 'STUDENT');

-- 2) Hostel ids start at 1000. SecurityConfigTest expects GET /hostels/1/reviews to be
--    404 (no such hostel); with a shared in-memory database, hostels created by other
--    test classes could otherwise take id 1 depending on class execution order.
ALTER TABLE hostels ALTER COLUMN id RESTART WITH 1000;
