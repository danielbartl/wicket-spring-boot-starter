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
package dev.jbaby.wicket.springboot.security;

import org.apache.wicket.Component;
import org.apache.wicket.Page;
import org.apache.wicket.ThreadContext;
import org.apache.wicket.ajax.AjaxEventBehavior;
import org.apache.wicket.behavior.Behavior;
import org.apache.wicket.core.request.handler.BookmarkablePageRequestHandler;
import org.apache.wicket.core.request.handler.ListenerRequestHandler;
import org.apache.wicket.core.request.handler.PageAndComponentProvider;
import org.apache.wicket.core.request.handler.PageProvider;
import org.apache.wicket.core.request.mapper.CryptoMapper;
import org.apache.wicket.protocol.http.WebApplication;
import org.apache.wicket.protocol.http.mock.MockHttpServletRequest;
import org.apache.wicket.request.IRequestHandler;
import org.apache.wicket.request.handler.resource.ResourceReferenceRequestHandler;
import org.apache.wicket.request.resource.PackageResourceReference;
import org.apache.wicket.util.tester.WicketTester;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Which requests Spring Security's CSRF check leaves to Wicket: exactly the calls of a page's
 * listeners with an unsafe method, which Wicket's resource isolation checks instead. Everything else
 * keeps Spring's check.
 *
 * @author Daniel Bartl
 */
class WicketPageListenerRequestMatcherTest {

	private WicketTester tester;

	@AfterEach
	void destroyTheApplication() {
		if (tester != null) {
			tester.destroy();
		}
	}

	@Test
	void givenAFormOnAStatefulPage_whenItIsPosted_thenTheCheckIsLeftToWicket() {
		// given
		start(new PagesApplication());
		ListenerPage page = tester.startPage(ListenerPage.class);

		// when
		boolean leftToWicket = isLeftToWicket("POST", listenerUrl(page, page.get("form")));

		// then
		assertThat(leftToWicket).isTrue();
	}

	@Test
	void givenAnAjaxLink_whenItIsCalled_thenTheCheckIsLeftToWicket() {
		// given
		start(new PagesApplication());
		ListenerPage page = tester.startPage(ListenerPage.class);
		Component link = page.get("ajax");
		Behavior ajax = link.getBehaviors(AjaxEventBehavior.class).get(0);

		// when
		boolean leftToWicket = isLeftToWicket("POST",
				url(new ListenerRequestHandler(new PageAndComponentProvider(page, link), link.getBehaviorId(ajax))));

		// then
		assertThat(leftToWicket).isTrue();
	}

	@Test
	void givenAStatelessFormOnAMountedPage_whenItIsPosted_thenTheCheckIsLeftToWicket() {
		// given
		start(new PagesApplication());
		StatelessFormPage page = tester.startPage(StatelessFormPage.class);

		// when
		boolean leftToWicket = isLeftToWicket("POST", listenerUrl(page, page.get("form")));

		// then
		assertThat(leftToWicket).isTrue();
	}

	@Test
	void givenAnApplicationWithEncryptedUrls_whenAFormIsPosted_thenTheCheckIsLeftToWicket() {
		// given
		start(new PagesApplication() {
			@Override
			protected void init() {
				super.init();
				setRootRequestMapper(new CryptoMapper(getRootRequestMapper(), this));
			}
		});
		ListenerPage page = tester.startPage(ListenerPage.class);

		// when
		boolean leftToWicket = isLeftToWicket("POST", listenerUrl(page, page.get("form")));

		// then
		assertThat(leftToWicket).isTrue();
	}

	@Test
	void givenAFormsUrl_whenItIsRequestedWithGet_thenSpringKeepsTheCheck() {
		// given
		start(new PagesApplication());
		ListenerPage page = tester.startPage(ListenerPage.class);

		// when
		boolean leftToWicket = isLeftToWicket("GET", listenerUrl(page, page.get("form")));

		// then
		assertThat(leftToWicket).isFalse();
	}

	@Test
	void givenAPagesUrlWithoutAListener_whenItIsPosted_thenSpringKeepsTheCheck() {
		// given
		start(new PagesApplication());

		// when
		boolean leftToWicket = isLeftToWicket("POST",
				url(new BookmarkablePageRequestHandler(new PageProvider(StatelessFormPage.class))));

		// then
		assertThat(leftToWicket).isFalse();
	}

	@Test
	void givenAPackagedResource_whenItIsPosted_thenSpringKeepsTheCheck() {
		// given
		start(new PagesApplication());

		// when
		boolean leftToWicket = isLeftToWicket("POST", url(new ResourceReferenceRequestHandler(
				new PackageResourceReference(StatelessFormPage.class, "style.css"))));

		// then
		assertThat(leftToWicket).isFalse();
	}

	@Test
	void givenAPathOutsideWicket_whenItIsPosted_thenSpringKeepsTheCheck() {
		// given
		start(new PagesApplication());

		// when
		boolean leftToWicket = isLeftToWicket("POST", "/api/orders");

		// then
		assertThat(leftToWicket).isFalse();
	}

	private void start(WebApplication application) {
		tester = new WicketTester(application);
		application.getWicketFilter().setFilterPath(tester.getRequest().getFilterPrefix());
	}

	private String listenerUrl(Page page, Component component) {
		return url(new ListenerRequestHandler(new PageAndComponentProvider(page, component)));
	}

	private String url(IRequestHandler handler) {
		return tester.getRequestCycle().mapUrlFor(handler).toString();
	}

	/** Asks outside Wicket's request cycle, as Spring Security's CSRF filter does. */
	private boolean isLeftToWicket(String method, String url) {
		MockHttpServletRequest request = new MockHttpServletRequest(tester.getApplication(), tester.getHttpSession(),
				tester.getServletContext());
		request.setMethod(method);
		request.setURL(url);
		ThreadContext wicket = ThreadContext.detach();
		try {
			return new WicketPageListenerRequestMatcher(tester.getApplication()).matches(request);
		}
		finally {
			ThreadContext.restore(wicket);
		}
	}

	public static class PagesApplication extends WebApplication {
		@Override
		protected void init() {
			super.init();
			mountPage("stateless", StatelessFormPage.class);
		}

		@Override
		public Class<? extends Page> getHomePage() {
			return ListenerPage.class;
		}
	}
}
