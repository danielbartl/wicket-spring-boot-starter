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
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.wicket.request.IRequestHandler;
import org.apache.wicket.request.cycle.RequestCycle;
import org.apache.wicket.request.http.WebRequest;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.SecurityFilterChain;

import static dev.jbaby.wicket.springboot.security.SpringSecurityInFront.signIn;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * A page whose service refuses the visitor, such as with {@code @PreAuthorize}: Wicket catches the
 * refusal, and the starter hands it back to Spring Security, which answers it as for Spring MVC.
 * Where Spring Security can't answer it, Wicket keeps it, as without Spring Security.
 * <p>
 * A stand-in plays Wicket: it catches the refusal and asks the starter's request cycle listener, as
 * Wicket's request cycle does, and answers with 500 when no listener takes the refusal.
 * </p>
 *
 * @author Daniel Bartl
 */
class SecurityExceptionHandoffTest {

	private final WebApplicationContextRunner withTheStarter = new WebApplicationContextRunner()
			.withConfiguration(AutoConfigurations.of(WicketAutoConfiguration.class,
					WicketSecurityAutoConfiguration.class));

	private final WebApplicationContextRunner springSecurityApplication = withTheStarter
			.withUserConfiguration(PublicPagesWithSignInConfig.class);

	@Test
	void givenAnAnonymousVisitor_whenAPagesServiceRefusesThem_thenTheyAreSentToSignIn() {
		springSecurityApplication.run(context -> {
			// given
			MockHttpServletRequest request = new MockHttpServletRequest("GET", "/admin");

			// when
			MockHttpServletResponse response = new SpringSecurityInFront(context)
					.send(request, wicketWhosePageIsRefused());

			// then
			assertThat(response.getRedirectedUrl()).endsWith("/login");
		});
	}

	@Test
	void givenASignedInUser_whenAPagesServiceRefusesThem_thenTheAnswerIs403() {
		springSecurityApplication.run(context -> {
			// given
			MockHttpServletRequest request = new MockHttpServletRequest("GET", "/admin");
			signIn(request.getSession(), "ROLE_USER");

			// when
			MockHttpServletResponse response = new SpringSecurityInFront(context)
					.send(request, wicketWhosePageIsRefused());

			// then
			assertThat(response.getStatus()).isEqualTo(403);
		});
	}

	@Test
	void givenAnAjaxCall_whenAPagesServiceRefusesIt_thenWicketAnswersItself() {
		springSecurityApplication.run(context -> {
			// given: Wicket's Ajax script couldn't follow a redirect to sign-in
			MockHttpServletRequest request = new MockHttpServletRequest("GET", "/admin");

			// when
			MockHttpServletResponse response = new SpringSecurityInFront(context)
					.send(request, wicketWhoseAjaxCallIsRefused());

			// then
			assertThat(response.getStatus()).isEqualTo(500);
		});
	}

	@Test
	void givenAListenerOfTheApplicationsOwnAnsweringFirst_whenAPagesServiceRefusesTheVisitor_thenItsAnswerStands() {
		springSecurityApplication.run(context -> {
			// given
			MockHttpServletRequest request = new MockHttpServletRequest("GET", "/admin");

			// when
			MockHttpServletResponse response = new SpringSecurityInFront(context)
					.send(request, wicketWhoseOwnListenerAnswersFirst());

			// then
			assertThat(response.getStatus()).isEqualTo(200);
			assertThat(response.getContentAsString()).isEqualTo("The application's own error page");
		});
	}

	@Test
	void givenAFilterChainWithoutExceptionHandling_whenAPagesServiceRefusesTheVisitor_thenWicketAnswersItself() {
		// given
		WebApplicationContextRunner withoutExceptionHandling = withTheStarter
				.withUserConfiguration(WithoutExceptionHandlingConfig.class);

		withoutExceptionHandling.run(context -> {
			MockHttpServletRequest request = new MockHttpServletRequest("GET", "/admin");

			// when
			MockHttpServletResponse response = new SpringSecurityInFront(context)
					.send(request, wicketWhosePageIsRefused());

			// then
			assertThat(response.getStatus()).isEqualTo(500);
		});
	}

	@Test
	void givenNoFilterChainCoveringThePage_whenAPagesServiceRefusesTheVisitor_thenWicketAnswersItself() {
		// given: a filter chain for /api/** only
		WebApplicationContextRunner apiOnly = withTheStarter.withUserConfiguration(ApiOnlyConfig.class);

		apiOnly.run(context -> {
			MockHttpServletRequest request = new MockHttpServletRequest("GET", "/admin");

			// when
			MockHttpServletResponse response = new SpringSecurityInFront(context)
					.send(request, wicketWhosePageIsRefused());

			// then
			assertThat(response.getStatus()).isEqualTo(500);
		});
	}

	/** Wicket, rendering a page whose service refuses the visitor. */
	private static FilterChain wicketWhosePageIsRefused() {
		return (request, response) -> {
			IRequestHandler handler = askTheStartersListener(request, false);
			if (handler != null) {
				handler.respond(null);
			}
			else {
				((HttpServletResponse) response).sendError(500);
			}
		};
	}

	/** Wicket, answering an Ajax call whose service refuses the visitor. */
	private static FilterChain wicketWhoseAjaxCallIsRefused() {
		return (request, response) -> {
			IRequestHandler handler = askTheStartersListener(request, true);
			if (handler != null) {
				handler.respond(null);
			}
			else {
				((HttpServletResponse) response).sendError(500);
			}
		};
	}

	/** Wicket, using the handler of an application's listener that answered the refusal first. */
	private static FilterChain wicketWhoseOwnListenerAnswersFirst() {
		return (request, response) -> {
			askTheStartersListener(request, false);
			response.getWriter().write("The application's own error page");
		};
	}

	private static IRequestHandler askTheStartersListener(ServletRequest servletRequest, boolean ajax) {
		WebRequest request = mock(WebRequest.class);
		when(request.getContainerRequest()).thenReturn(servletRequest);
		when(request.isAjax()).thenReturn(ajax);
		RequestCycle cycle = mock(RequestCycle.class);
		when(cycle.getRequest()).thenReturn(request);
		return new SecurityExceptionHandoffListener().onException(cycle,
				new IllegalStateException("loading failed", new AccessDeniedException("Access Denied")));
	}

	/** Pages anyone may open, whose services decide; sign-in with Spring Security's form. */
	@Configuration(proxyBeanMethods = false)
	@EnableWebSecurity
	static class PublicPagesWithSignInConfig extends WicketSecurityAutoConfigurationTest.PagesConfig {

		@Bean
		SecurityFilterChain securityFilterChain(HttpSecurity http) {
			http.authorizeHttpRequests(requests -> requests.anyRequest().permitAll())
					.formLogin(Customizer.withDefaults());
			return http.build();
		}
	}

	@Configuration(proxyBeanMethods = false)
	@EnableWebSecurity
	static class WithoutExceptionHandlingConfig extends WicketSecurityAutoConfigurationTest.PagesConfig {

		@Bean
		SecurityFilterChain securityFilterChain(HttpSecurity http) {
			http.exceptionHandling(exceptions -> exceptions.disable());
			return http.build();
		}
	}

	@Configuration(proxyBeanMethods = false)
	@EnableWebSecurity
	static class ApiOnlyConfig extends WicketSecurityAutoConfigurationTest.PagesConfig {

		@Bean
		SecurityFilterChain securityFilterChain(HttpSecurity http) {
			http.securityMatcher("/api/**")
					.authorizeHttpRequests(requests -> requests.anyRequest().authenticated());
			return http.build();
		}
	}
}
