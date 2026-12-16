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
package dev.jbaby.wicket.springboot;

import org.apache.wicket.request.resource.PackageResourceReference;
import org.apache.wicket.util.tester.WicketTester;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The starter's default application, which runs when an application has no Wicket application of
 * its own: a single home page that tells the developer the starter works.
 *
 * @author Daniel Bartl
 */
class DefaultWebApplicationTest {

	private WicketTester tester;

	@BeforeEach
	void startTheDefaultApplication() {
		tester = new WicketTester(new DefaultWebApplication());
	}

	@AfterEach
	void destroyTheApplication() {
		tester.destroy();
	}

	@Test
	void whenTheRootIsRequested_thenTheDefaultHomePageRenders() {
		// when
		tester.executeUrl("");

		// then
		tester.assertRenderedPage(DefaultHomePage.class);
	}

	@Test
	void whenTheHomePageRenders_thenItShowsTheWicketVersion() {
		// when
		tester.startPage(DefaultHomePage.class);

		// then
		assertThat(visibleText()).containsPattern("Apache Wicket \\d+\\.\\d+");
	}

	@Test
	void whenTheHomePageRenders_thenItLinksItsStylesheetAndMarkAsPackageResources() {
		// when
		tester.startPage(DefaultHomePage.class);

		// then
		assertThat(tester.getLastResponseAsString())
				.contains("wicket/resource/dev.jbaby.wicket.springboot.DefaultHomePage/style")
				.contains("wicket/resource/dev.jbaby.wicket.springboot.DefaultHomePage/mark")
				.doesNotContain("href=\"style.css\"")
				.doesNotContain("src=\"mark.svg\"");
	}

	@Test
	void whenTheStylesheetIsRequested_thenItIsServed() {
		// when
		tester.startResourceReference(new PackageResourceReference(DefaultHomePage.class, "style.css"));

		// then
		assertThat(tester.getLastResponse().getStatus()).isEqualTo(200);
	}

	@Test
	void whenTheMarkIsRequested_thenItIsServed() {
		// when
		tester.startResourceReference(new PackageResourceReference(DefaultHomePage.class, "mark.svg"));

		// then
		assertThat(tester.getLastResponse().getStatus()).isEqualTo(200);
	}

	private String visibleText() {
		return tester.getLastResponseAsString().replaceAll("<[^>]+>", "");
	}
}
