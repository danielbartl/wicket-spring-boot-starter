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

import org.apache.wicket.RuntimeConfigurationType;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.web.servlet.FilterRegistrationBean;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies that the {@code wicket.*} properties set in this example's
 * {@code application.properties} are actually bound and applied to the registered Wicket
 * filter, rather than the starter's built-in defaults.
 * <p>
 * The other tests' cached contexts may hold the configured filter name, since Spring keeps them for
 * the lifetime of the JVM. The starter then adds a suffix, as it does for any second context.
 * </p>
 *
 * @author Daniel Bartl
 */
@SpringBootTest
class WicketPropertiesBindingTest {

	@Autowired
	private FilterRegistrationBean<?> wicketFilterRegistration;

	@Test
	void givenWicketPropertiesInApplicationProperties_whenTheApplicationStarts_thenTheWicketFilterIsRegisteredWithThem() {
		// given: this module's application.properties

		// when: the application starts for this test

		// then: named as configured, with a suffix while another test's context in this JVM holds the name
		assertThat(wicketFilterRegistration.getFilterName()).matches("wicket-example-filter(-\\d+)?");
		assertThat(wicketFilterRegistration.getUrlPatterns()).containsExactly("/*");
		assertThat(wicketFilterRegistration.getInitParameters())
				.containsEntry("configuration", RuntimeConfigurationType.DEVELOPMENT.name());
	}
}
