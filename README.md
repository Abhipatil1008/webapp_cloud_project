# webappp
# Health Check API

### Overview

The Question We Want to Answer:

How do we detect that a running service instance is unable to handle requests?

### Purpose of the Health Check API:

The Health Check API allows us to monitor the health of the application instance and alert us when something is not working as expected. It prevents sending traffic to unhealthy application instances and automatically replaces or repairs them. This helps improve user experience by not routing requests to unhealthy instances.

### What the Health Check API Monitors:

- Database Connection – Ensures the application is connected to the database or can establish a connection during the health check.

- Downstream API Calls – Ensures dependencies (such as third-party APIs) are reachable and functioning correctly.

### API Specification

Endpoint /healthz 

This endpoint is responsible for performing a health check of the application and database.

#### Behavior:

* Inserts a record into the health_check table.

* Returns HTTP 200 OK if the record is successfully inserted.

* Returns HTTP 503 Service Unavailable if the insert operation fails.

* Adds Cache-Control: no-cache header to prevent response caching.

* Rejects requests with a payload and returns HTTP 400 Bad Request.

* Supports only GET method; all other methods return HTTP 405 Method Not Allowed.
#
# Prerequisites

Before you build and deploy this application, ensure that you have the following installed:

Java 17+

Spring Boot 3.x

Maven 3+

MySQL 8+

Git

Postman or Curl (for testing API calls)

## Build and Deploy Instructions

1. Clone the Repository
2. Configure MySQL Database: Update application.properties file with your database credentials:
3. Build and Run the Application

# 
# GitHub Repository Guidelines

1. Fork and Clone: 
   - Fork the repository under your GitHub namespace.

   - Clone it to your local machine.

1. .gitignore Setup

   - Ensure sensitive or unnecessary files are ignored by adding a .gitignore file. You can use GitHub’s .gitignore templates.
#
# Conclusion

This Health Check API ensures that your application can detect failures and prevent sending traffic to unhealthy instances, improving system reliability and user experience.


## SSL Certificate Setup

For the demo environment, an SSL certificate obtained from Namecheap was manually imported into AWS Certificate Manager.

The following AWS CLI command was used to import the SSL certificate:

```bash
aws acm import-certificate \
  --certificate fileb://demo_abhishekpatil_me.crt \
  --private-key fileb://demo_abhishekpatil_me.key \
  --certificate-chain fileb://demo_abhishekpatil_me.ca-bundle \
  --region us-east-1
  ```

#
## CI/CD Workflow Summary

This project uses GitHub Actions to implement a complete CI/CD pipeline for the HealthCheck API.

The pipeline performs the following steps upon merging a pull request:
- Builds and packages the Spring Boot application into a `.jar`
- Creates a custom AMI using HashiCorp Packer
- Shares the AMI with the demo AWS account
- Creates a new version of the EC2 Launch Template with the latest AMI
- Performs a rolling instance refresh of the Auto Scaling Group
- Waits for all new instances to be healthy before marking the workflow as complete

> **Note:**  *To see the CI/CD pipeline in action, terraform apply should be run using the demo profile. This ensures that the infrastructure is created using an existing launch template that references a pre-built AMI.*

To demonstrate the CI/CD pipeline, a new `/cicd` endpoint was added and merged via PR. Once the workflow completed, the updated endpoint became accessible through the Load Balancer DNS: 
https://demo.abhishekpatil.me/cicd .
This new endpoint is a copy /healthz endpoint.
