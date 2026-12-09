# FINDit – Hostel Finder

FINDit is a full-stack Hostel Finder application designed to help users discover, search, and evaluate hostels through a simple web interface.

## Tech Stack

**Backend**
- Java 21
- Spring Boot
- Spring Security
- Spring Data JPA / Hibernate
- MySQL
- JWT Authentication
- BCrypt Password Hashing
- Maven
- Swagger / OpenAPI

**Frontend**
- React
- Vite
- JavaScript
- CSS
- Axios

## Features

- User registration and login
- JWT-based authentication
- Role-based authorization
- Hostel creation, updating and deletion
- Hostel search and filtering
- Pagination and sorting
- Hostel reviews and ratings
- Favorites management
- Input validation
- Global exception handling
- Ownership-based access control
- RESTful API architecture

## Project Structure

```text
FINDit/
│
├── hostel-finder-backend/
│   ├── src/
│   ├── pom.xml
│   └── .gitignore
│
├── hostel-finder-frontend/
│   ├── src/
│   ├── public/
│   ├── package.json
│   └── .gitignore
│
├── .gitignore
└── README.md
```

## Prerequisites

- Java 21
- Maven
- Node.js and npm
- MySQL
- Git

## Backend Setup

1. Navigate to the backend directory.

```bash
cd hostel-finder-backend
```

2. Create a MySQL database named `hostelfinder`.

3. Configure the following environment variables:

```text
DB_URL=jdbc:mysql://localhost:3306/hostelfinder
DB_USERNAME=root
DB_PASSWORD=your_database_password
JWT_SECRET=your_secure_jwt_secret
SERVICE_TOKEN_SECRET=another_long_random_secret_different_from_jwt_secret
JWT_EXPIRATION=86400000
```

4. Start the Spring Boot application using Maven:

```bash
./mvnw spring-boot:run
```

On Windows PowerShell:

```powershell
.\mvnw.cmd spring-boot:run
```

Backend runs on:

`http://localhost:8080`

## Frontend Setup

1. Open another terminal.

2. Navigate to the frontend directory.

```bash
cd hostel-finder-frontend
```

3. Install dependencies.

```bash
npm install
```

4. Start the development server.

```bash
npm run dev
```

Frontend runs on:

`http://localhost:5173`

The frontend uses `http://localhost:8080` as its default backend API URL. You can override it using `VITE_API_BASE_URL`.

## API Documentation

Swagger UI is configured at:

`http://localhost:8080/swagger-ui.html`

## Security

- Passwords are hashed using BCrypt.
- Authentication uses JWT.
- Sensitive configuration is supplied through environment variables.
- Database credentials and JWT secrets should never be committed to version control.

## Project Status

Developed as a full-stack project to explore backend development, REST APIs, authentication, database management and frontend-backend integration.

## Author

Shreyansh R Nagar