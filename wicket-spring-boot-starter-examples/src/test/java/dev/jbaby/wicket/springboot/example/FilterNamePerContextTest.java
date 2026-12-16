/*
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package dev.jbaby.wicket.springboot.example;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import org.apache.wicket.protocol.http.WebApplication;
import org.junit.jupiter.api.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Configuration;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Wicket keeps its applications in a JVM-wide registry keyed by the filter's name, and Spring keeps
 * test contexts cached for the lifetime of the JVM. Each context that starts a servlet container
 * therefore needs a name no running context holds, while the name has to stay the same from one
 * run to the next and on every node: it names the Wicket session's attributes and the page store.
 * <p>
 * The starter keeps the configured name and adds a suffix only while another context in the same
 * JVM holds it.
 * </p>
 *
 * @author Daniel Bartl
 */
class FilterNamePerContextTest {

	@Test
	void givenARunningContext_whenASecondOneStartsWithTheSameConfiguredName_thenBothServePagesUnderDifferentNames()
			throws Exception {
		// given
		try (ConfigurableApplicationContext first = start()) {
			String configured = first.getEnvironment().getProperty("wicket.filter-name");

			// when
			try (ConfigurableApplicationContext second = start()) {

				// then
				assertThat(applicationName(first)).isEqualTo(configured);
				assertThat(applicationName(second)).startsWith(configured + "-");
				assertThat(homePage(first)).contains("Wicket Spring Boot Starter");
				assertThat(homePage(second)).contains("Wicket Spring Boot Starter");
			}
		}
	}

	@Test
	void givenAContextThatHasClosed_whenANewOneStarts_thenItGetsTheClosedOnesName() {
		// given
		String closedName;
		try (ConfigurableApplicationContext first = start()) {
			closedName = applicationName(first);
		}

		// when
		try (ConfigurableApplicationContext restarted = start()) {

			// then
			assertThat(applicationName(restarted)).isEqualTo(closedName);
		}
	}

	/**
	 * Starts a context with a filter name of this test's own: the cached contexts of other test
	 * classes in this JVM may still hold the examples' configured one.
	 */
	private static ConfigurableApplicationContext start() {
		return new SpringApplicationBuilder(BareApplication.class)
				.web(WebApplicationType.SERVLET)
				.properties("server.port=0")
				.run("--wicket.filter-name=filter-name-per-context");
	}

	/** The name of the running Wicket application, which names its sessions' attributes and page store. */
	private static String applicationName(ConfigurableApplicationContext context) {
		return context.getBean(WebApplication.class).getName();
	}

	private static String homePage(ConfigurableApplicationContext context) throws Exception {
		String port = context.getEnvironment().getProperty("local.server.port");
		HttpResponse<String> response = HttpClient.newBuilder()
				.followRedirects(HttpClient.Redirect.NORMAL)
				.build()
				.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/")).build(),
						HttpResponse.BodyHandlers.ofString());
		assertThat(response.statusCode()).isEqualTo(200);
		return response.body();
	}

	/** The starter alone, with its default page; not picked up by the other tests' scanning. */
	@Configuration(proxyBeanMethods = false)
	@EnableAutoConfiguration
	static class BareApplication {
	}
}
