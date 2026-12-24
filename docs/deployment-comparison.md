# Deployment comparison

| | Local with Docker Compose | Cloud virtual machine with Docker Compose | Managed container service (for example Google Cloud Run or AWS Fargate) with managed database |
|---|---|---|---|
| **Cost** | No bill, but the laptop must be on | Fixed monthly price for the machine, also at night | Pay for use, plus a managed database and broker that cost money all the time. Usually the highest price at small size |
| **Our effort** | Lowest: `docker compose up` | We install updates, firewall, certificates and backups | Provider does most of it. We must learn its configuration, network and permissions |
| **Scaling** | One machine | A bigger machine, or several with a load balancer that we set up | More instances with a setting |
| **Risk: machine fails** | Everything stops, data may be lost | Everything stops until it is replaced. Data depends on our backups | Instances are replaced automatically, the database can have a standby copy |
| **Risk: security** | Reachable only from this machine | Open to the internet, we are responsible for all of it | Smaller area for us, but wrong permissions are easy to make |
| **Risk: dependence** | None | Low, it is a normal Linux machine | Higher, the configuration belongs to one provider |
| **Fits PayLink** | Development and demo | Small pilot | Real operation with customers' money |

**What PayLink would need to change.** The virtual machine needs nothing but real secrets, HTTPS and backups. On a managed service, the scheduled jobs need at least one instance that is always running, because services that scale to zero would stop the re-queries and the outbox. Every instance can run the jobs, because they reserve their work in the database.

**Our recommendation.** Local for this course, a virtual machine for a pilot, and a managed service with a managed PostgreSQL before real money is involved. The database is the reason: automatic backups and a standby copy matter more to PayLink than automatic scaling of the application.

Prices change often and depend on region and size. If you want numbers in the report, take them from the providers' price calculators on the day you write it and note the date.
