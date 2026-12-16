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

import java.io.IOException;
import java.util.List;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.apache.wicket.ThreadContext;
import org.springframework.context.ApplicationContext;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;

/**
 * Sends requests through the Spring Security filter chains of an application context, as the servlet
 * container does, to whatever stands behind them: Wicket in the application, a stand-in here.
 *
 * @author Daniel Bartl
 */
final class SpringSecurityInFront {

	/** What the stand-in for Wicket writes when a request gets through to it. */
	static final String WICKETS_PAGE = "Wicket's page";

	private final FilterChainProxy filterChains;

	SpringSecurityInFront(ApplicationContext context) {
		List<SecurityFilterChain> chains = context.getBeanProvider(SecurityFilterChain.class).orderedStream().toList();
		filterChains = new FilterChainProxy(chains);
		filterChains.afterPropertiesSet();
	}

	/** Signs a user with the given roles in, in the session the request will carry. */
	static void signIn(HttpSession session, String... roles) {
		session.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY,
				new SecurityContextImpl(UsernamePasswordAuthenticationToken.authenticated("user", null,
						AuthorityUtils.createAuthorityList(roles))));
	}

	/** A stand-in for Wicket that answers every request it gets with a page. */
	static FilterChain wicketAnsweringWithAPage() {
		return (request, response) -> response.getWriter().write(WICKETS_PAGE);
	}

	MockHttpServletResponse send(HttpServletRequest request) throws ServletException, IOException {
		return send(request, wicketAnsweringWithAPage());
	}

	MockHttpServletResponse send(HttpServletRequest request, FilterChain wicket) throws ServletException, IOException {
		MockHttpServletResponse response = new MockHttpServletResponse();
		ThreadContext outside = ThreadContext.detach();
		try {
			filterChains.doFilter(request, response, wicket);
			return response;
		}
		finally {
			ThreadContext.restore(outside);
		}
	}
}
