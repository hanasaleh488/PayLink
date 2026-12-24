# PayLink — Bill Payment & Digital Wallet Backend

PayLink is a Java-based backend for paying utility bills and mobile services through a digital wallet. It connects to external billers, calculates service fees, processes payments, handles failed or delayed responses, and supports asynchronous notifications and reconciliation.

<p align="left">
  <img src="https://img.shields.io/badge/Java-17-orange?logo=openjdk&logoColor=white" alt="Java 17" />
  <img src="https://img.shields.io/badge/Spring%20Boot-4.2.1-6DB33F?logo=springboot&logoColor=white" alt="Spring Boot 4.2.1" />
  <img src="https://img.shields.io/badge/PostgreSQL-16-4169E1?logo=postgresql&logoColor=white" alt="PostgreSQL" />
  <img src="https://img.shields.io/badge/RabbitMQ-3.13-FF6600?logo=rabbitmq&logoColor=white" alt="RabbitMQ" />
  <img src="https://img.shields.io/badge/Docker-Compose-2496ED?logo=docker&logoColor=white" alt="Docker Compose" />
</p>

[![Build and Test](https://github.com/hanasaleh488/PayLink/actions/workflows/pipeline.yml/badge.svg)](https://github.com/hanasaleh488/PayLink/actions/workflows/pipeline.yml)

## Contents

- [Highlights](#highlights)
- [Technology Stack](#technology-stack)
- [Architecture Overview](#architecture-overview)
- [Run with Docker Compose](#run-with-docker-compose-recommended)
- [Demo Accounts](#demo-accounts)
- [Try the Demo](#try-the-demo)
- [Run Tests and Quality Checks](#run-tests-and-quality-checks)
- [Project Structure](#project-structure)
- [Documentation](#documentation)
- [Configuration and Security](#configuration-and-security)
- [Troubleshooting](#troubleshooting)

## Highlights

- Customer registration, authentication, and role-based access using JWT.
- Digital wallet balance and transaction management.
- Bill inquiry and payments for electricity, water, and mobile top-ups.
- Integration adapters for external billers, with configurable mock-biller scenarios.
- Configurable service fees and fee strategies.
- Payment state handling for successful, rejected, delayed, and uncertain responses.
- Refund handling for failed payments.
- Asynchronous messaging with RabbitMQ and dedicated notification and reconciliation workers.
- Database versioning with Flyway.
- Automated tests, Checkstyle, JaCoCo coverage checks, and a GitHub Actions pipeline.
- Docker Compose setup for running the complete local environment.

## Technology Stack

| Area | Technologies |
|---|---|
| Language | Java 17 |
| Backend | Spring Boot 4.2.1, Spring MVC, Spring Security, Spring Data JPA |
| Authentication | JWT (JJWT) |
| Database | PostgreSQL 16, Flyway |
| Messaging | RabbitMQ 3.13 |
| API documentation | OpenAPI specification, Swagger UI |
| Testing and quality | JUnit, Spring Boot Test, Checkstyle, JaCoCo |
| Containers and CI/CD | Docker, Docker Compose, GitHub Actions |

## Architecture Overview

The application is split into an API/application service and background workers. PostgreSQL stores application data, RabbitMQ supports asynchronous processing, and the mock-biller service simulates external biller integrations.

```mermaid
flowchart LR
    Client[Customer / API Client] --> API[PayLink REST API]
    API --> DB[(PostgreSQL)]
    API --> Biller[Mock Biller Service]
    API --> MQ[(RabbitMQ)]
    MQ --> Notify[Notification Worker]
    MQ --> Reconcile[Reconciliation Worker]
    Reconcile --> DB
    Notify --> DB
```

The Docker Compose environment starts these services:

- `app` — REST API and payment processing.
- `postgres` — persistent application database.
- `rabbitmq` — message broker and management UI.
- `mock-billers` — simulated external billers and failure scenarios.
- `notification-worker` — processes notification events.
- `reconciliation-worker` — handles settlement reconciliation tasks.

## Run with Docker Compose (Recommended)

### Prerequisites

- Git
- Docker Desktop with Docker Compose

### 1. Clone the repository

```bash
git clone https://github.com/hanasaleh488/PayLink.git
cd PayLink
```

### 2. Configure environment variables (optional but recommended)

The project includes `.env.example`. Copy it to `.env` and replace the example values with local development secrets.

**Windows PowerShell:**

```powershell
Copy-Item .env.example .env
```

**macOS / Linux:**

```bash
cp .env.example .env
```

The Compose file has local-only fallback values, so the stack can also be started without creating `.env`. Do not reuse those fallback values outside a local demo environment.

### 3. Build and start the services

```bash
docker compose up --build -d
```

Check the service status:

```bash
docker compose ps
```

Follow the application logs:

```bash
docker compose logs -f app
```

### 4. Open PayLink

| Resource | URL |
|---|---|
| Web interface | http://localhost:8080 |
| API documentation (Swagger UI) | http://localhost:8080/docs.html |
| OpenAPI specification | http://localhost:8080/openapi.yaml |
| Application health | http://localhost:8080/actuator/health |
| RabbitMQ management | http://localhost:15672 |
| Mock-biller control endpoint | http://localhost:9090 |

The API, RabbitMQ management page, and mock-biller control port are bound to localhost by the Compose configuration.

### 5. Stop the environment

```bash
docker compose down
```

To remove the database volume as well (this permanently deletes local database data):

```bash
docker compose down -v
```

## Demo Accounts

The Docker Compose configuration enables demo data. The following accounts are seeded for local demonstration:

| Email | Role | Initial wallet balance |
|---|---|---:|
| `sara@paylink.test` | Customer | 1,000 EGP |
| `agent@paylink.test` | Agent | 2,000 EGP |
| `support@paylink.test` | Support | — |
| `admin@paylink.test` | Admin | — |

**Demo password for all accounts:** `Paylink-demo-1`

These are demo-only credentials. Do not use them in a deployed or production environment.

## Try the Demo

The following scenarios are available with the included mock billers:

| Scenario | Demo steps |
|---|---|
| Successful payment | Sign in as Sara, select electricity, inquire about the bill, then pay. |
| Rejected payment and refund | Select water and submit an amount of 200 EGP. The mock water bill is 180 EGP, so the biller rejects the request and the payment flow demonstrates refund handling. |
| Asynchronous mobile top-up | Submit a mobile top-up as Sara and observe the status update after the mock biller callback. |
| Delayed biller response | Set ElectroCo to `SLOW`, submit a payment, and observe the temporary `UNKNOWN` state and held funds. Restore `OK` and allow the recovery process to complete. |
| Notification provider unavailable | Set the mock message provider to `DOWN` and observe notification handling. |
| Reconciliation | Sign in as Support and request the settlement file for the current day. |

The mock-biller control service listens on port `9090`. For example, to simulate a slow ElectroCo response:

```bash
curl -X POST "http://localhost:9090/control?target=ELECTROCO&mode=SLOW&delayMs=12000"
```

Restore normal behavior after the test:

```bash
curl -X POST "http://localhost:9090/control?target=ELECTROCO&mode=OK"
```

Other supported mock modes include `REFUSE`, `LOST`, `DOWN`, `DOUBLE_CALLBACK`, and `NO_CALLBACK`.

## Run Tests and Quality Checks

The project includes a Maven Wrapper, so a separate Maven installation is not required.

**Windows:**

```powershell
.\mvnw.cmd clean verify
.\mvnw.cmd checkstyle:check
```

**macOS / Linux:**

```bash
chmod +x mvnw
./mvnw clean verify
./mvnw checkstyle:check
```

`verify` runs the test lifecycle and generates the JaCoCo report. The build enforces a minimum 70% line coverage threshold for the configured domain logic.

After a successful verification, open:

```text
target/site/jacoco/index.html
```

The repository also includes a load-test helper. Start the application before running it:

```bash
java scripts/LoadTest.java
```

The helper is configured to send 100 payments per second for one minute. Run it only against a local test environment.

## Project Structure

```text
PayLink/
├── .github/workflows/       # GitHub Actions pipeline
├── docs/                    # Requirements, diagrams, decisions, reports
│   ├── adr/                 # Architecture Decision Records
│   └── design/              # PlantUML diagrams
├── scripts/                 # Deployment, rollback, and load-test helpers
├── src/
│   ├── main/                 # Application source and resources
│   └── test/                 # Unit and integration tests
├── .env.example              # Example local environment configuration
├── Dockerfile                # PayLink application image
├── Dockerfile.mock-billers   # Mock-biller image
├── docker-compose.yml        # Local multi-service environment
├── pom.xml                   # Maven dependencies and build configuration
└── README.md
```

## Documentation

| Document | Description |
|---|---|
| [Requirements](docs/requirements.md) | Functional and non-functional requirements |
| [Design diagrams](docs/design/) | PlantUML use-case, class, database, sequence, and state diagrams |
| [Architecture decisions](docs/adr/) | Architecture Decision Records |
| [Design patterns](docs/patterns.md) | Patterns used in the project |
| [Quality analysis](docs/quality-analysis.md) | Code quality and testing analysis |
| [Pipeline](docs/pipeline.md) | CI/CD pipeline and deployment process |
| [Deployment comparison](docs/deployment-comparison.md) | Deployment approach comparison |
| [Change request](docs/change-request-electroco-v2.md) | ElectroCo API v2 change |
| [Project report](docs/report.md) | Project report |
| [Prompt log](docs/prompt-log.md) | Development prompt log |

## Configuration and Security

- Keep real credentials in your local `.env` file or your deployment secret manager.
- `.env` is excluded from Git by `.gitignore`; commit `.env.example` only with placeholder values.
- Change all demo and fallback secrets before using the application in any shared environment.
- Never commit access tokens, private keys, database passwords, or production credentials.

## Troubleshooting

| Problem | What to check |
|---|---|
| Port `8080` is already in use | Stop the other application using the port, or change the published port in `docker-compose.yml`. |
| Port `9090` is already in use | Stop the other process using the mock-biller port. |
| PostgreSQL is not healthy | Check `docker compose logs postgres` and `docker compose ps`. |
| Application cannot reach a biller | Check that `mock-billers` is running and inspect `docker compose logs mock-billers`. |
| Application startup fails | Inspect `docker compose logs app` and verify the environment configuration. |
| Need a clean local database | Run `docker compose down -v` and then start the stack again. This deletes persisted local data. |

## Author

**Hana Alaaeldin Saleh**
- GitHub: [@hanasaleh488](https://github.com/hanasaleh488)

**Ahmed Hamdy Kamal**
- GitHub: [@hamdii10]((https://github.com/hamdii10)
- Project: [PayLink Repository](https://github.com/hanasaleh488/PayLink)
