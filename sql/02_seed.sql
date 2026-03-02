INSERT INTO users (username, email, password, created_at)
VALUES ('Flavio Trettenero', 'admin@aulab.it', '$2a$10$hE9T/rUlvZY0M5Ecj29/VOKUntlz3hye6AlUo0lS0MT2RRkcAHjim', NOW());

INSERT INTO roles (name) VALUES
('ROLE_ADMIN'),
('ROLE_WRITER'),
('ROLE_REVISOR'),
('ROLE_USER');

INSERT INTO users_roles (user_id, role_id)
SELECT u.id, r.id
FROM users u, roles r
WHERE u.email='admin@aulab.it'
AND r.name IN ('ROLE_ADMIN','ROLE_WRITER','ROLE_REVISOR');

INSERT INTO categories (name) VALUES
('Tech'),
('Web Development'),
('AI'),
('Career'),
('Programming'),
('Tutorial');

INSERT INTO articles
(title, subtitle, body, publish_date, user_id, category_id)
VALUES

(
'Building a Fullstack Application with Spring Boot and Angular',
'A modern architecture for scalable web applications',

'This project demonstrates how to build a modern fullstack application using Spring Boot and Angular.

The backend exposes a REST API secured with JWT authentication and role-based authorization.

The frontend is a Single Page Application developed with Angular and Bootstrap.

Images are stored using object storage compatible with Amazon S3.

The goal of this project is to demonstrate a clean architecture suitable for real production environments.',

CURDATE(),

1,

(SELECT id FROM categories WHERE name='Web Development')
),


(
'JWT Authentication in Spring Boot',
'Implementing secure authentication for REST APIs',

'JWT authentication allows stateless security in modern web applications.

This project uses Spring Security together with a custom JWT filter.

Authentication tokens are generated at login and validated for every request.

This approach makes the backend scalable and suitable for SPA applications.',

CURDATE(),

1,

(SELECT id FROM categories WHERE name='Programming')
),


(
'Designing a REST API',
'Best practices for backend architecture',

'REST APIs should follow consistent naming conventions and predictable structures.

This backend uses DTO objects to separate persistence models from API responses.

Controllers expose clean endpoints and services contain business logic.

This structure makes the project maintainable and production ready.',

CURDATE(),

1,

(SELECT id FROM categories WHERE name='Programming')
),


(
'Angular Single Page Applications',
'Building responsive frontends with Angular',

'The frontend of this project is implemented as a Single Page Application.

Angular routing allows seamless navigation without reloading the page.

HTTP interceptors automatically attach the JWT token to every request.

Bootstrap provides a responsive and clean user interface.',

CURDATE(),

1,

(SELECT id FROM categories WHERE name='Web Development')
),


(
'Deploying a Fullstack Application',
'From development to production',

'A production-ready application requires environment configuration, secure storage and proper deployment strategies.

This project supports object storage and environment configuration.

The architecture is ready to be deployed on cloud platforms.',

CURDATE(),

1,

(SELECT id FROM categories WHERE name='Career')
);