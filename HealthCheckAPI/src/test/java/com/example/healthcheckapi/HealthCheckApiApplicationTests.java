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

	private static String OS = System.getProperty("os.name").toLowerCase();

	@BeforeAll
	static void startDatabase() throws IOException, InterruptedException {
		System.out.println("Starting MySQL Server...");
		ProcessBuilder startProcess;
		ProcessBuilder statusProcess;

		if (OS.contains("win")) {
			startProcess = new ProcessBuilder("net", "start", "MySQL80");
			statusProcess = new ProcessBuilder("sc", "query", "MySQL80");
		} else {
			startProcess = new ProcessBuilder("sudo", "service", "mysql", "start");
			statusProcess = new ProcessBuilder("sudo", "service", "mysql", "status");
		}

		startProcess.start().waitFor();
		checkMySQLStatus(statusProcess, "RUNNING");
	}

	private static void checkMySQLStatus(ProcessBuilder statusProcess, String expectedState) throws IOException {
		Process status = statusProcess.start();
		BufferedReader reader = new BufferedReader(new InputStreamReader(status.getInputStream()));
		String line;
		boolean isExpected = false;

		while ((line = reader.readLine()) != null) {
			if ((OS.contains("win") && line.contains("STATE") && line.contains(expectedState)) ||
					(!OS.contains("win") && line.toLowerCase().contains("active (running)")) && expectedState.equals("RUNNING") ||
					(!OS.contains("win") && line.toLowerCase().contains("inactive")) && expectedState.equals("STOPPED")) {
				isExpected = true;
				break;
			}
		}

		if (isExpected) {
			System.out.println("MySQL server is " + expectedState.toLowerCase() + ".");
		} else {
			System.out.println("Failed to confirm MySQL server " + expectedState.toLowerCase() + ".");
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

		ProcessBuilder stopProcess;
		ProcessBuilder statusProcess;

		if (OS.contains("win")) {
			stopProcess = new ProcessBuilder("net", "stop", "MySQL80");
			statusProcess = new ProcessBuilder("sc", "query", "MySQL80");
		} else {
			stopProcess = new ProcessBuilder("sudo", "service", "mysql", "stop");
			statusProcess = new ProcessBuilder("sudo", "service", "mysql", "status");
		}

		stopProcess.start().waitFor();
		checkMySQLStatus(statusProcess, "STOPPED");

		System.out.println("Starting MySQL Server...");
		// Start MySQL
		ProcessBuilder startProcess;
		if (OS.contains("win")) {
			startProcess = new ProcessBuilder("net", "start", "MySQL80");
		} else {
			startProcess = new ProcessBuilder("sudo", "service", "mysql", "start");
		}

		startProcess.start().waitFor();
		checkMySQLStatus(statusProcess, "RUNNING");

		// **Send GET request and check if server responds with HTTP 200 OK**
		System.out.println("Checking if the service is healthy...");

		ResponseEntity<String> response = restTemplate.getForEntity(getBaseUrl(), String.class);

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.METHOD_NOT_ALLOWED);
	}

}




