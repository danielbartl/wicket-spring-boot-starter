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

import jakarta.servlet.http.HttpServletRequest;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.apache.wicket.ThreadContext;
import org.apache.wicket.mock.MockWebResponse;
import org.apache.wicket.protocol.http.WebApplication;
import org.apache.wicket.protocol.http.WicketFilter;
import org.apache.wicket.request.IRequestHandler;
import org.apache.wicket.request.IRequestHandlerDelegate;
import org.apache.wicket.request.http.WebRequest;

/**
 * Tells, outside Wicket's request cycle, what Wicket will do with a request: Spring Security's
 * filters run before the Wicket filter.
 *
 * @author Daniel Bartl
 */
final class WicketRequests {

	private static final Log logger = LogFactory.getLog(WicketRequests.class);

	private WicketRequests() {
	}

	/**
	 * Returns the path of the Wicket filter, such as {@code ""} or {@code "app/"}, or {@code null}
	 * while the filter hasn't started.
	 */
	static String filterPath(WebApplication application) {
		WicketFilter filter = application.getWicketFilter();
		return filter != null ? filter.getFilterPath() : null;
	}

	/** Returns the request's path within the web application, without the leading slash. */
	static String path(HttpServletRequest request) {
		String path = request.getRequestURI().substring(request.getContextPath().length());
		return path.startsWith("/") ? path.substring(1) : path;
	}

	/**
	 * Maps the request with the application's own root request mapper, as Wicket will, and returns
	 * the handler Wicket would run, unwrapped, or {@code null} when the request is outside the
	 * Wicket filter's path or Wicket can't map it.
	 */
	static IRequestHandler handlerFor(WebApplication application, HttpServletRequest request) {
		String filterPath = filterPath(application);
		if (filterPath == null) {
			return null;
		}
		String path = path(request);
		if (!path.startsWith(filterPath) && !(path + "/").equals(filterPath)) {
			return null;
		}
		ThreadContext previous = ThreadContext.detach();
		try {
			ThreadContext.setApplication(application);
			WebRequest webRequest = application.newWebRequest(request, filterPath);
			ThreadContext.setRequestCycle(application.createRequestCycle(webRequest, new MockWebResponse()));
			IRequestHandler handler = application.getRootRequestMapper().mapRequest(webRequest);
			while (handler instanceof IRequestHandlerDelegate delegate) {
				handler = delegate.getDelegateHandler();
			}
			return handler;
		}
		catch (RuntimeException ex) {
			if (logger.isDebugEnabled()) {
				logger.debug("Could not map " + request.getRequestURI() + " with Wicket", ex);
			}
			return null;
		}
		finally {
			ThreadContext.restore(previous);
		}
	}
}
