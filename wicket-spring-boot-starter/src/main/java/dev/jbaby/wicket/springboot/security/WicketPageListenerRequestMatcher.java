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

import java.util.Set;

import jakarta.servlet.http.HttpServletRequest;
import org.apache.wicket.core.request.handler.IPageRequestHandler;
import org.apache.wicket.core.request.handler.RenderPageRequestHandler;
import org.apache.wicket.protocol.http.ResourceIsolationRequestCycleListener;
import org.apache.wicket.protocol.http.WebApplication;
import org.apache.wicket.request.IRequestHandler;
import org.springframework.security.web.util.matcher.RequestMatcher;

/**
 * Matches the requests that call a listener of a Wicket page with an unsafe method: a form
 * submit, an Ajax call, a link. These carry no Spring Security CSRF token, and they are exactly
 * the requests Wicket's {@link ResourceIsolationRequestCycleListener} checks instead.
 * <p>
 * The request is mapped by the application's own root request mapper, as Wicket will map it. A
 * page render, a resource, a request outside the Wicket filter's path, a safe method, or a request
 * that can't be mapped doesn't match: Spring Security's CSRF check then applies to it as to any
 * other request.
 * </p>
 *
 * @author Daniel Bartl
 */
public final class WicketPageListenerRequestMatcher implements RequestMatcher {

	private static final Set<String> SAFE_METHODS = Set.of("GET", "HEAD", "OPTIONS", "TRACE");

	private final WebApplication application;

	/**
	 * @param application the Wicket application whose page listeners are matched
	 */
	public WicketPageListenerRequestMatcher(WebApplication application) {
		this.application = application;
	}

	@Override
	public boolean matches(HttpServletRequest request) {
		if (SAFE_METHODS.contains(request.getMethod())) {
			return false;
		}
		IRequestHandler handler = WicketRequests.handlerFor(application, request);
		return handler instanceof IPageRequestHandler && !(handler instanceof RenderPageRequestHandler);
	}
}
