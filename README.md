from pathlib import Path

content = """<div align="center">

# 💬 Connectly
### Real-Time Chat Application

**Connect • Communicate • Connectly**

A full-stack chat application built with **Java, Spring Boot, React.js, and MySQL**, featuring email OTP verification and real-time messaging.

![Java](https://img.shields.io/badge/Java-17%2B-orange?logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-Backend-6DB33F?logo=springboot&logoColor=white)
![React](https://img.shields.io/badge/React-Frontend-61DAFB?logo=react&logoColor=black)
![MySQL](https://img.shields.io/badge/MySQL-Database-4479A1?logo=mysql&logoColor=white)
![Maven](https://img.shields.io/badge/Maven-Build-C71A36?logo=apachemaven&logoColor=white)

</div>

---

## 📌 About Connectly

Connectly is a web-based real-time chat application designed to make online communication simple and secure. Users can register, verify their email using an OTP, authenticate securely, and communicate with other users through messaging.

The project brings together a **React.js frontend**, a **Java Spring Boot backend**, and a **MySQL database**.

## ✨ Key Features

- 🔐 **Email OTP Verification** – Verify user email addresses during registration.
- 👤 **User Authentication** – Registration and login functionality.
- 🛡️ **Secure Backend** – Spring Boot and Spring Security-based application structure.
- 💬 **Real-Time Messaging** – Supports real-time communication between users.
- 🗄️ **Database Integration** – Stores application data using MySQL.
- 🔗 **REST APIs** – Connects the frontend and backend.

## 🧰 Tech Stack

| Area | Technologies |
|---|---|
| Frontend | React.js, HTML, CSS, JavaScript |
| Backend | Java, Spring Boot, Spring Security |
| Persistence | Spring Data JPA, Hibernate, JDBC |
| Database | MySQL |
| API & Testing | REST API, Postman |
| Build Tool | Maven |
| Version Control | Git, GitHub |

## 🏗️ Project Structure

The repository contains frontend and backend components. Adjust the folder names below if your actual repository uses a different structure.

```text
Connectly/
├── Frontend/
│   ├── src/
│   └── package.json
│
├── Backend/
│   ├── src/
│   │   └── main/
│   └── pom.xml
│
└── README.md
```

## 🚀 Getting Started

### Prerequisites

Make sure you have these installed:

- Java (use the version configured in the backend project)
- Maven
- Node.js and npm
- MySQL
- Git

### 1. Clone the repository

```bash
git clone https://github.com/DEVADHARSHINIS07/Connectly.git
cd Connectly
```

### 2. Configure the database

1. Start your MySQL server.
2. Create the database used by the backend.
3. Update the database URL, username, and password in the backend configuration.
4. Configure email/OTP settings required by the application.

> **Security tip:** Never commit database passwords, email credentials, OTP secrets, JWT secrets, or API keys. Keep sensitive values in environment variables or a local configuration file excluded from Git.

### 3. Run the backend

Open the backend project directory:

```bash
cd Backend
mvn spring-boot:run
```

### 4. Run the frontend

Open a new terminal and move to the frontend directory:

```bash
cd Frontend
npm install
npm run dev
```

Follow the local URL printed by the frontend development server.

## 🧪 API Testing

Use **Postman** to test the backend REST API endpoints during development.

## 🎯 Project Objective

The objective of Connectly is to develop a secure, user-friendly communication platform and gain practical experience in full-stack application development, REST API integration, authentication, database connectivity, and real-time messaging.

## 👩‍💻 Developer

**Developed by:** Devadharshini

**Project:** Connectly – Real-Time Chat Application

---

<div align="center">

### ⭐ If you find this project interesting, consider giving it a star!

**Built with ❤️ using Java, Spring Boot, React.js, and MySQL**

</div>
"""

path = Path("/mnt/data/README.md")
path.write_text(content, encoding="utf-8")
print(f"Updated attractive README: {path} ({path.stat().st_size} bytes)")
