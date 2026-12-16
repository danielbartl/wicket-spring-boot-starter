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
import org.apache.wicket.protocol.http.ResourceIsolationRequestCycleListener;
import org.apache.wicket.protocol.http.WebApplication;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication.Type;
import org.springframework.context.annotation.Bean;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;

/**
 * Fits Wicket to Spring Security, when the application has Spring Security.
 * <p>
 * Wicket's forms and Ajax calls carry no Spring Security CSRF token, so Spring's CSRF check would
 * refuse every one of them. This configuration leaves exactly the calls of a page's listeners to
 * Wicket ({@link WicketPageListenerRequestMatcher}) and installs Wicket's
 * {@link ResourceIsolationRequestCycleListener}, which refuses them when they come from another
 * site. The two always come together: Wicket's pages are never left without a CSRF check.
 * </p>
 * <p>
 * A refusal of Spring Security that reaches Wicket, such as an {@code AccessDeniedException} from
 * a service's {@code @PreAuthorize}, is handed back to Spring Security, which answers it as for
 * Spring MVC: sign-in for an anonymous user, 403 for a signed-in one.
 * </p>
 * <p>
 * It contributes {@link Customizer} beans, which Spring Security applies to every
 * {@link HttpSecurity} it builds, the application's own {@code SecurityFilterChain} included, so
 * the application's security configuration doesn't have to know about Wicket. Set
 * {@code wicket.security.enabled=false} to switch it off.
 * </p>
 *
 * @author Daniel Bartl
 */
@AutoConfiguration(after = WicketAutoConfiguration.class)
@ConditionalOnWebApplication(type = Type.SERVLET)
@ConditionalOnClass({ HttpSecurity.class, WebApplication.class })
@ConditionalOnBean(WebApplication.class)
@ConditionalOnProperty(prefix = "wicket", name = "enabled", havingValue = "true", matchIfMissing = true)
@ConditionalOnProperty(prefix = "wicket.security", name = "enabled", havingValue = "true", matchIfMissing = true)
public class WicketSecurityAutoConfiguration {

	/**
	 * Exempts the calls of Wicket pages' listeners from Spring Security's CSRF check.
	 *
	 * @param webApplication the Wicket application
	 * @return the customizer Spring Security applies to every {@link HttpSecurity}
	 */
	@Bean
	Customizer<HttpSecurity> wicketCsrfCustomizer(WebApplication webApplication) {
		WicketPageListenerRequestMatcher pageListeners = new WicketPageListenerRequestMatcher(webApplication);
		return http -> http.csrf(csrf -> csrf.ignoringRequestMatchers(pageListeners));
	}

	/**
	 * Lets everyone load Wicket's packaged resources, by wrapping the application's own
	 * {@code authorizeHttpRequests} rules, if it has any (see {@link WicketResourcesConfigurer}).
	 * Set {@code wicket.security.public-resources=false} to leave them behind the application's
	 * rules.
	 *
	 * @param webApplication the Wicket application
	 * @return the customizer Spring Security applies to every {@link HttpSecurity}
	 */
	@Bean
	@ConditionalOnProperty(prefix = "wicket.security", name = "public-resources", havingValue = "true",
			matchIfMissing = true)
	Customizer<HttpSecurity> wicketPublicResourcesCustomizer(WebApplication webApplication) {
		return http -> {
			try {
				http.with(new WicketResourcesConfigurer(webApplication), Customizer.withDefaults());
			}
			catch (Exception ex) {
				throw new IllegalStateException("Could not make Wicket's packaged resources public", ex);
			}
		};
	}

	/**
	 * Installs Wicket's {@link ResourceIsolationRequestCycleListener}, unless the application
	 * installs one itself, and the listener that hands Spring Security's refusals back to it.
	 *
	 * @return the post-processor installing the listeners on the {@link WebApplication} bean
	 */
	@Bean
	static WicketSecurityRegistrar wicketSecurityRegistrar() {
		return new WicketSecurityRegistrar();
	}

	/**
	 * Puts the filter that throws Spring Security's refusals, taken from Wicket, back to Spring
	 * Security into every filter chain, directly below its exception translation (see
	 * {@link SecurityExceptionHandoffConfigurer}).
	 *
	 * @return the customizer Spring Security applies to every {@link HttpSecurity}
	 */
	@Bean
	Customizer<HttpSecurity> wicketSecurityExceptionHandoffCustomizer() {
		return http -> {
			try {
				http.with(new SecurityExceptionHandoffConfigurer(), Customizer.withDefaults());
			}
			catch (Exception ex) {
				throw new IllegalStateException("Could not hand Spring Security's refusals back to it", ex);
			}
		};
	}
}
