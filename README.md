💬 CONNECTLY

✨ Stay Connected. Chat Freely. Connect Instantly.







A Secure & Real-Time Messaging Application

🌟 About The Project

Connectly is a modern Real-Time Chat Application designed to make communication simple, secure, and seamless.

The application aims to provide users with a platform where they can register, verify their email through OTP authentication, log in securely, and communicate with other users through real-time messaging.

Built using React.js, Java, Spring Boot, and MySQL, Connectly focuses on secure authentication, efficient backend development, and reliable database integration.

The project follows a full-stack architecture that connects the frontend, backend, and database to deliver a smooth communication experience.

🎯 Project Vision

To develop a secure, user-friendly, and scalable communication platform that allows users to connect and exchange messages instantly.

🎯 Project Objectives

Develop a modern real-time messaging application.

Implement secure user registration and authentication.

Provide email verification using OTP.

Integrate frontend and backend through REST APIs.

Store and manage user information using MySQL.

Implement real-time communication using WebSocket.

Build a scalable and maintainable application architecture.

✨ Key Features

✅ Implemented Features

Feature

Description

👤 User Registration

Register using name, email, phone, and password

📧 OTP Generation

Generate OTP for email verification

✉️ Email Integration

Send OTP through Gmail SMTP

🔐 Email Verification

Verify users through email OTP

🗄️ Database Integration

Store user information in MySQL

⚡ REST APIs

Handle backend operations using REST APIs

🚀 Planned Features

Feature

Description

🔑 Secure Login

Authenticate registered users

🛡️ JWT Authentication

Secure API access using JWT

💬 One-to-One Chat

Send and receive messages instantly

👥 Group Chat

Communicate with multiple users

🟢 Online/Offline Status

Display user availability

✔️ Message Status

Sent, delivered, and read indicators

📎 File Sharing

Share images and documents

🔔 Notifications

Receive new message notifications

💬 Chat History

Access previous conversations

🛠️ Tech Stack

🎨 Frontend Technologies

HTML5

CSS3

JavaScript

React.js

⚙️ Backend Technologies

Java

Spring Boot

Spring Security

Spring Data JPA

Hibernate

JDBC

RESTful APIs

🗄️ Database

MySQL

📧 Email Service

Gmail SMTP

OTP-based Email Verification

🔧 Development Tools

Git

GitHub

Postman

Maven

Docker

Jenkins

Visual Studio Code

IntelliJ IDEA

🏗️ System Architecture

Connectly follows a three-layer architecture consisting of the frontend, backend, and database.

                  USER
                    |
                    v
          +---------------------+
          |   REACT FRONTEND    |
          |                     |
          | HTML / CSS / JS     |
          | React Components    |
          +---------------------+
                    |
                    |
              REST API / HTTP
                    |
                    v
          +---------------------+
          |   SPRING BOOT       |
          |    JAVA BACKEND     |
          |---------------------|
          | Controller Layer    |
          | Service Layer       |
          | Repository Layer    |
          | Spring Security     |
          | Spring Data JPA     |
          +---------------------+
                    |
                    v
          +---------------------+
          |   MYSQL DATABASE    |
          |---------------------|
          | User Information    |
          | OTP Verification    |
          | Chat Messages       |
          +---------------------+

📧 OTP Authentication Workflow

Connectly implements email-based OTP verification to validate user email addresses during registration.

          USER REGISTRATION
                  |
                  v
          Enter User Details
                  |
                  v
          Backend Validation
                  |
                  v
          Save User in MySQL
                  |
                  v
          Generate Email OTP
                  |
                  v
          Send OTP using Gmail SMTP
                  |
                  v
          User Receives OTP
                  |
                  v
          Enter OTP
                  |
                  v
          Backend OTP Validation
                  |
                  v
          Email Verification Success

🔐 Security

Security is an important part of the Connectly application.

The project uses or plans to use the following security mechanisms:

Email OTP verification.

Password encryption using secure hashing.

Spring Security for authentication and authorization.

JWT-based authentication for protected APIs.

Input validation to prevent invalid data.

Secure management of application credentials.

📂 Project Structure

Connectly/
│
├── Backend/
│   └── connectly/
│       │
│       ├── src/
│       │   └── main/
│       │       │
│       │       ├── java/
│       │       │   └── com/connectly/
│       │       │
│       │       └── resources/
│       │           └── application.properties
│       │
│       └── pom.xml
│
├── Frontend/
│   │
│   ├── src/
│   ├── public/
│   ├── package.json
│   └── index.html
│
└── README.md

📡 API Integration

Connectly uses RESTful APIs to enable communication between the frontend and backend.

Postman is used to test and validate API requests and responses.

Current API Operations

User Registration

Email OTP Verification

Planned API Operations

User Login

User Authentication

User Profile Management

Chat Management

Message Management

Group Management

💬 Real-Time Communication

Real-time messaging is a major planned component of Connectly.

WebSocket technology will be used to establish persistent communication between users.

Planned Messaging Workflow

       USER A
          |
          v
     Send Message
          |
          v
     WebSocket Server
          |
          v
     Message Processing
          |
          v
     USER B
          |
          v
     Receive Message

🔮 Future Enhancements

💬 One-to-One Real-Time Messaging

👥 Group Chat Functionality

🟢 Live Online/Offline Status

📎 Image and Document Sharing

✔️ Message Delivery and Read Receipts

🔔 Instant Message Notifications

🔒 Advanced Security Features

🐳 Docker Containerization

⚙️ Jenkins CI/CD Integration

☁️ Cloud Deployment

🎓 Learning Outcomes

This project provides practical experience in:

Full Stack Web Application Development.

Java and Spring Boot Backend Development.

React.js Frontend Development.

REST API Development and Integration.

MySQL Database Design and Integration.

Email OTP Authentication.

Secure Application Development.

Git and GitHub Version Control.

Software Development and Deployment.

👩‍💻 Developer

DHARSHINI

Aspiring Full Stack Java Developer

Passionate about learning new technologies and building real-world applications.

⭐ Support

If you find this project interesting, don't forget to give it a ⭐ on GitHub!

Your support and feedback are always appreciated.

💜 CONNECTLY

Stay Connected. Stay Together.

Building connections through technology.

Made with ❤️ using Java, Spring Boot, React.js & MySQL.
