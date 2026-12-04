# Online Shopping Management System

Java Swing + JDBC + SQLite. Payment is simulated.

## Run
Needs JDK 17 or newer and Maven (internet needed once, to fetch the SQLite JDBC driver).

    mvn compile exec:java

In IntelliJ IDEA or Eclipse: open/import as a Maven project, then run `shop.Main`.

`shop.db` is created in the working folder on first run with sample data. Delete it to reset.

## Accounts
- Admin: `admin` / `admin123` (a demo default; there is no change-password screen)
- Customers: use the Register button.

## Test payments
| Method | Succeeds | Declines |
|---|---|---|
| Card | any 16 digits, e.g. 4111 1111 1111 1111 | ending in 0000 |
| UPI | e.g. test@upi | starting with `fail` |
| Cash on Delivery | always | - |

No card or UPI details are stored.

## Features
| Requirement | Where |
|---|---|
| Registration and login | Login window; salted PBKDF2 password hashes |
| Categories | Shop filter; Admin > Categories |
| Listing and search | Shop > Products |
| Cart, add/remove | Shop > Cart (saved in the database) |
| Add/remove products | Admin > Products & stock |
| Place orders | Cart > Checkout |
| Order history | Shop > Order history |
| Stock management | Checked and reduced at checkout, restored on cancel, adjustable by admin |
| Admin dashboard | Totals, revenue, low stock, order status |

"Remove from shop" hides a product instead of deleting it, so old orders remain intact.

## Structure
    src/main/resources/schema.sql   tables
    src/main/java/shop/Main.java    entry point
    src/main/java/shop/db           JDBC helpers, sample data
    src/main/java/shop/model        data records
    src/main/java/shop/service      business logic
    src/main/java/shop/ui           Swing screens
    src/test/java/shop/SmokeTest    backend end-to-end test

Run the test after `mvn test-compile dependency:build-classpath -Dmdep.outputFile=cp.txt`:

    java -cp "target/classes:target/test-classes:$(cat cp.txt)" shop.SmokeTest

(On Windows use `;` instead of `:` and paste the contents of cp.txt.)

This is a single-machine desktop application: the "online" shop is not served over a network.
