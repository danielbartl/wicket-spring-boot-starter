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

import dev.jbaby.wicket.springboot.test.WicketTest;
import dev.jbaby.wicket.testkit.WicketTestkit;
import org.apache.wicket.markup.html.basic.Label;
import org.apache.wicket.util.tester.WicketTester;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Import;

import static dev.jbaby.wicket.testkit.locator.Locator.locate;

/**
 * The README's "Finding components by what they are": wicket-testkit, added by the application in
 * test scope, wraps the tester that {@link WicketTest} hands out. The testkit uses the project's
 * own Wicket, so this checks the version the README recommends against the starter's Wicket.
 * <p>
 * The test starter deliberately doesn't bring the testkit; this module adds it for itself.
 * </p>
 *
 * @author Daniel Bartl
 */
@WicketTest
@Import(WicketTesterQuickstartTest.QuickstartConfig.class)
class WicketTestkitCompatibilityTest {

	@Test
	void givenTheQuickstartHomePage_whenTheTestkitLooksForItsLabelByTypeAndId_thenItFindsTheGreeting(
			WicketTester tester) {
		// given
		WicketTestkit kit = WicketTestkit.of(tester);
		tester.startPage(QuickstartHomePage.class);

		// when / then
		kit.assertLabel(locate(Label.class).withId("message"), "Hello from Spring, Wicket!");
	}
}
