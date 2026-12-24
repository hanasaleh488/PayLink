# PayLink

Bill payment and wallet backend: Java 17, Spring Boot 4.2, PostgreSQL, RabbitMQ.

## Run it with Docker

```bash
git clone <repository> paylink && cd paylink
docker compose up --build
```

Open <http://localhost:8080>. The API document is at <http://localhost:8080/docs.html>.

## Run it from Eclipse

You need Java 17 and PostgreSQL. No Docker and no RabbitMQ.

1. **Import:** File, Import, Maven, Existing Maven Projects, choose this folder. Then right click the project, Maven, Update Project.
2. **Database:** PostgreSQL must run on port 5432 with a database `paylink_db`, user `postgres`, password `123456`. For other values, set `DB_URL`, `DB_USER` and `DB_PASSWORD` in Run Configurations, Environment. Flyway creates the tables in the schema `paylink`.
3. **Mock billers:** open `src/test/java`, `com.paylink.mockbillers`, right click `MockBillerServer`, Run As, Java Application.
4. **PayLink:** right click `PaylinkApplication` in `src/main/java`, Run As, Java Application.

**Tests:** right click the project, Run As, JUnit Test. Tests only need the database. They use their own schema `paylink_test`.

## Demo accounts

All use the password `Paylink-demo-1`. They exist only if `DEMO_DATA` is `true`.

| Email | Role | Wallet |
|---|---|---|
| sara@paylink.test | Customer | 1,000 EGP |
| agent@paylink.test | Agent | 2,000 EGP |
| support@paylink.test | Support | |
| admin@paylink.test | Admin | |

Electricity and water accept any number with 6 to 14 digits, for example `12345678`. The electricity bill is always 350 EGP and the water bill 180 EGP. Mobile top-up needs a number like `01012345678`.

## Demo script

| Show | How |
|---|---|
| A successful payment | As Sara, electricity, Show bill, Pay |
| A failed payment that is refunded | As Sara, water, amount 200, Pay. The bill is only 180, so AquaCo refuses |
| An asynchronous payment | As Sara, mobile top-up. The status changes when TopUpNet calls back |
| A biller that is too slow | `curl -X POST "http://localhost:9090/control?target=ELECTROCO&mode=SLOW&delayMs=12000"`, then pay. After 10 seconds the payment is UNKNOWN and the money is held. Set `mode=OK`; one minute later it is COMPLETED |
| SMS provider down | Same address with `target=MESSAGES&mode=DOWN` |
| Reconciliation | As support, fetch the settlement file of today |

Other modes: `REFUSE`, `LOST`, `DOWN`, `DOUBLE_CALLBACK`, `NO_CALLBACK`.

## Checks

```bash
./mvnw checkstyle:check      # lint
./mvnw verify                # all tests and coverage, report in target/site/jacoco/index.html
java scripts/LoadTest.java   # 100 payments per second for one minute, PayLink must be running
```

On Windows use `mvnw.cmd` instead of `./mvnw`.

## Where to find what

| | |
|---|---|
| Requirements | [docs/requirements.md](docs/requirements.md) |
| Diagrams (PlantUML) | [docs/design](docs/design) |
| Decisions | [docs/adr](docs/adr) |
| Quality analysis | [docs/quality-analysis.md](docs/quality-analysis.md) |
| Design patterns | [docs/patterns.md](docs/patterns.md) |
| ElectroCo v2 change | [docs/change-request-electroco-v2.md](docs/change-request-electroco-v2.md) |
| Pipeline, deployment, rollback | [docs/pipeline.md](docs/pipeline.md) |
| Deployment comparison | [docs/deployment-comparison.md](docs/deployment-comparison.md) |
| Report and prompt log | [docs/report.md](docs/report.md), [docs/prompt-log.md](docs/prompt-log.md) |

## If something does not work

- **`Connection refused` on port 5432:** PostgreSQL is not running.
- **`password authentication failed`:** set `DB_PASSWORD` to your own password.
- **"The biller cannot be reached":** `MockBillerServer` is not running.
- **Port 8080 or 9090 is in use:** stop the other program, or stop the Docker stack before you start from Eclipse.
