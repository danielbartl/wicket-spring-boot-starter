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

import dev.jbaby.wicket.springboot.WicketAutoConfiguration;
import jakarta.servlet.http.HttpServletRequest;
import org.apache.wicket.Component;
import org.apache.wicket.core.request.handler.ListenerRequestHandler;
import org.apache.wicket.core.request.handler.PageAndComponentProvider;
import org.apache.wicket.protocol.http.ResourceIsolationRequestCycleListener;
import org.apache.wicket.protocol.http.WebApplication;
import org.apache.wicket.protocol.http.mock.MockHttpServletRequest;
import org.apache.wicket.request.IRequestHandler;
import org.apache.wicket.request.handler.resource.ResourceReferenceRequestHandler;
import org.apache.wicket.request.resource.PackageResourceReference;
import org.apache.wicket.util.tester.WicketTester;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.FilteredClassLoader;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.util.function.ThrowingConsumer;

import static dev.jbaby.wicket.springboot.security.SpringSecurityInFront.WICKETS_PAGE;
import static dev.jbaby.wicket.springboot.security.SpringSecurityInFront.signIn;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * An application with Spring Security whose security configuration knows nothing about Wicket:
 * pages behind sign-in, and Spring's CSRF check. The starter fits Wicket to it: Wicket's forms work
 * without Spring's CSRF token while Wicket refuses them from another site, and Wicket's packaged
 * files load before sign-in.
 *
 * @author Daniel Bartl
 */
class WicketSecurityAutoConfigurationTest {

	private final WebApplicationContextRunner withTheStarter = new WebApplicationContextRunner()
			.withConfiguration(AutoConfigurations.of(WicketAutoConfiguration.class,
					WicketSecurityAutoConfiguration.class));

	private final WebApplicationContextRunner springSecurityApplication = withTheStarter
			.withUserConfiguration(SignInRequiredConfig.class, PagesConfig.class);

	@Test
	void givenASignedInUser_whenTheyPostAWicketFormWithoutSpringsCsrfToken_thenItReachesWicket() {
		springSecurityApplication.run(context -> withTester(context, tester -> {
			// given
			ListenerPage page = tester.startPage(ListenerPage.class);
			signIn(tester.getHttpSession(), "ROLE_USER");

			// when
			MockHttpServletResponse response = new SpringSecurityInFront(context)
					.send(request(tester, "POST", listenerUrl(tester, page.get("form"))));

			// then
			assertThat(response.getContentAsString()).isEqualTo(WICKETS_PAGE);
		}));
	}

	@Test
	void givenASignedInUser_whenTheyPostToASpringMvcEndpointWithoutSpringsCsrfToken_thenItIsRefused() {
		springSecurityApplication.run(context -> withTester(context, tester -> {
			// given
			signIn(tester.getHttpSession(), "ROLE_USER");

			// when
			MockHttpServletResponse response = new SpringSecurityInFront(context)
					.send(request(tester, "POST", "/api/orders"));

			// then
			assertThat(response.getStatus()).isEqualTo(403);
		}));
	}

	@Test
	void givenAPageWithAForm_whenTheFormIsPostedFromAnotherSite_thenWicketRefusesIt() {
		springSecurityApplication.run(context -> withTester(context, tester -> {
			// given
			tester.startPage(ListenerPage.class);
			tester.addRequestHeader("Sec-Fetch-Site", "cross-site");

			// when
			tester.submitForm("form");

			// then
			assertThat(tester.getLastResponse().getStatus()).isEqualTo(403);
		}));
	}

	@Test
	void givenAResourceIsolationPolicyOfTheApplicationsOwn_whenAFormIsPostedFromAnotherSite_thenThatPolicyAnswers() {
		// given: an application whose own policy refuses with 418
		WebApplicationContextRunner withOwnPolicy = withTheStarter
				.withUserConfiguration(SignInRequiredConfig.class, OwnResourceIsolationConfig.class);

		withOwnPolicy.run(context -> withTester(context, tester -> {
			tester.startPage(ListenerPage.class);
			tester.addRequestHeader("Sec-Fetch-Site", "cross-site");

			// when
			tester.submitForm("form");

			// then
			assertThat(tester.getLastResponse().getStatus()).isEqualTo(418);
		}));
	}

	@Test
	void givenAnAnonymousVisitor_whenTheyLoadAPackagedStylesheet_thenItReachesWicket() {
		springSecurityApplication.run(context -> withTester(context, tester -> {
			// given
			String stylesheet = url(tester, new ResourceReferenceRequestHandler(
					new PackageResourceReference(StatelessFormPage.class, "style.css")));

			// when
			MockHttpServletResponse response = new SpringSecurityInFront(context)
					.send(request(tester, "GET", stylesheet));

			// then
			assertThat(response.getContentAsString()).isEqualTo(WICKETS_PAGE);
		}));
	}

	@Test
	void givenPublicResourcesSwitchedOff_whenAnAnonymousVisitorLoadsAPackagedStylesheet_thenTheyAreSentToSignIn() {
		// given
		WebApplicationContextRunner switchedOff = springSecurityApplication
				.withPropertyValues("wicket.security.public-resources=false");

		switchedOff.run(context -> withTester(context, tester -> {
			String stylesheet = url(tester, new ResourceReferenceRequestHandler(
					new PackageResourceReference(StatelessFormPage.class, "style.css")));

			// when
			MockHttpServletResponse response = new SpringSecurityInFront(context)
					.send(request(tester, "GET", stylesheet));

			// then
			assertThat(response.getRedirectedUrl()).endsWith("/login");
		}));
	}

	@Test
	void givenTheSecurityIntegrationSwitchedOff_whenASignedInUserPostsAWicketForm_thenSpringsCsrfCheckRefusesIt() {
		// given
		WebApplicationContextRunner switchedOff = springSecurityApplication
				.withPropertyValues("wicket.security.enabled=false");

		switchedOff.run(context -> withTester(context, tester -> {
			ListenerPage page = tester.startPage(ListenerPage.class);
			signIn(tester.getHttpSession(), "ROLE_USER");

			// when
			MockHttpServletResponse response = new SpringSecurityInFront(context)
					.send(request(tester, "POST", listenerUrl(tester, page.get("form"))));

			// then
			assertThat(response.getStatus()).isEqualTo(403);
		}));
	}

	@Test
	void givenWicketSwitchedOff_whenASignedInUserPostsAWicketForm_thenSpringsCsrfCheckRefusesIt() {
		// given
		WebApplicationContextRunner switchedOff = springSecurityApplication.withPropertyValues("wicket.enabled=false");

		switchedOff.run(context -> withTester(context, tester -> {
			ListenerPage page = tester.startPage(ListenerPage.class);
			signIn(tester.getHttpSession(), "ROLE_USER");

			// when
			MockHttpServletResponse response = new SpringSecurityInFront(context)
					.send(request(tester, "POST", listenerUrl(tester, page.get("form"))));

			// then
			assertThat(response.getStatus()).isEqualTo(403);
		}));
	}

	@Test
	void givenNoSpringSecurityOnTheClasspath_whenAFormIsPostedFromAnotherSite_thenWicketHandlesItAsAlways() {
		// given
		WebApplicationContextRunner withoutSpringSecurity = withTheStarter.withUserConfiguration(PagesConfig.class)
				.withClassLoader(new FilteredClassLoader(HttpSecurity.class));

		withoutSpringSecurity.run(context -> withTester(context, tester -> {
			tester.startPage(ListenerPage.class);
			tester.addRequestHeader("Sec-Fetch-Site", "cross-site");

			// when
			tester.submitForm("form");

			// then
			tester.assertRenderedPage(ListenerPage.class);
		}));
	}

	/** Runs the context's Wicket application in a tester, which also tells the application's URLs. */
	private static void withTester(ApplicationContext context, ThrowingConsumer<WicketTester> test) {
		WebApplication application = context.getBean(WebApplication.class);
		WicketTester tester = new WicketTester(application);
		try {
			application.getWicketFilter().setFilterPath(tester.getRequest().getFilterPrefix());
			test.accept(tester);
		}
		finally {
			tester.destroy();
		}
	}

	private static String listenerUrl(WicketTester tester, Component component) {
		return url(tester, new ListenerRequestHandler(new PageAndComponentProvider(component.getPage(), component)));
	}

	private static String url(WicketTester tester, IRequestHandler handler) {
		return tester.getRequestCycle().mapUrlFor(handler).toString();
	}

	/** A request from the browser whose session the tester holds. */
	private static HttpServletRequest request(WicketTester tester, String method, String url) {
		MockHttpServletRequest request = new MockHttpServletRequest(tester.getApplication(), tester.getHttpSession(),
				tester.getServletContext());
		request.setMethod(method);
		request.setURL(url);
		return request;
	}

	/** Pages behind sign-in, with Spring Security's defaults otherwise. */
	@Configuration(proxyBeanMethods = false)
	@EnableWebSecurity
	static class SignInRequiredConfig {

		@Bean
		SecurityFilterChain securityFilterChain(HttpSecurity http) {
			http.authorizeHttpRequests(requests -> requests.anyRequest().authenticated())
					.formLogin(Customizer.withDefaults());
			return http.build();
		}
	}

	@Configuration(proxyBeanMethods = false)
	static class PagesConfig {

		@Bean
		WebApplication webApplication() {
			return new WicketPageListenerRequestMatcherTest.PagesApplication();
		}
	}

	@Configuration(proxyBeanMethods = false)
	static class OwnResourceIsolationConfig {

		@Bean
		WebApplication webApplication() {
			return new WicketPageListenerRequestMatcherTest.PagesApplication() {
				@Override
				protected void init() {
					super.init();
					getRequestCycleListeners().add(new ResourceIsolationRequestCycleListener()
							.setErrorCode(418));
				}
			};
		}
	}
}
