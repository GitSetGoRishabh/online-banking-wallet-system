# Campus Wallet — Online Banking System

Advanced Java Programming (BCSE0551) project based on the supplied Online Banking System report. Customers register an INR wallet, receive ₹1,000 in demo credit, save beneficiaries, and confirm transfers. Administrators review activity and can block or unblock customers. All balances and transfers are simulated.

## Requirements

- JDK 11 or later
- Apache Maven 3.6 or later
- Apache Tomcat 9 (Servlet 4.0, using the `javax.servlet` namespace)
- MySQL 8 and its command-line client

## Set up MySQL

From the project directory, initialize the schema as a MySQL administrator.

```sh
mysql -u root -p < database/schema.sql
```

In a MySQL administrator session, create a dedicated application account. Replace the placeholder with your own password.

```sql
CREATE USER 'wallet_app'@'127.0.0.1' IDENTIFIED BY 'REPLACE_WITH_A_LOCAL_PASSWORD';
GRANT SELECT, INSERT, UPDATE, DELETE ON online_wallet.* TO 'wallet_app'@'127.0.0.1';
```

## Build and run

1. Run `mvn clean package` from the project directory. This creates `target/wallet.war`.
2. Copy `target/wallet.war` into Tomcat's `webapps` folder.
3. Set these environment variables in the terminal or service that starts Tomcat. Use the MySQL application account password you set above.

   | Variable | Value |
   |---|---|
   | `WALLET_JDBC_URL` | `jdbc:mysql://127.0.0.1:3306/online_wallet` |
   | `WALLET_DB_USER` | `wallet_app` |
   | `WALLET_DB_PASSWORD` | Your local MySQL application account password |

   On Linux/macOS use `export WALLET_DB_PASSWORD='your-password'`. In Windows PowerShell use `$env:WALLET_DB_PASSWORD = 'your-password'`. The URL and user shown above are also the defaults.
4. Run `bin/catalina.sh run` from Tomcat's directory on Linux/macOS, or `bin\catalina.bat run` on Windows.
5. Open [http://localhost:8080/wallet/](http://localhost:8080/wallet/).

### Import into Eclipse

Choose **File → Import → Maven → Existing Maven Projects**, select the directory containing `pom.xml`, and use a JDK for the project. For local deployment, build the WAR and follow the Tomcat steps above. If running Tomcat inside Eclipse, set the database variables in the server's launch configuration.

## Create an administrator

Public registration always creates a customer wallet. Create the administrator from a trusted terminal with database administration access.

```sh
java -cp target/classes com.bankapp.util.AdminPassword
```

Enter a password of 10–128 characters. Copy the resulting PBKDF2 hash into the SQL below and run it in MySQL. Then sign in with the administrator email and the original password.

```sql
USE online_wallet;
INSERT INTO users (name, email, password_hash, role)
VALUES ('Wallet Administrator', 'admin@example.test', 'PASTE_GENERATED_HASH', 'ADMIN');
```

## Demonstrate the project

1. Register two customers with different emails. Sign in as the recipient and copy their wallet number from **Account details**.
2. Sign in as the sender. Open **Beneficiaries** and save the recipient's number.
3. Open **Send money**, enter ₹250.50, review it, and confirm. The receipt shows a reference and status. The balances should be ₹749.50 and ₹1,250.50.
4. Submit a second transfer for ₹800.00. The receipt should report insufficient balance and both balances should remain unchanged. Repeat the same confirmation to verify that the reference is recorded only once.
5. Sign in as the administrator, review **Transactions**, and block a customer under **Customers**. The blocked customer should lose access on their next request. Unblock the customer to restore sign-in.

## Code layout

| Location | Responsibility |
|---|---|
| `src/main/java/com/bankapp/web` | Servlet routes, form validation, authentication, access filter and session management |
| `src/main/java/com/bankapp/dao` | JDBC queries and transaction boundaries |
| `src/main/java/com/bankapp/model` | Server-side transfer draft with an expiry and unique reference |
| `src/main/java/com/bankapp/util` | Salted PBKDF2 hashing and administrator password setup |
| `src/main/webapp/WEB-INF` | Protected JSP views, JSTL, and deployment configuration |
| `database/schema.sql` | Users, wallets, beneficiaries, transfer ledger, and write lock |

The transfer DAO takes a database lock, checks the current accounts, and writes the debit, credit and ledger entry in one JDBC transaction. Repeated confirmations reuse the same reference. All form mutations require a session-bound CSRF token. JDBC queries bind user input using prepared statements.
