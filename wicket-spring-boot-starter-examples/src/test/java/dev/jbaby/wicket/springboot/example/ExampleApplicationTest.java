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

import dev.jbaby.wicket.springboot.DefaultWebApplication;
import org.apache.wicket.protocol.http.WebApplication;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The example application, which has no Wicket application of its own, starts with the starter's.
 *
 * @author Daniel Bartl
 */
@SpringBootTest
class ExampleApplicationTest {

	@Autowired
	private WebApplication webApplication;

	@Test
	void whenTheExampleApplicationStarts_thenItRunsTheStartersDefaultApplication() {
		// when: the application starts for this test

		// then
		assertThat(webApplication).isInstanceOf(DefaultWebApplication.class);
	}
}
