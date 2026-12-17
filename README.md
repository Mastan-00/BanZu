# BanZu

BanZu is a desktop app for fuel stations in the Kurdistan Region. It makes sure each
fuel card is used only once a week (Monday to Sunday).

The citizen taps a fuel card on the scanner. The app checks the card, shows "Allowed"
or the reason it was refused, and the scanner shows a green light, or a red light with
a beep. The worker types the amount and the fill-up is saved with the date, time,
station, worker, amount and litres. One fill-up can be at most 30,000 IQD or 40 L.
A second fill-up in the same week needs a supervisor's PIN and a reason.

Who uses it:

- **Worker**: logs in with a worker ID, checks cards and saves fill-ups.
- **Supervisor**: overrides, card history, block or unblock a card, flagged cards, reports.
- **Admin**: adds and removes staff and resets PINs.

This is the CSE301 team project of Team Breakfast Club.

## What you need

- Java 17 (JDK)
- Maven 3.9 or newer
- Optional: the scanner (Arduino Uno + RC522 RFID reader). The app also works without it.

The other libraries (SQLite JDBC, jSerialComm, FlatLaf, JUnit 5) are downloaded by Maven.

## Install

```
git clone https://github.com/Mastan-00/BanZu.git
cd BanZu
mvn compile
```

There is no database to set up. The first time the app starts it makes `banzu.db`
from `db/schema.sql` and `db/sample_data.sql` (100 fake cards, 5 stations, 8 test
staff). Delete `banzu.db` to start again with fresh sample data.

## Run

Start it from the project folder, so the app can find the `db` folder:

```
mvn compile exec:java -Dexec.mainClass=banzu.Main
```

Or open the project in IntelliJ and run `banzu.Main`.

Log in with a staff ID from `db/sample_data.sql`: 1 is the admin, 2 and 3 are
supervisors, 4 to 7 are workers. Workers only need their ID. Supervisors and the admin
also need a PIN. We do not keep the test PINs in the repository.

### With the scanner

1. Open `arduino/banzu_scanner/banzu_scanner.ino` in the Arduino IDE, install the
   MFRC522 library and upload the sketch to the Arduino.
2. Close the Serial Monitor, plug the Arduino in by USB and start the app.

The app finds the Arduino by itself. If it does not, give the port yourself:

```
mvn compile exec:java -Dexec.mainClass=banzu.Main -Dbanzu.port=COM3
```

### Without the scanner

The worker screen says "Scanner not connected". Type a card ID such as `C0000001`
and press Check card.

## Test

```
mvn test
```

This runs all the JUnit 5 tests. The reports are saved in `target/surefire-reports`.
GitHub Actions runs the same tests on every push and on every pull request into main
(`.github/workflows/ci.yml`).

## Folders

| Folder | What is in it |
| --- | --- |
| `src/main/java/banzu/view` | The Swing screens |
| `src/main/java/banzu/controller` | Screen logic and the scanner link |
| `src/main/java/banzu/model` | The rules and services, such as `WeeklyCheckService` |
| `src/main/java/banzu/data` | Repository interfaces and their SQLite classes |
| `src/test/java/banzu` | The unit tests, in the same packages |
| `db` | `schema.sql` and `sample_data.sql` |
| `arduino` | The scanner sketch |

Our coding and Git rules are in [CODING_STANDARDS.md](CODING_STANDARDS.md).
