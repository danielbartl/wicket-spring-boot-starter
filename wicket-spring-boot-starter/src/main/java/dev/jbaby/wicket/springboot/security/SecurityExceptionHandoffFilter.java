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

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpServletResponseWrapper;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Runs in Spring Security's filter chain, directly below its {@code ExceptionTranslationFilter},
 * and throws a refusal that {@link SecurityExceptionHandoffListener} took from Wicket, so that the
 * {@code ExceptionTranslationFilter} answers it. That a request passed it tells the listener that
 * a filter chain with exception translation covers the request.
 * <p>
 * Wicket sends its response when a request ends; while a refusal is pending, that is held back,
 * so that Spring Security can still redirect to sign-in or send 403.
 * </p>
 *
 * @author Daniel Bartl
 */
class SecurityExceptionHandoffFilter extends OncePerRequestFilter {

	private static final String ACTIVE = SecurityExceptionHandoffFilter.class.getName() + ".ACTIVE";

	private static final String REFUSAL = SecurityExceptionHandoffFilter.class.getName() + ".REFUSAL";

	static boolean isActive(HttpServletRequest request) {
		return request.getAttribute(ACTIVE) != null;
	}

	static void handOff(HttpServletRequest request, RuntimeException refusal) {
		request.setAttribute(REFUSAL, refusal);
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		request.setAttribute(ACTIVE, Boolean.TRUE);
		try {
			chain.doFilter(request, new HttpServletResponseWrapper(response) {
				@Override
				public void flushBuffer() throws IOException {
					if (request.getAttribute(REFUSAL) == null) {
						super.flushBuffer();
					}
				}
			});
		}
		finally {
			request.removeAttribute(ACTIVE);
		}
		Object refusal = request.getAttribute(REFUSAL);
		if (refusal != null) {
			request.removeAttribute(REFUSAL);
			throw (RuntimeException) refusal;
		}
	}
}
