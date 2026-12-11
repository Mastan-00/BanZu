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
-- Every 20th card (C0000020, 40, 60, 80, 100) is DEACTIVATED, so 5 in total.
-- n counts from 1 to 100; each number becomes one card.
INSERT INTO card (card_id, citizen_name, status)
WITH RECURSIVE n(x) AS (
  SELECT 1
  UNION ALL
  SELECT x + 1 FROM n WHERE x < 100
)
SELECT printf('C%07d', x),
       printf('Test Citizen %03d', x),
       CASE WHEN x % 20 = 0 THEN 'DEACTIVATED' ELSE 'ACTIVE' END
FROM n;

-- Staff: 1 admin, 2 supervisors, 5 workers.
-- pin_hash = 'PENDING' until the hashing method is agreed with the S3.6 login owner;
-- then replace each one with the real hash.
INSERT INTO staff (staff_id, name, role, pin_hash, active) VALUES
  (1, 'Test Admin',        'ADMIN',      'PENDING', 1),
  (2, 'Test Supervisor A', 'SUPERVISOR', 'PENDING', 1),
  (3, 'Test Supervisor B', 'SUPERVISOR', 'PENDING', 1),
  (4, 'Test Worker 1',     'WORKER',     'PENDING', 1),
  (5, 'Test Worker 2',     'WORKER',     'PENDING', 1),
  (6, 'Test Worker 3',     'WORKER',     'PENDING', 1),
  (7, 'Test Worker 4',     'WORKER',     'PENDING', 1),
  (8, 'Test Worker 5',     'WORKER',     'PENDING', 0);  -- removed worker, for US11 AC2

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
