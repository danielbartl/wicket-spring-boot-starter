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

import java.util.function.Supplier;

import jakarta.servlet.http.HttpServletRequest;
import org.apache.wicket.core.request.mapper.IMapperContext;
import org.apache.wicket.protocol.http.WebApplication;
import org.apache.wicket.request.handler.resource.ResourceReferenceRequestHandler;
import org.apache.wicket.request.resource.PackageResourceReference;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.authorization.AuthorizationResult;
import org.springframework.security.config.ObjectPostProcessor;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.annotation.web.configurers.AuthorizeHttpRequestsConfigurer;
import org.springframework.security.core.Authentication;

/**
 * Lets everyone load the files packaged with Wicket and with the application's components (CSS,
 * scripts, images, which Wicket serves under {@code wicket/resource/}), so that pages open before
 * sign-in, such as a landing or sign-in page built with Wicket, look right. Other resources there,
 * such as a generated download, stay behind the application's rules.
 * <p>
 * It doesn't add a rule of its own, which would make Spring Security refuse everything no rule
 * matches in an application that has no rules. It wraps the authorization the application
 * configures with {@code authorizeHttpRequests}, when it does: Wicket's resources are granted,
 * everything else is decided by the application's rules, as before. Page URLs, such as
 * {@code wicket/page}, aren't resources and stay behind the application's rules.
 * </p>
 *
 * @author Daniel Bartl
 */
final class WicketResourcesConfigurer extends AbstractHttpConfigurer<WicketResourcesConfigurer, HttpSecurity> {

	private final WebApplication application;

	WicketResourcesConfigurer(WebApplication application) {
		this.application = application;
	}

	@Override
	@SuppressWarnings({ "rawtypes", "unchecked" })
	public void init(HttpSecurity http) {
		AuthorizeHttpRequestsConfigurer authorization = http.getConfigurer(AuthorizeHttpRequestsConfigurer.class);
		if (authorization != null) {
			authorization.addObjectPostProcessor(new ObjectPostProcessor<AuthorizationManager>() {
				@Override
				public <O extends AuthorizationManager> O postProcess(O manager) {
					return (O) new WicketResourcesAuthorizationManager(application, manager);
				}
			});
		}
	}

	/** Grants packaged files, and asks the application's rules about everything else. */
	static final class WicketResourcesAuthorizationManager implements AuthorizationManager<HttpServletRequest> {

		private static final AuthorizationDecision GRANTED = new AuthorizationDecision(true);

		private final WebApplication application;

		private final AuthorizationManager<HttpServletRequest> delegate;

		WicketResourcesAuthorizationManager(WebApplication application,
				AuthorizationManager<HttpServletRequest> delegate) {
			this.application = application;
			this.delegate = delegate;
		}

		@Override
		public AuthorizationResult authorize(Supplier<? extends Authentication> authentication,
				HttpServletRequest request) {
			return isPackagedFile(request) ? GRANTED : delegate.authorize(authentication, request);
		}

		/**
		 * A request for a file packaged with the code, which Wicket serves under
		 * {@code wicket/resource/}. An application's own resources there, such as a generated
		 * download, aren't packaged files and stay behind its rules.
		 */
		private boolean isPackagedFile(HttpServletRequest request) {
			String filterPath = WicketRequests.filterPath(application);
			if (filterPath == null) {
				return false;
			}
			IMapperContext mapperContext = application.getMapperContext();
			String resources = filterPath + mapperContext.getNamespace() + "/" + mapperContext.getResourceIdentifier() + "/";
			if (!WicketRequests.path(request).startsWith(resources)) {
				return false;
			}
			return WicketRequests.handlerFor(application, request) instanceof ResourceReferenceRequestHandler handler
					&& handler.getResourceReference() instanceof PackageResourceReference;
		}
	}
}
