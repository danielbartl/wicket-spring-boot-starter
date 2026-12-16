package com.example.secured;

import dev.jbaby.wicket.springboot.test.WicketTest;
import dev.jbaby.wicket.testkit.WicketTestkit;
import org.apache.wicket.util.tester.WicketTester;
import org.junit.jupiter.api.Test;

/**
 * With Spring Security, the starter installs Wicket's resource isolation, which judges where a
 * page's form submits and link clicks come from by the browser's Fetch Metadata headers. A
 * {@code WicketTester} sends none, so it needs wicket-testkit's {@code sameOrigin()}.
 */
@WicketTest
class FormPageTest {

	@Test
	void givenAPlainTester_whenTheFormIsSubmitted_thenWicketsResourceIsolationRefusesItWith403(WicketTester tester) {
		// given
		WicketTestkit kit = WicketTestkit.of(tester);
		tester.startPage(FormPage.class);

		// when
		tester.newFormTester("form").submit();

		// then
		kit.assertStatus(403);
	}

	@Test
	void givenATesterOnTheSameOrigin_whenTheFormIsSubmitted_thenTheNextPageRenders(WicketTester tester) {
		// given
		WicketTestkit.of(tester).sameOrigin();
		tester.startPage(FormPage.class);

		// when
		tester.newFormTester("form").submit();

		// then
		tester.assertRenderedPage(DonePage.class);
	}
}
