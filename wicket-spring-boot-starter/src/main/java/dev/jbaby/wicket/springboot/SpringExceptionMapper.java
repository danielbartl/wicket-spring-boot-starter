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
package dev.jbaby.wicket.springboot;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.apache.wicket.DefaultExceptionMapper;
import org.apache.wicket.request.IRequestHandler;
import org.apache.wicket.request.cycle.RequestCycle;
import org.apache.wicket.request.http.WebRequest;
import org.apache.wicket.request.http.WebResponse;
import org.apache.wicket.request.http.handler.ErrorCodeRequestHandler;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.util.StringUtils;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.server.ResponseStatusException;

/**
 * Answers exceptions that carry an HTTP status the way Spring MVC does, and everything else the
 * way Wicket does.
 * <p>
 * The first exception in the cause chain that is an {@link ErrorResponse} (such as
 * {@link ResponseStatusException}) or whose class is annotated with {@link ResponseStatus} decides
 * the status. A page can then load its data and let a use case's "not found" or "refused" through,
 * instead of every such exception ending as Wicket's internal error page (500). The container then
 * shows its error page for that status.
 * </p>
 * <p>
 * An Ajax call gets Wicket's handling, since Wicket's Ajax script can't show a bare status.
 * </p>
 *
 * @author Daniel Bartl
 */
public class SpringExceptionMapper extends DefaultExceptionMapper {

	private static final Log logger = LogFactory.getLog(SpringExceptionMapper.class);

	@Override
	public IRequestHandler map(Exception exception) {
		RequestCycle cycle = RequestCycle.get();
		if (cycle != null && cycle.getRequest() instanceof WebRequest request && request.isAjax()) {
			// wicket-ajax.js can't show a bare status; Wicket's handling sends the browser to its
			// error page, or calls the failure handlers, as the application's settings say
			return super.map(exception);
		}
		Set<Throwable> seen = Collections.newSetFromMap(new IdentityHashMap<>());
		for (Throwable cause = exception; cause != null && seen.add(cause); cause = cause.getCause()) {
			IRequestHandler handler = statusFor(cause);
			if (handler != null) {
				if (logger.isDebugEnabled()) {
					logger.debug("Answering " + cause + " with its HTTP status", exception);
				}
				if (cycle != null && cycle.getResponse() instanceof WebResponse response) {
					response.disableCaching();
				}
				return handler;
			}
		}
		return super.map(exception);
	}

	/**
	 * Returns the handler answering the given exception with its status, or {@code null} when it
	 * carries none.
	 *
	 * @param exception one exception of the cause chain
	 * @return the handler, or {@code null}
	 */
	protected IRequestHandler statusFor(Throwable exception) {
		if (exception instanceof ErrorResponse errorResponse) {
			String reason = exception instanceof ResponseStatusException statusException
					? statusException.getReason() : null;
			return errorCode(errorResponse.getStatusCode().value(), reason);
		}
		ResponseStatus status = AnnotatedElementUtils.findMergedAnnotation(exception.getClass(),
				ResponseStatus.class);
		if (status != null) {
			return errorCode(status.code().value(), status.reason());
		}
		return null;
	}

	private static IRequestHandler errorCode(int status, String reason) {
		return new ErrorCodeRequestHandler(status, StringUtils.hasText(reason) ? reason : null);
	}
}
