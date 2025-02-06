package com.example.healthcheckapi;

import com.example.healthcheckapi.controller.HealthCheckController;
import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.client.AutoConfigureWebClient;
import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.ApplicationContext;
import org.springframework.context.support.AbstractApplicationContext;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.test.annotation.Commit;
import org.springframework.test.web.reactive.server.WebTestClient;

import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.AssertionsForClassTypes.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.utility.DockerImageName;


import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.Duration;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@AutoConfigureWebTestClient
class HealthCheckApiApplicationTests {

	@LocalServerPort
	private int port;

	@Autowired
	private TestRestTemplate restTemplate;
	@Autowired
	private WebTestClient webTestClient;
	@Autowired
	private MockMvc mockMvc;

	private static MySQLContainer<?> mysqlContainer;


	@Autowired
	private HikariDataSource hikariDataSource;



	@Value("${spring.datasource.url}")
	private String dbUrl;

	@Value("${spring.datasource.username}")
	private String dbUsername;

	@Value("${spring.datasource.password}")
	private String dbPassword;
    @Autowired
    private AbstractApplicationContext applicationContext;

	@BeforeAll
	static void startDatabase() {
		System.out.println("Starting MySQL TestContainer...");
		mysqlContainer = new MySQLContainer<>(DockerImageName.parse("mysql:8.0"))
				.withDatabaseName("testdb")
				.withUsername("testuser")
				.withPassword("testpass")
				.waitingFor(Wait.forLogMessage(".*MySQL.*ready for connections.*", 1).withStartupTimeout(Duration.ofMinutes(2)));
		mysqlContainer.start();
		System.out.println("MySQL container started: " + mysqlContainer.getJdbcUrl());
		System.setProperty("spring.datasource.url", mysqlContainer.getJdbcUrl());
		System.setProperty("spring.datasource.username", mysqlContainer.getUsername());
		System.setProperty("spring.datasource.password", mysqlContainer.getPassword());
	}

	@AfterAll
	static void stopDatabase() {
		if (mysqlContainer != null) {
			mysqlContainer.stop();
		}
	}

	private String getBaseUrl() {
		return "http://localhost:" + port + "/healthz";
	}


	@Test
	void testSuccessCase() {
		ResponseEntity<String> response = restTemplate.getForEntity(getBaseUrl(), String.class);

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
		assertThat(response.getHeaders().getCacheControl()).isEqualTo("no-cache, no-store, must-revalidate");
		assertThat(response.getHeaders().getPragma()).contains("no-cache");
		assertThat(response.getHeaders().getFirst("X-Content-Type-Options")).isEqualTo("nosniff");
		assertThat(response.getHeaders().getContentLength()).isEqualTo(0);
	}

	@Test
	void testBadRequestIfPayloadSent() {
		webTestClient.method(HttpMethod.GET)  // Explicitly define GET method
				.uri("/healthz")
				.bodyValue("{\"invalid\": \"data\"}")  // Provide the body
				.exchange()
				.expectStatus().isBadRequest();  // Expect 400 Bad Request
	}

	@Test
	void testMethodNotAllowed() {
		ResponseEntity<String> responsePost = restTemplate.postForEntity(getBaseUrl(), null, String.class);
		ResponseEntity<String> responsePut = restTemplate.exchange(getBaseUrl(), HttpMethod.PUT, null, String.class);
		ResponseEntity<String> responseDelete = restTemplate.exchange(getBaseUrl(), HttpMethod.DELETE, null, String.class);

		assertThat(responsePost.getStatusCode()).isEqualTo(HttpStatus.METHOD_NOT_ALLOWED);
		assertThat(responsePut.getStatusCode()).isEqualTo(HttpStatus.METHOD_NOT_ALLOWED);
		assertThat(responseDelete.getStatusCode()).isEqualTo(HttpStatus.METHOD_NOT_ALLOWED);
	}

	@Test
	void testDatabaseDown() throws Exception {
		mysqlContainer.stop();  // Simulating database down

		mockMvc.perform(get("/healthz"))
				.andExpect(status().isServiceUnavailable());

		mysqlContainer.start();  // Restore the database
	}

	@Test
	void testDatabaseRecovery() throws InterruptedException, SQLException {
		System.out.println("Stopping MySQL container...");
		mysqlContainer.stop(); // Stop MySQL Container
		Thread.sleep(10000);   // Simulate downtime

		System.out.println("Restarting MySQL container...");
		mysqlContainer.start(); // Restart MySQL Container
		Thread.sleep(10000);    // Wait for MySQL to become available

		// Refresh HikariCP Connection Pool
		refreshConnection();

		int attempts = 10;
		int waitTimeMs = 5000; // Wait 5 seconds between each attempt
		boolean success = false;

		for (int i = 0; i < attempts; i++) {
			try {
				ResponseEntity<String> response = restTemplate.getForEntity(getBaseUrl(), String.class);
				System.out.println("Sending GET request to URL: " + getBaseUrl());
				if (response.getStatusCode() == HttpStatus.OK) {
					success = true;
					break;
				}
			} catch (Exception e) {
				System.out.println("Attempt " + (i + 1) + " failed. Retrying...");
				Thread.sleep(waitTimeMs);
			}
		}

		assertThat(success).isTrue(); // Expect at least one successful attempt
	}

	public void refreshConnection() {
		System.out.println("Closing HikariCP connection pool...");
		hikariDataSource.close(); // Close the pool

		// Wait until MySQL is available
		int retries = 0;
		while (!isDatabaseAvailable() && retries < 10) {
			System.out.println("Waiting for MySQL to be ready... Attempt " + (retries + 1));
			retries++;
			try {
				Thread.sleep(5000);  // Wait 5 seconds before retrying
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			}
		}
		if (retries >= 10) {
			System.out.println("Database is not available after 10 retries.");
		} else {
			System.out.println("Database is ready.");
		}

		hikariDataSource = new HikariDataSource();

		hikariDataSource.setJdbcUrl(dbUrl);
		hikariDataSource.setUsername(dbUsername);
		hikariDataSource.setPassword(dbPassword);

		// Set HikariCP pool properties
		hikariDataSource.setMaximumPoolSize(10);
		hikariDataSource.setMinimumIdle(5);
		hikariDataSource.setConnectionTimeout(30000);
		hikariDataSource.setIdleTimeout(600000);
		hikariDataSource.setMaxLifetime(1800000);

		try {
			// Reset the Spring context's datasource bean or trigger a refresh of the datasource
			// Manually inject new datasource if required, or refresh the application context
			applicationContext.getBeanFactory()
					.destroySingletons();

			// Manually set the new DataSource
			applicationContext.getBeanFactory()
					.registerSingleton("dataSource", hikariDataSource);

			hikariDataSource.getConnection().close();
			System.out.println("New database connection established successfully.");
		} catch (SQLException e) {
			e.printStackTrace();
			System.out.println("Failed to establish a new database connection.");
		}
	}

	private boolean isDatabaseAvailable() {
		System.out.println("Reinitializing connection with URL: " + dbUrl);
		System.out.println("Reinitializing connection with username: " + dbUsername);
		System.out.println("Reinitializing connection with password: " + dbPassword);
		try (Connection connection = DriverManager.getConnection(
				dbUrl,
				dbUsername, dbPassword)) {
			return connection.isValid(5);
		} catch (SQLException e) {
			return false;
		}

	}

}


