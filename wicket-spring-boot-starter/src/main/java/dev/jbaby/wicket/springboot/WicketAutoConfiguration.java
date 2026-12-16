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

import java.util.EnumSet;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.apache.wicket.Application;
import org.apache.wicket.protocol.http.WebApplication;
import org.apache.wicket.protocol.http.WicketFilter;
import org.apache.wicket.spring.injection.annot.SpringComponentInjector;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingFilterBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication.Type;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.ApplicationListener;
import org.springframework.context.event.ContextRefreshedEvent;
import org.springframework.context.annotation.Bean;

/**
 * Spring Boot autoconfiguration for Apache Wicket.
 * <p>
 * This autoconfiguration is activated when Wicket's core classes are present on the classpath.
 * It registers Wicket's {@link WicketFilter} into the embedded servlet container and binds the
 * registered {@link WebApplication} bean. Additionally, it registers the {@link SpringComponentInjector}
 * to enable Spring bean injection (via {@link org.apache.wicket.spring.injection.annot.SpringBean})
 * inside Wicket pages and components.
 * </p>
 * <p>
 * Set {@code wicket.enabled=false} to switch the whole autoconfiguration off.
 * </p>
 *
 * @author Daniel Bartl
 */
@AutoConfiguration
@ConditionalOnWebApplication(type = Type.SERVLET)
@ConditionalOnClass({WebApplication.class, WicketFilter.class})
@ConditionalOnProperty(prefix = "wicket", name = "enabled", havingValue = "true", matchIfMissing = true)
@EnableConfigurationProperties(WicketProperties.class)
public class WicketAutoConfiguration {

	private static final Log logger = LogFactory.getLog(WicketAutoConfiguration.class);

	/** Filter names chosen by contexts that haven't closed yet. */
	private static final Set<String> reservedFilterNames = ConcurrentHashMap.newKeySet();

	/**
	 * Registers a default {@link WebApplication} bean if the application does not define one.
	 * This registers the {@link DefaultWebApplication} which serves the starter's {@link DefaultHomePage}.
	 *
	 * @return the default WebApplication
	 */
	@Bean
	@ConditionalOnMissingBean(WebApplication.class)
	public WebApplication webApplication() {
		return new DefaultWebApplication();
	}

	/**
	 * Registers a {@link SpringComponentInjector} on the {@link WebApplication} bean so that Wicket
	 * pages and components can inject Spring beans via
	 * {@link org.apache.wicket.spring.injection.annot.SpringBean}.
	 * <p>
	 * The injector is added when the {@link WebApplication} bean is created, not later as a bean of
	 * its own: the servlet container initialises the Wicket filter, and so runs
	 * {@link WebApplication#init()}, before ordinary singletons exist. Being bound to the
	 * {@link WebApplication} rather than to the filter registration also keeps injection working
	 * for an application that supplies its own {@link FilterRegistrationBean}.
	 * </p>
	 * <p>
	 * Backs off when the application defines its own {@link SpringComponentInjector} bean.
	 * </p>
	 *
	 * @return the post-processor registering the injector on each {@link WebApplication} bean
	 */
	@Bean
	@ConditionalOnMissingBean(SpringComponentInjector.class)
	static SpringComponentInjectorRegistrar springComponentInjectorRegistrar() {
		return new SpringComponentInjectorRegistrar();
	}

	/**
	 * Makes the {@link WebApplication} bean answer exceptions that carry an HTTP status (an
	 * {@link org.springframework.web.ErrorResponse} or a class annotated with
	 * {@link org.springframework.web.bind.annotation.ResponseStatus}) with that status, as Spring
	 * MVC does, through {@link SpringExceptionMapper}.
	 * <p>
	 * Leaves an application's own exception mapper alone. Set
	 * {@code wicket.exception-statuses.enabled=false} to keep Wicket's.
	 * </p>
	 *
	 * @return the post-processor setting the exception mapper on each {@link WebApplication} bean
	 */
	@Bean
	@ConditionalOnProperty(prefix = "wicket.exception-statuses", name = "enabled", havingValue = "true",
			matchIfMissing = true)
	static SpringExceptionMapperRegistrar springExceptionMapperRegistrar() {
		return new SpringExceptionMapperRegistrar();
	}

	/**
	 * Creates and configures the {@link FilterRegistrationBean} for the {@link WicketFilter}.
	 * <p>
	 * Backs off when the application already registers a {@link WicketFilter}, either wrapped in its
	 * own {@link FilterRegistrationBean} or declared as a plain filter bean, so that Wicket is never
	 * mapped twice.
	 * </p>
	 *
	 * @param webApplication the auto-discovered Wicket WebApplication subclass bean
	 * @param properties     the externalized Wicket properties
	 * @return the configured FilterRegistrationBean for WicketFilter
	 */
	@Bean
	@ConditionalOnMissingFilterBean(WicketFilter.class)
	public FilterRegistrationBean<WicketFilter> wicketFilterRegistration(
			WebApplication webApplication,
			WicketProperties properties) {

		return configureWicketFilter(properties, new WicketFilter(webApplication));
	}

	/**
	 * Configures a {@link FilterRegistrationBean} for a given {@link WicketFilter}.
	 * Sets up the filter mapping path, filter name, filter order, dispatcher types and configuration
	 * type for Wicket.
	 *
	 * @param properties the {@link WicketProperties} containing configuration details such as filter path,
	 *                   filter name, filter order and runtime configuration type
	 * @param filter     the {@link WicketFilter} to be configured and registered
	 * @return a configured {@link FilterRegistrationBean} instance for the provided {@link WicketFilter}
	 */
	private static FilterRegistrationBean<WicketFilter> configureWicketFilter(
			WicketProperties properties, WicketFilter filter) {
		FilterRegistrationBean<WicketFilter> registration = new WicketFilterRegistrationBean();
		registration.setFilter(filter);
		registration.addUrlPatterns(properties.getFilterPath());
		registration.setName(availableFilterName(properties.getFilterName()));
		registration.setOrder(properties.getFilterOrder());
		if (!properties.getDispatcherTypes().isEmpty()) {
			registration.setDispatcherTypes(EnumSet.copyOf(properties.getDispatcherTypes()));
		}

		// Specify configuration parameter mapping for Wicket
		registration.addInitParameter(WicketFilter.FILTER_MAPPING_PARAM, properties.getFilterPath());
		registration.addInitParameter("configuration", properties.getConfiguration().name());
		return registration;
	}

	/**
	 * Returns the configured filter name, or, while another application in this JVM holds it, the
	 * first free one of {@code name-2}, {@code name-3} and so on.
	 * <p>
	 * Wicket names the application after its filter and keeps applications in a JVM-wide registry
	 * by that name, so a second Spring context that starts a servlet container, such as a test with
	 * a context of its own, would otherwise fail with "Application with name '...' already exists".
	 * The name has to stay the same from run to run and on every node, though: it names the Wicket
	 * session's attributes in the HTTP session and the folder of the page store. With one context
	 * per JVM, as in production and across DevTools restarts, the configured name is always free.
	 * </p>
	 * <p>
	 * The name is reserved while the context starts, until the container has started the filter
	 * and Wicket's registry holds the name: two contexts starting at the same time get different
	 * names too.
	 * </p>
	 *
	 * @param name the configured filter name
	 * @return a filter name no running Wicket application in this JVM holds
	 */
	static String availableFilterName(String name) {
		if (reserve(name)) {
			return name;
		}
		for (int suffix = 2; ; suffix++) {
			String candidate = name + "-" + suffix;
			if (reserve(candidate)) {
				logger.info("Another Wicket application in this JVM is named '" + name + "', so this one is named '"
						+ candidate + "'. Set wicket.filter-name to choose a name yourself.");
				return candidate;
			}
		}
	}

	private static boolean reserve(String name) {
		return Application.get(name) == null && reservedFilterNames.add(name);
	}

	/**
	 * Releases a filter name reserved by {@link #availableFilterName}.
	 *
	 * @param name the filter name
	 */
	static void releaseFilterName(String name) {
		reservedFilterNames.remove(name);
	}

	/**
	 * Releases its filter name once the context has started, when a running container's Wicket
	 * filter holds it in Wicket's registry, or when the context closes, if it fails to start. A
	 * context without a container, such as a cached test context, then doesn't keep the name.
	 */
	private static final class WicketFilterRegistrationBean extends FilterRegistrationBean<WicketFilter>
			implements ApplicationListener<ContextRefreshedEvent>, DisposableBean {

		@Override
		public void onApplicationEvent(ContextRefreshedEvent event) {
			releaseFilterName(getFilterName());
		}

		@Override
		public void destroy() {
			releaseFilterName(getFilterName());
		}
	}
}
