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

import dev.jbaby.wicket.springboot.security.WicketResourcesConfigurer.WicketResourcesAuthorizationManager;
import org.apache.wicket.ThreadContext;
import org.apache.wicket.core.request.handler.ListenerRequestHandler;
import org.apache.wicket.core.request.handler.PageAndComponentProvider;
import org.apache.wicket.protocol.http.WebApplication;
import org.apache.wicket.protocol.http.mock.MockHttpServletRequest;
import org.apache.wicket.request.IRequestHandler;
import org.apache.wicket.request.handler.resource.ResourceReferenceRequestHandler;
import org.apache.wicket.request.resource.ByteArrayResource;
import org.apache.wicket.request.resource.IResource;
import org.apache.wicket.request.resource.PackageResourceReference;
import org.apache.wicket.request.resource.ResourceReference;
import org.apache.wicket.util.tester.WicketTester;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.core.authority.AuthorityUtils;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Which requests everyone may make before sign-in: Wicket's packaged files (CSS, scripts, images),
 * and nothing else. An application's own resources, such as a generated download, and its pages stay
 * behind its rules, here rules refusing everything.
 *
 * @author Daniel Bartl
 */
class WicketResourcesAuthorizationManagerTest {

	private WicketTester tester;

	@BeforeEach
	void startTheApplication() {
		WebApplication application = new WicketPageListenerRequestMatcherTest.PagesApplication();
		tester = new WicketTester(application);
		application.getWicketFilter().setFilterPath(tester.getRequest().getFilterPrefix());
	}

	@AfterEach
	void destroyTheApplication() {
		tester.destroy();
	}

	@Test
	void givenAFilePackagedWithAComponent_whenAnAnonymousVisitorRequestsIt_thenItIsGranted() {
		// given
		ResourceReference stylesheet = new PackageResourceReference(StatelessFormPage.class, "style.css");

		// when
		boolean granted = isGrantedToAnAnonymousVisitor(new ResourceReferenceRequestHandler(stylesheet));

		// then
		assertThat(granted).isTrue();
	}

	@Test
	void givenAResourceTheApplicationGenerates_whenAnAnonymousVisitorRequestsIt_thenTheApplicationsRulesDecide() {
		// given
		ResourceReference invoice = new ResourceReference(ListenerPage.class, "invoice") {
			@Override
			public IResource getResource() {
				return new ByteArrayResource("application/pdf", new byte[] { 1, 2, 3 });
			}
		};
		tester.getApplication().getResourceReferenceRegistry().registerResourceReference(invoice);

		// when
		boolean granted = isGrantedToAnAnonymousVisitor(new ResourceReferenceRequestHandler(invoice));

		// then
		assertThat(granted).isFalse();
	}

	@Test
	void givenAPage_whenAnAnonymousVisitorCallsItsForm_thenTheApplicationsRulesDecide() {
		// given
		ListenerPage page = tester.startPage(ListenerPage.class);

		// when
		boolean granted = isGrantedToAnAnonymousVisitor(
				new ListenerRequestHandler(new PageAndComponentProvider(page, page.get("form"))));

		// then
		assertThat(granted).isFalse();
	}

	/**
	 * Asks outside Wicket's request cycle, as Spring Security's authorization filter does, with
	 * application rules that refuse everything.
	 */
	private boolean isGrantedToAnAnonymousVisitor(IRequestHandler handler) {
		String url = tester.getRequestCycle().mapUrlFor(handler).toString();
		MockHttpServletRequest request = new MockHttpServletRequest(tester.getApplication(), tester.getHttpSession(),
				tester.getServletContext());
		request.setMethod("GET");
		request.setURL(url);
		WicketResourcesAuthorizationManager manager = new WicketResourcesAuthorizationManager(
				tester.getApplication(), (authentication, ignored) -> new AuthorizationDecision(false));
		ThreadContext wicket = ThreadContext.detach();
		try {
			return manager.authorize(() -> new AnonymousAuthenticationToken("key", "anonymous",
					AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS")), request).isGranted();
		}
		finally {
			ThreadContext.restore(wicket);
		}
	}
}
