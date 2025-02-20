package com.example.healthcheckapi;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;

import org.springframework.boot.test.context.SpringBootTest;

import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;

import org.springframework.http.*;

import org.springframework.test.web.reactive.server.WebTestClient;

import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.AssertionsForClassTypes.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;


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

	@BeforeAll
	static void startDatabase() throws IOException, InterruptedException {
		System.out.println("Starting MySQL Server...");

		ProcessBuilder startProcess = new ProcessBuilder(
				"cmd.exe", "/c", "net start MySQL80"
		);
		startProcess.start().waitFor(); // Start MySQL
		ProcessBuilder statusProcess = new ProcessBuilder("cmd.exe", "/c", "sc query MySQL80");
		Process status = statusProcess.start();
		BufferedReader reader = new BufferedReader(new InputStreamReader(status.getInputStream()));
		String line;
		boolean isStopped = false;
		while ((line = reader.readLine()) != null) {
			// Look for "STATE" in the output to check if service is running
			if (line.contains("STATE") && line.contains("RUNNING")) {
				isStopped = true;
				break;
			}
		}

		// Print the status
		if (isStopped) {
			System.out.println("MySQL server started.");
		} else {
			System.out.println("Failed to start MySQL server.");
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

	/*@Test
	void testDatabaseDown() throws Exception {
		//mysqlContainer.stop();  // Simulating database down
		System.out.println("Stopping MySQL Server...");

		ProcessBuilder stopProcess = new ProcessBuilder(
				"cmd.exe", "/c", "net stop MySQL80"
		);
		stopProcess.start().waitFor();
		ProcessBuilder statusProcess = new ProcessBuilder("cmd.exe", "/c", "sc query MySQL80");
		Process status = statusProcess.start();
		BufferedReader reader = new BufferedReader(new InputStreamReader(status.getInputStream()));
		String line;
		boolean isStopped = false;
		while ((line = reader.readLine()) != null) {
			// Look for "STATE" in the output to check if service is running
			if (line.contains("STATE") && line.contains("STOPPED")) {
				isStopped = true;
				break;
			}
		}

		// Print the status
		if (isStopped) {
			System.out.println("MySQL server stopped.");
		} else {
			System.out.println("Failed to stop MySQL server.");
		}

		mockMvc.perform(get("/healthz"))
				.andExpect(status().isServiceUnavailable());

		//mysqlContainer.start();  // Restore the database
		ProcessBuilder startProcess = new ProcessBuilder("cmd.exe", "/c", "net start MySQL80");
		startProcess.start().waitFor();
		System.out.println("MySQL server restarted.");
	}*/

	@Test
	void testDatabaseRecovery() throws InterruptedException,IOException {
		System.out.println("Stopping MySQL Server...");

		// Stop MySQL server
		ProcessBuilder stopProcess = new ProcessBuilder("cmd.exe", "/c", "net stop MySQL80");
		stopProcess.start().waitFor();

		// Check if MySQL server stopped
		ProcessBuilder statusProcess = new ProcessBuilder("cmd.exe", "/c", "sc query MySQL80");
		Process status = statusProcess.start();
		BufferedReader reader = new BufferedReader(new InputStreamReader(status.getInputStream()));
		String line;
		boolean isStopped = false;
		while ((line = reader.readLine()) != null) {
			if (line.contains("STATE") && line.contains("STOPPED")) {
				isStopped = true;
				break;
			}
		}

		// Print the status of MySQL server
		if (isStopped) {
			System.out.println("MySQL server stopped.");
		} else {
			System.out.println("Failed to stop MySQL server.");
		}

		// Restarting MySQL server
		System.out.println("Starting MySQL Server...");
		ProcessBuilder startProcess = new ProcessBuilder("cmd.exe", "/c", "net start MySQL80");
		startProcess.start().waitFor();
		System.out.println("MySQL server started.");

		// Check if MySQL server is running after restart
		ProcessBuilder statusProcess2 = new ProcessBuilder("cmd.exe", "/c", "sc query MySQL80");
		Process status2 = statusProcess2.start();
		BufferedReader reader2 = new BufferedReader(new InputStreamReader(status2.getInputStream()));
		boolean isRunning = false;
		while ((line = reader2.readLine()) != null) {
			if (line.contains("STATE") && line.contains("RUNNING")) {
				isRunning = true;
				break;
			}
		}

		// Print the status of MySQL server after restart
		if (isRunning) {
			System.out.println("MySQL server restarted.");
		} else {
			System.out.println("Failed to restart MySQL server.");
		}
	}


}




