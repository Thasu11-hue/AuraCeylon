# Aura Ceylon — Sri Lankan Digital Spice Marketplace

Aura Ceylon is a full-stack web application built with **Spring Boot 3**, **Thymeleaf**, **Spring Security**, and **MySQL** that connects Sri Lankan spice farmers, bulk buyers, and retail customers on a single traceable marketplace.

---

## Main Features

- **Role-Based Access & Authentication**: Separate portals and workflows for **Customers**, **Farmers**, **Bulk Buyers**, and **Administrators** powered by Spring Security.
- **Spice Marketplace & Shop**: Browse products, manage shopping carts, place orders, and submit product reviews.
- **Batch Traceability & QR Codes**: Generate and download QR codes (via ZXing) for farmer profiles and harvest batches so buyers can trace spice origins.
- **Bulk Ordering**: Dedicated bulk buyer workflow with admin approval and management.
- **Farmer Management & Issue Reporting**: Farmer onboarding, certification/harvest document uploads, and issue reporting.
- **Customer Support, Complaints & Recalls**: Complaint handling, support tickets, notifications, and admin-managed product recalls.
- **Advertisements & Memberships**: Ad banner management and membership plans.

---

## Technology Stack

- **Backend**: Java 17, Spring Boot 3.2.5 (Spring MVC, Spring Data JPA, Spring Security, Jakarta Bean Validation)
- **Frontend**: Thymeleaf (`thymeleaf-extras-springsecurity6`), HTML/CSS/JS
- **Database**: MySQL 8+ (`mysql-connector-j`)
- **Utilities**: ZXing 3.5.3 (QR code generation), Lombok
- **Build Tool**: Maven (`mvnw` / `mvnw.cmd`)

---

## Project Structure

```text
auraceylon/
├── src/
│   ├── main/
│   │   ├── java/com/auraceylon/auraceylon/
│   │   │   ├── config/          # Security, web, and application configuration
│   │   │   ├── controller/      # MVC & REST controllers (Admin, Auth, Batch, Shop, Trace, etc.)
│   │   │   ├── dto/             # Data Transfer Objects
│   │   │   ├── entity/          # JPA entities
│   │   │   ├── repository/      # Spring Data JPA repositories
│   │   │   └── service/         # Business logic services
│   │   └── resources/
│   │       ├── static/          # CSS, JS, images, and static assets
│   │       ├── templates/       # Thymeleaf HTML templates
│   │       └── application.properties.example
│   └── test/                    # Unit and integration tests
├── pom.xml
├── mvnw / mvnw.cmd
└── .gitignore
```

---

## Installation & Setup

### Prerequisites

- **Java Development Kit (JDK) 17** or higher
- **MySQL 8.0+**
- **Maven** (or use the included `./mvnw` / `mvnw.cmd` wrapper)

### Database Configuration

1. Ensure your MySQL server is running on `localhost:3306`.
2. Copy the example configuration file:
   ```bash
   cp src/main/resources/application.properties.example src/main/resources/application.properties
   ```
   *(On Windows PowerShell: `Copy-Item src\main\resources\application.properties.example src\main\resources\application.properties`)*
3. Open `src/main/resources/application.properties` and update your MySQL credentials:
   ```properties
   spring.datasource.username=your_mysql_username
   spring.datasource.password=your_mysql_password
   ```
   The `aura_ceylon` database will be created automatically on startup (`createDatabaseIfNotExist=true`), and Hibernate (`ddl-auto=update`) will initialize the schema.

### Running the Application

From the `auraceylon/` directory:

- **Windows**:
  ```powershell
  .\mvnw.cmd spring-boot:run
  ```
- **macOS / Linux**:
  ```bash
  ./mvnw spring-boot:run
  ```

Once started, the application will be available at `http://localhost:8080`.

---

## Contributors & Ownership

- **Thasuri Samadhi** (`it24103770@my.sliit.lk`) — Project Author & Contributor
