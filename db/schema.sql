-- BanZu database schema (SQLite)
-- Builds all tables for the station app. Safe to run again: it drops the old tables first.
-- Covers: US3 / NFR5 (no empty fill-up fields), US9 (30,000 IQD and 40 L caps), US15 AC1.

PRAGMA foreign_keys = ON;

-- Drop children first, then parents
DROP TABLE IF EXISTS card_block;
DROP TABLE IF EXISTS flag;
DROP TABLE IF EXISTS override;
DROP TABLE IF EXISTS fill_up;
DROP TABLE IF EXISTS staff;
DROP TABLE IF EXISTS station;
DROP TABLE IF EXISTS card;

-- Fuel cards. status uses the CardState names, so a row turns straight into a FuelCard.
-- Only the 4 long-lasting states are stored. USED_THIS_WEEK and OVERRIDDEN are worked
-- out from fill_up and override, so they never go out of date when a new week starts.
CREATE TABLE card (
  card_id      TEXT PRIMARY KEY,
  citizen_name TEXT NOT NULL,
  status       TEXT NOT NULL CHECK (status IN ('AVAILABLE', 'DEACTIVATED', 'FLAGGED', 'CANCELLED'))
);

-- Fuel stations. price_per_litre turns an IQD amount into litres (or back).
CREATE TABLE station (
  station_id      INTEGER PRIMARY KEY,
  name            TEXT    NOT NULL,
  city            TEXT    NOT NULL,
  price_per_litre INTEGER NOT NULL CHECK (price_per_litre > 0)
);

-- Staff accounts. Workers start a shift with their worker ID only, so they have no PIN.
-- Supervisors and admins must have a PIN, stored hashed, never as plain text (NFR4).
-- active = 1 can log in, active = 0 removed (past fill-ups stay, US12).
CREATE TABLE staff (
  staff_id INTEGER PRIMARY KEY,
  name     TEXT    NOT NULL,
  role     TEXT    NOT NULL CHECK (role IN ('WORKER', 'SUPERVISOR', 'ADMIN')),
  pin_hash TEXT,
  active   INTEGER NOT NULL DEFAULT 1 CHECK (active IN (0, 1)),
  CHECK (role = 'WORKER' OR pin_hash IS NOT NULL)
);

-- One row per fill-up. Every column is NOT NULL (NFR5).
-- The caps are also checked in FillUp.validate; these CHECKs are a second safety net.
-- scan_ms = time from tap to save, for the average scan time in the daily report (US13).
-- It defaults to 0 until the scanner measures it (FillUp has no scan time yet).
CREATE TABLE fill_up (
  fill_up_id INTEGER PRIMARY KEY,
  card_id    TEXT    NOT NULL,
  station_id INTEGER NOT NULL,
  worker_id  INTEGER NOT NULL,
  date_time  TEXT    NOT NULL,
  amount_iqd INTEGER NOT NULL CHECK (amount_iqd > 0 AND amount_iqd <= 30000),
  litres     REAL    NOT NULL CHECK (litres > 0 AND litres <= 40),
  scan_ms    INTEGER NOT NULL DEFAULT 0 CHECK (scan_ms >= 0),
  FOREIGN KEY (card_id)    REFERENCES card(card_id),
  FOREIGN KEY (station_id) REFERENCES station(station_id),
  FOREIGN KEY (worker_id)  REFERENCES staff(staff_id)
);

-- Card history search (US5) looks fill-ups up by card, newest first. This index lets
-- SQLite jump straight to one card's rows instead of reading the whole table (NFR2: under 3 s).
CREATE INDEX fill_up_by_card ON fill_up (card_id, date_time);

-- A supervisor override of the weekly limit, saved with its fill-up (US4).
CREATE TABLE override (
  override_id   INTEGER PRIMARY KEY,
  fill_up_id    INTEGER NOT NULL,
  supervisor_id INTEGER NOT NULL,
  reason        TEXT    NOT NULL,
  date_time     TEXT    NOT NULL,
  FOREIGN KEY (fill_up_id)    REFERENCES fill_up(fill_up_id),
  FOREIGN KEY (supervisor_id) REFERENCES staff(staff_id)
);

-- A refused tap: deactivated or unknown card (US10).
-- card_id has NO foreign key on purpose: unknown cards are not in the card table.
CREATE TABLE flag (
  flag_id    INTEGER PRIMARY KEY,
  card_id    TEXT    NOT NULL,
  station_id INTEGER NOT NULL,
  worker_id  INTEGER NOT NULL,
  date_time  TEXT    NOT NULL,
  reason     TEXT    NOT NULL,
  FOREIGN KEY (station_id) REFERENCES station(station_id),
  FOREIGN KEY (worker_id)  REFERENCES staff(staff_id)
);

-- Every time a supervisor blocks or unblocks a card, with the reason they gave.
-- The new status goes in the card table, this table keeps who did it and why.
CREATE TABLE card_block (
  card_block_id INTEGER PRIMARY KEY,
  card_id       TEXT    NOT NULL,
  supervisor_id INTEGER NOT NULL,
  action        TEXT    NOT NULL CHECK (action IN ('BLOCK', 'UNBLOCK')),
  reason        TEXT    NOT NULL CHECK (length(trim(reason)) > 0),
  date_time     TEXT    NOT NULL,
  FOREIGN KEY (card_id)       REFERENCES card(card_id),
  FOREIGN KEY (supervisor_id) REFERENCES staff(staff_id)
);
