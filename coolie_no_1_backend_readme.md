# Coolie No. 1 – Backend

Backend platform for **Coolie No. 1**, a railway porter booking system that connects passengers with verified and authorized porters at railway stations.

> **Tagline:** Your luggage. Our responsibility.

This repository contains the backend services and shared backend infrastructure for the Coolie No. 1 platform.

---

## 1. Project Overview

Coolie No. 1 supports three user-facing experiences:

* **Passenger app:** Find porters, request bookings, manage bookings, and view booking history.
* **Porter app:** Register, complete verification, manage availability, receive booking requests, and view work history.
* **Admin dashboard:** Review porter applications and manage users, stations, bookings, and operations.

All three experiences use the same backend platform. Authentication, authorization, booking rules, porter verification, availability, and pricing must be enforced by the backend—not trusted to the client applications.

---

## 2. Technology Stack

| Area | Technology |
| :--- | :--- |
| **Language** | Java 21 |
| **Backend framework** | Spring Boot |
| **Build tool** | Maven |
| **API style** | REST |
| **Primary database** | MongoDB |
| **Authentication & authorization** | Spring Security; JWT planned for API authentication |
| **Event-driven messaging** | Apache Kafka |
| **Service architecture** | Microservices |
| **API testing** | Postman or IntelliJ HTTP Client |
| **Version control** | Git and GitHub |
| **CI** | GitHub Actions (to be configured) |

The project will introduce infrastructure and dependencies as they are needed. Kafka, service discovery, API gateway, and deployment configuration should not be added to every service automatically.

---

## 3. Repository Structure

The following is the intended structure. It will grow as services are introduced.

```text
coolie-no-1-backend/
├── auth-service/
│   ├── pom.xml
│   └── src/
├── docs/
│   ├── api-contracts/
│   └── architecture/
└── README.md
```

### Planned Services

| Service | Responsibility | Status |
| :--- | :--- | :--- |
| **Auth Service** | Registration, login, identity, roles, authentication | First service to implement |
| **User/Profile Service** | Passenger and porter profile management | Planned |
| **Station Service** | Station information and search | Planned |
| **Porter Service** | Porter details, verification status, and availability | Planned |
| **Booking Service** | Booking lifecycle and booking rules | Planned |
| **Notification Service** | Booking and account notifications | Planned |
| **Payment Service** | Payment and refund integration, subject to provider selection | Planned |
| **API Gateway / Service Discovery** | Entry point and service routing | Later architecture work |

This is a planned service breakdown, not a claim that all these services have already been created. Service boundaries will be refined as requirements and API contracts are implemented.

---

## 4. Development Prerequisites

Install the following before running the backend:

* Java Development Kit (JDK) 21
* IntelliJ IDEA
* Git
* MongoDB Community Server or an approved MongoDB deployment
* MongoDB Compass (optional, for viewing database documents)
* Postman (optional, for testing APIs)

Verify Java and Maven from PowerShell:

```powershell
java -version
javac -version
```

For Maven, either use the Maven Wrapper included in a generated Spring Boot project (`mvnw.cmd`) or install Maven separately.

---

## 5. Creating and Running a Service

Services are created individually using [Spring Initializr](https://start.spring.io/).

### Initial `auth-service` Configuration

| Setting | Value |
| :--- | :--- |
| **Project** | Maven |
| **Language** | Java |
| **Group** | `com.coolieno1` |
| **Artifact** | `auth-service` |
| **Name** | `auth-service` |
| **Package name** | `com.coolieno1.auth` |
| **Packaging** | Jar |
| **Java** | 21 |

### Initial Dependencies

* Spring Web
* Spring Security
* Spring Data MongoDB
* Validation
* Lombok

> **Database note:** This project uses MongoDB. Spring Data MongoDB is the intended data-access dependency. Spring Data JPA is for relational databases and is not required for this MongoDB service.

After generating and extracting a service into this repository, open its folder in IntelliJ IDEA and allow Maven to import dependencies.

Run on Windows using the Maven Wrapper:

```powershell
.\mvnw.cmd spring-boot:run
```

Build and test:

```powershell
.\mvnw.cmd clean verify
```

*(Run these commands from the service directory containing `pom.xml`.)*

---

## 6. MongoDB Configuration

Each service should use its own database or clearly separated collections and access rules, according to the final data-ownership design.

A local development configuration may look like this:

```properties
spring.data.mongodb.uri=${MONGODB_URI}
```

Set `MONGODB_URI` in your local environment or an untracked local configuration file. Do not commit database credentials, production connection strings, passwords, JWT secrets, or API keys.

The exact database name, connection URI, and environment-specific configuration will be finalized when the service is implemented.

---

## 7. API Development Conventions

* Use versioned REST routes where appropriate, for example `/api/v1/...`.
* Use DTOs for request and response contracts rather than exposing persistence documents directly.
* Validate incoming request data.
* Return consistent HTTP status codes and error response structures.
* Keep controllers focused on HTTP handling; place business rules in service classes.
* Keep database access in repository/data-access classes.
* Do not trust role, price, booking status, porter verification, or availability values supplied by a client.
* Document API contracts before implementing the corresponding Flutter integration.
* Never return passwords, password hashes, tokens, or sensitive identity data in ordinary API responses.
* API request/response examples will be added under `docs/api-contracts/` as features are agreed and implemented.

---

## 8. Security and Verification Principles

* Store passwords using a suitable adaptive password-hashing algorithm; never store plaintext passwords.
* Authenticate protected API requests and enforce role-based authorization on the backend.
* A porter must not become bookable simply by creating an account or uploading an identity document.
* Porter verification and authorization requirements must be confirmed with the relevant railway/operator before real-world launch.
* Protect personal information and restrict access to identity documents.
* Keep secrets outside source control.
* Add audit logging for important administrative and verification actions.
* Design booking and payment operations to handle retries and duplicate requests safely.

---

## 9. Microservices and Kafka

The project direction is microservices with MongoDB and Apache Kafka. These technologies will be introduced incrementally.

* Use synchronous REST communication when a service needs an immediate response.
* Use Kafka for appropriate asynchronous events, such as notifying other services that a booking was created or its status changed.
* Kafka does not automatically guarantee that every failed operation will be retried successfully. Event consumers will need appropriate retry handling, idempotency, failure handling, and (where required) dead-letter topics and an outbox pattern.
* Do not introduce Kafka merely to replace a straightforward request/response API.

---

## 10. Git Workflow

The `main` branch should contain stable, working code. Implement one feature at a time on a feature branch.

Example:

```powershell
git checkout main
git pull origin main
git checkout -b feature/auth-registration
```

After implementing and testing the feature:

```powershell
git status
git add .
git commit -m "feat: implement user registration"
git push -u origin feature/auth-registration
```

Open a Pull Request on GitHub, review the changes and checks, and merge the feature branch into `main` when it is ready.

* Use meaningful, focused commits.
* Do not commit secrets, local IDE state, build output, or generated files that should be ignored.
* For this project, configure Git identity locally inside this repository (`git config user.name` / `git config user.email`). Do not change global Git identity or credentials used for office repositories.

---

## 11. Testing and CI

Each service should include automated tests for its business logic and API behavior. Before merging a feature, run the relevant build and tests locally.

Planned GitHub Actions checks:
* Maven build and tests for backend changes.
* Later, static analysis and additional quality/security checks as appropriate.

*(GitHub Actions CI has not yet been configured. Automatic production deployment is also not configured.)*

---

## 12. Current Project Status

This README describes the backend project direction and setup conventions. It does not mean that all planned services or infrastructure have been implemented.

### Initial Work Checklist

- [ ] Create the Spring Boot `auth-service` project.
- [ ] Open the project in IntelliJ IDEA.
- [ ] Configure and verify the local MongoDB connection.
- [ ] Run the Spring Boot application successfully.
- [ ] Add the initial service to this Git repository.
- [ ] Define and implement registration and login API contracts.
- [ ] Add automated tests.
- [ ] Configure GitHub Actions CI.

---

## 13. Important Project Decisions

* Frontend and backend are maintained in separate GitHub repositories.
* Flutter is used for the Passenger and Porter mobile apps and the Admin web dashboard.
* Backend services use Java 21 and Spring Boot.
* MongoDB is the selected primary database.
* Microservices and Apache Kafka are selected architectural directions and will be implemented step by step.
* Features are developed, integrated, tested, and committed individually.

---

**Project:** Coolie No. 1 | **Repository:** Backend | **Status:** Initial setup in progress