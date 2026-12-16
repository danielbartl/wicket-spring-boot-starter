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

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

import jakarta.servlet.http.HttpServletRequest;
import org.apache.wicket.request.IRequestCycle;
import org.apache.wicket.request.IRequestHandler;
import org.apache.wicket.request.cycle.IRequestCycleListener;
import org.apache.wicket.request.cycle.RequestCycle;
import org.apache.wicket.request.http.WebRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;

/**
 * Hands a Spring Security refusal that reaches Wicket back to Spring Security.
 * <p>
 * Wicket catches every exception of a request itself, so a {@link AccessDeniedException} thrown
 * by a service ({@code @PreAuthorize}, for example) would end as Wicket's internal error page. This
 * listener finds an {@link AccessDeniedException} or {@link AuthenticationException} in the cause
 * chain and answers it with a handler that writes nothing and records the exception for
 * {@link SecurityExceptionHandoffFilter}, which throws it once Wicket is done. Spring Security's
 * {@code ExceptionTranslationFilter} then answers as it does for Spring MVC: sign-in for an
 * anonymous user, 403 for a signed-in one.
 * </p>
 * <p>
 * Wicket keeps the refusal, as without Spring Security, when:
 * </p>
 * <ul>
 * <li>no Spring Security filter chain with exception translation covers the request, so nothing
 * would answer it;</li>
 * <li>the request is an Ajax call, whose script can't follow a redirect to sign-in;</li>
 * <li>another listener of the application answers the exception first: the refusal is recorded only
 * when Wicket runs this listener's handler.</li>
 * </ul>
 *
 * @author Daniel Bartl
 */
class SecurityExceptionHandoffListener implements IRequestCycleListener {

	@Override
	public IRequestHandler onException(RequestCycle cycle, Exception exception) {
		RuntimeException refusal = refusal(exception);
		if (refusal == null || !(cycle.getRequest() instanceof WebRequest webRequest) || webRequest.isAjax()
				|| !(webRequest.getContainerRequest() instanceof HttpServletRequest request)
				|| !SecurityExceptionHandoffFilter.isActive(request)) {
			return null;
		}
		return new HandOff(request, refusal);
	}

	private static RuntimeException refusal(Throwable exception) {
		Set<Throwable> seen = Collections.newSetFromMap(new IdentityHashMap<>());
		for (Throwable cause = exception; cause != null && seen.add(cause); cause = cause.getCause()) {
			if (cause instanceof AccessDeniedException || cause instanceof AuthenticationException) {
				return (RuntimeException) cause;
			}
		}
		return null;
	}

	/** Writes nothing, and records the refusal for the filter to throw. */
	private record HandOff(HttpServletRequest request, RuntimeException refusal) implements IRequestHandler {

		@Override
		public void respond(IRequestCycle requestCycle) {
			SecurityExceptionHandoffFilter.handOff(request, refusal);
		}
	}
}
