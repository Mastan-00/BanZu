-- BanZu sample data (SQLite). Run schema.sql first.
-- All data is fake: no real citizen data is stored (NFR8, US15 AC2).
-- Dates are relative to today, so "this week" stays this week whenever the tests run.

PRAGMA foreign_keys = ON;

-- 5 stations. The price is made up: 750 IQD per litre makes the two caps line up
-- (30,000 IQD = 40 L).
INSERT INTO station (station_id, name, city, price_per_litre) VALUES
  (1, 'Test Station 1', 'Erbil',        750),
  (2, 'Test Station 2', 'Sulaymaniyah', 750),
  (3, 'Test Station 3', 'Duhok',        750),
  (4, 'Test Station 4', 'Halabja',      750),
  (5, 'Test Station 5', 'Zakho',        750);

-- 100 fake cards: C0000001 ... C0000100.
-- Every 20th card (C0000020, 40, 60, 80, 100) is blocked: DEACTIVATED. The rest are AVAILABLE.
-- n counts from 1 to 100; each number becomes one card.
INSERT INTO card (card_id, citizen_name, status)
WITH RECURSIVE n(x) AS (
  SELECT 1
  UNION ALL
  SELECT x + 1 FROM n WHERE x < 100
)
SELECT printf('C%07d', x),
       printf('Test Citizen %03d', x),
       CASE WHEN x % 20 = 0 THEN 'DEACTIVATED' ELSE 'AVAILABLE' END
FROM n;

-- C0000020 was tapped while blocked (see the flag table below), so a supervisor must check it.
UPDATE card SET status = 'FLAGGED'   WHERE card_id = 'C0000020';
-- C0000040 is cancelled for good (the final state).
UPDATE card SET status = 'CANCELLED' WHERE card_id = 'C0000040';

-- Staff: 1 admin, 2 supervisors, 5 workers.
-- Workers log in with their worker ID only, so their pin_hash is NULL.
-- Supervisors and admin: salted SHA-256 hashes made by PinHasher.hash (salt:hash).
-- The test PINs are in our ClickUp, not here: we never commit PINs.
INSERT INTO staff (staff_id, name, role, pin_hash, active) VALUES
  (1, 'Test Admin',        'ADMIN',      'DN5X2JixUG64pML2c61OGQ==:ePqr9tzrM5RtI4z3Fkdcm4R8788ZbyvqrlX9x+uwUrk=', 1),
  (2, 'Test Supervisor A', 'SUPERVISOR', '/Cl7SAV6uM6nq356J5043w==:nMwJEgpT9TIkG8ljd7vzZTOggjiiomyBOBL4qv1Ys7A=', 1),
  (3, 'Test Supervisor B', 'SUPERVISOR', '4JRT6t2amII/fFWhMv67QQ==:D1I8CrmNAWHn1fFeQsyYot1sengz76JwpsyC7OYgNYQ=', 1),
  (4, 'Test Worker 1',     'WORKER',     NULL,      1),
  (5, 'Test Worker 2',     'WORKER',     NULL,      1),
  (6, 'Test Worker 3',     'WORKER',     NULL,      1),
  (7, 'Test Worker 4',     'WORKER',     NULL,      1),
  (8, 'Test Worker 5',     'WORKER',     NULL,      0);  -- removed worker, for US11 AC2

-- Fill-ups. Date trick:
--   'now','localtime','-6 days','weekday 1','start of day' = Monday of THIS week, 00:00
--   then '+8 hours' = 08:00 that Monday.  Adding '-7 days' = Monday of LAST week.
-- litres = amount_iqd / 750.

-- This week
INSERT INTO fill_up (fill_up_id, card_id, station_id, worker_id, date_time, amount_iqd, litres, scan_ms) VALUES
  (1, 'C0000001', 1, 4, strftime('%Y-%m-%dT%H:%M:%S','now','localtime','-6 days','weekday 1','start of day','+8 hours'),  15000, 20, 4200),
  (2, 'C0000002', 1, 4, strftime('%Y-%m-%dT%H:%M:%S','now','localtime','-6 days','weekday 1','start of day','+9 hours'),  22500, 30, 5100),
  (3, 'C0000003', 2, 5, strftime('%Y-%m-%dT%H:%M:%S','now','localtime','-6 days','weekday 1','start of day','+10 hours'), 30000, 40, 3900),  -- exactly at both caps (US9 AC3)
  (4, 'C0000003', 2, 5, strftime('%Y-%m-%dT%H:%M:%S','now','localtime','-6 days','weekday 1','start of day','+11 hours'),  7500, 10, 8800),  -- second use this week, overridden below
  (5, 'C0000004', 3, 6, strftime('%Y-%m-%dT%H:%M:%S','now','localtime','-6 days','weekday 1','start of day','+12 hours'), 15000, 20, 4700),
  (6, 'C0000005', 4, 7, strftime('%Y-%m-%dT%H:%M:%S','now','localtime','-6 days','weekday 1','start of day','+13 hours'), 18750, 25, 6200);

-- Last week (these cards are allowed again this week)
INSERT INTO fill_up (fill_up_id, card_id, station_id, worker_id, date_time, amount_iqd, litres, scan_ms) VALUES
  (7,  'C0000006', 1, 4, strftime('%Y-%m-%dT%H:%M:%S','now','localtime','-6 days','weekday 1','start of day','+8 hours','-7 days'),  15000, 20, 4500),
  (8,  'C0000007', 2, 5, strftime('%Y-%m-%dT%H:%M:%S','now','localtime','-6 days','weekday 1','start of day','+9 hours','-7 days'),  30000, 40, 5300),
  (9,  'C0000008', 5, 7, strftime('%Y-%m-%dT%H:%M:%S','now','localtime','-6 days','weekday 1','start of day','+10 hours','-7 days'), 11250, 15, 3600),
  (10, 'C0000001', 1, 4, strftime('%Y-%m-%dT%H:%M:%S','now','localtime','-6 days','weekday 1','start of day','+11 hours','-7 days'), 15000, 20, 4100);  -- used last week AND this week: allowed

-- Supervisor override for fill-up 4 (US4)
INSERT INTO override (override_id, fill_up_id, supervisor_id, reason, date_time) VALUES
  (1, 4, 2, 'Test override: ambulance driver on duty',
   strftime('%Y-%m-%dT%H:%M:%S','now','localtime','-6 days','weekday 1','start of day','+11 hours'));

-- Flagged taps (US10): one deactivated card, one unknown card
INSERT INTO flag (flag_id, card_id, station_id, worker_id, date_time, reason) VALUES
  (1, 'C0000020', 1, 4, strftime('%Y-%m-%dT%H:%M:%S','now','localtime','-6 days','weekday 1','start of day','+14 hours'), 'DEACTIVATED'),
  (2, 'X9999999', 3, 6, strftime('%Y-%m-%dT%H:%M:%S','now','localtime','-6 days','weekday 1','start of day','+15 hours'), 'UNKNOWN');
