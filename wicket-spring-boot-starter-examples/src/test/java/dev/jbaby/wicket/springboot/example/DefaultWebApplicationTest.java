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

import org.apache.wicket.protocol.http.WebApplication;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Configuration;
import dev.jbaby.wicket.springboot.DefaultWebApplication;
import dev.jbaby.wicket.springboot.WicketAutoConfiguration;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Without a Wicket application of its own, an application runs the starter's default one.
 *
 * @author Daniel Bartl
 */
@SpringBootTest(classes = DefaultWebApplicationTest.TestConfig.class)
class DefaultWebApplicationTest {

	/** The starter's auto-configuration and nothing else. */
	@Configuration
	@ImportAutoConfiguration(WicketAutoConfiguration.class)
	static class TestConfig {
	}

	@Autowired
	private WebApplication webApplication;

	@Test
	void givenNoWicketApplicationOfItsOwn_whenTheApplicationStarts_thenTheStartersDefaultApplicationRuns() {
		// given: TestConfig, without a WebApplication bean

		// when: the application starts for this test

		// then
		assertThat(webApplication).isInstanceOf(DefaultWebApplication.class);
	}
}
