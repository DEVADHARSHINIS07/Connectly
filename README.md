# 💬 CONNECTLY

### ✨ Stay Connected. Chat Freely. Connect Instantly.

![Project](https://img.shields.io/badge/Project-Connectly-blueviolet?style=for-the-badge)
![Java](https://img.shields.io/badge/Java-17-orange?style=for-the-badge&logo=openjdk)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.x-brightgreen?style=for-the-badge&logo=springboot)
![React](https://img.shields.io/badge/React-JavaScript-blue?style=for-the-badge&logo=react)
![MySQL](https://img.shields.io/badge/MySQL-Database-blue?style=for-the-badge&logo=mysql)

**A Secure & Real-Time Messaging Application**

---

## 🌟 About The Project

**Connectly** is a modern Real-Time Chat Application designed to make communication simple, secure, and seamless.

The application allows users to register, verify their email through OTP authentication, and communicate with other users through an intuitive messaging platform.

Built using **React.js, Java, Spring Boot, and MySQL**, Connectly focuses on secure authentication, efficient backend development, and reliable database integration.

## 🎯 Project Vision

To build a secure, user-friendly, and scalable communication platform that connects people through real-time messaging.

## ✨ Key Features

| Feature | Description |
|---|---|
| 👤 User Registration | Register with personal details |
| 📧 OTP Verification | Verify email using OTP |
| 🔐 Secure Authentication | Secure user login |
| 🗄️ Database Integration | Store user information in MySQL |
| ⚡ REST APIs | Backend communication through REST APIs |
| 💬 Real-Time Chat | Planned instant messaging |
| 👥 Group Chat | Planned group communication |
| 🟢 User Status | Planned online/offline status |

## 🛠️ Tech Stack

### 🎨 Frontend
- HTML5
- CSS3
- JavaScript
- React.js

### ⚙️ Backend
- Java
- Spring Boot
- Spring Security
- Spring Data JPA
- Hibernate
- JDBC
- RESTful APIs

### 🗄️ Database
- MySQL

### 🔧 Development Tools
- Git & GitHub
- Postman
- Maven
- Docker
- Jenkins
- Visual Studio Code
- IntelliJ IDEA

---

## 🏗️ System Architecture

```text
              USER
                |
                v
       +------------------+
       |  REACT FRONTEND  |
       |  HTML / CSS / JS |
       +------------------+
                |
             REST API
                |
                v
       +------------------+
       |  SPRING BOOT     |
       |  JAVA BACKEND    |
       |------------------|
       | Spring Security  |
       | Spring Data JPA  |
       | Hibernate        |
       | REST Controllers |
       +------------------+
                |
                v
       +------------------+
       |  MYSQL DATABASE  |
       |------------------|
       | User Information |
       | Verification Data|
       | Chat Data        |
       +------------------+
```

## 📧 OTP Authentication Workflow

```text
       User Registration
              |
              v
       Enter User Details
              |
              v
       Backend Validation
             
