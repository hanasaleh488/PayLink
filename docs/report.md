# PayLink – Final Project Report

## 1. Project Overview

PayLink is a backend bill payment platform that allows customers to pay utility bills and mobile services using a digital wallet.

The system integrates with multiple external billers, manages wallet transactions, calculates service fees, performs fraud checks, and sends payment notifications.

PayLink aims to provide a reliable and secure payment process while ensuring that wallet balances and transaction records remain consistent, even when external billers fail or become temporarily unavailable.

## 2. Team Members

| Name | Role |
|---|---|
| Hana Alaaeldin Saleh | Development Team Member |
| Ahmed Hamdy Kamal | Development Team Member |

Both team members contributed to the project development and its different stages.

## 3. System Architecture

PayLink is implemented as a modular monolithic backend application using Java 17, Spring Boot, and PostgreSQL.

The application is divided into modules, each responsible for a specific part of the system:

- **Accounts:** Handles user registration, authentication, and account management.
- **Wallet:** Manages wallet balances and transactions.
- **Catalog:** Manages billers and their available services.
- **Payment:** Handles bill inquiries and payment processing.
- **Integration:** Communicates with external billers through adapters.
- **Fees:** Calculates service fees.
- **Fraud:** Performs basic fraud and transaction checks.
- **Notification:** Sends payment-related notifications.
- **Reconciliation:** Handles transaction reconciliation.
- **Security:** Manages authentication and authorization.
- **Audit:** Maintains records of important system activities.

RabbitMQ is used for asynchronous communication with separate notification and reconciliation workers.

PostgreSQL is used as the main database for storing users, wallets, transactions, payments, and other application data.

## 4. Main Features

The main features implemented in PayLink include:

1. **User Management:** Customers can register and log in securely.
2. **Wallet Management:** Customers can view their wallet balance and transaction history.
3. **Wallet Top-up:** Customers can add funds to their wallets.
4. **Biller Management:** The system provides a list of available billers and their services.
5. **Bill Inquiry:** Customers can retrieve bill information before making a payment.
6. **Bill Payment:** Customers can pay bills using their wallet balance.
7. **Service Fees:** The system calculates applicable fees and includes them in the total payment amount.
8. **Fraud Checks:** Transactions are checked before processing.
9. **Notifications:** Customers receive notifications related to their payments.
10. **Reconciliation:** Background processing supports checking and reconciling payment transactions.

## 5. Payment Processing and Reliability

Payment processing is one of the most important parts of PayLink.

The system follows a controlled payment flow:

1. The customer selects a biller service.
2. The system retrieves the bill information.
3. The service fee is calculated.
4. The system checks the customer's available wallet balance.
5. The payment is processed and recorded.
6. The customer receives a notification about the payment result.

The system also considers situations where an external biller does not respond or rejects a payment.

A payment with an unknown result should not be treated as a confirmed failure immediately. It requires reconciliation to determine the actual result before deciding whether a refund is appropriate.

To improve financial consistency, the system uses transaction records, wallet balance checks, and idempotency keys to help prevent duplicate payment processing.

## 6. Design Patterns

Several design patterns are used to improve the structure and maintainability of the system.

| Design Pattern | Usage in PayLink |
|---|---|
| Adapter | Provides a common interface for integrating with different billers. |
| Factory | Helps create the appropriate biller integration. |
| Strategy | Supports different fee calculation or processing strategies. |
| State | Represents and manages different payment states. |
| Chain of Responsibility | Organizes fraud and validation checks. |
| Observer | Supports notification when important events occur. |
| Command | Encapsulates payment-related operations. |

These patterns help reduce dependencies between components and make it easier to extend the system with new billers and features.

## 7. Testing and Verification

The project was tested through application startup checks and API-level testing.

The following scenarios were manually verified:

- Customer registration and login.
- Retrieving the wallet balance.
- Adding funds to the wallet.
- Retrieving the available billers.
- Retrieving services for a selected biller.
- Performing a bill inquiry.
- Calculating the service fee.
- Completing a payment successfully.
- Updating the wallet balance after payment.
- Retrieving payment history.
- Retrieving customer notifications.

During the successful payment test, the customer added funds to the wallet, completed a payment through the ElectroCo mock biller, and received the updated wallet balance and payment notification.

The project also includes automated tests that can be executed using the Maven Wrapper:

```bash
.\mvnw.cmd clean verify
```

Formal test coverage percentages and load-testing results are not included in this report because verified final execution results were not available when preparing it. The manual API tests confirm the main application flow but should not be considered a replacement for a complete automated or performance test report.

## 8. Docker and Deployment

PayLink uses Docker Compose to run the application and its supporting services.

The environment includes:

- PayLink Spring Boot application.
- PostgreSQL database.
- RabbitMQ message broker.
- Mock billers service.
- Notification worker.
- Reconciliation worker.

The application was successfully started using:

```bash
docker compose up -d
```

The Docker environment reported the PostgreSQL database, RabbitMQ, and PayLink application as healthy, while the mock billers service was running.

The application is exposed locally on:

```text
http://localhost:8080
```

This setup makes it easier to run the project with its required services without configuring each component separately.

## 9. CI/CD Pipeline

The project includes a GitHub repository and deployment-related configuration files.

The intended CI/CD workflow is to automate the main development checks, including building the application and running tests. Docker configuration is also provided to support running the application in a containerized environment.

The final pipeline execution and deployment screenshots should be used as supporting evidence when presenting the project.

## 10. Change Request: ElectroCo API Version 2

The system is designed to support changes in external biller APIs without requiring major modifications to the payment module.

The Adapter pattern helps isolate biller-specific communication logic. Therefore, if ElectroCo changes its API, the integration adapter can be updated while keeping the main payment workflow independent of those changes.

This approach makes the system easier to maintain and extend when new billers or API versions are introduced.

## 11. Limitations and Future Improvements

Although PayLink implements the main bill payment workflow, several improvements can be considered:

- Adding more real biller integrations.
- Supporting additional payment methods.
- Integrating real SMS, email, and push notification providers.
- Improving monitoring and operational dashboards.
- Performing more extensive automated and load testing.
- Improving deployment automation and production infrastructure.
- Expanding fraud detection capabilities.
- Supporting database high availability and scalability.

These improvements would make the platform more suitable for a larger production environment.

## 12. Lessons Learned

Developing PayLink provided practical experience in building a backend payment system and integrating multiple services.

The main lessons learned include:

- The importance of keeping wallet transactions accurate and consistent.
- The need to handle external service failures carefully.
- The importance of idempotency when processing financial operations.
- How design patterns can make integrations more flexible.
- How asynchronous messaging can separate background tasks from the main application.
- How Docker Compose simplifies the development and testing environment.
- The importance of testing real application flows instead of relying only on successful application startup.

AI tools were also useful during development for explaining technical concepts, suggesting implementation approaches, and helping investigate issues. However, generated suggestions still required manual review and testing to ensure that they matched the actual project requirements.

## 13. Conclusion

PayLink demonstrates the design and implementation of a modular backend platform for digital bill payments.

The project combines wallet management, biller integration, payment processing, service fee calculation, fraud checks, notifications, and reconciliation.

By using Java, Spring Boot, PostgreSQL, RabbitMQ, Docker, and several software design patterns, PayLink provides a structured foundation that can be extended with additional services and integrations in the future.
