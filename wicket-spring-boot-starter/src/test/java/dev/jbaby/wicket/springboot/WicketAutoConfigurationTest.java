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

import java.util.List;
import java.util.function.Consumer;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.Filter;
import org.apache.wicket.Page;
import org.apache.wicket.RuntimeConfigurationType;
import org.apache.wicket.markup.html.WebMarkupContainer;
import org.apache.wicket.protocol.http.WebApplication;
import org.apache.wicket.protocol.http.WicketFilter;
import org.apache.wicket.spring.injection.annot.SpringBean;
import org.apache.wicket.spring.injection.annot.SpringComponentInjector;
import org.apache.wicket.util.tester.WicketTester;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * What the starter registers in a servlet web application: a Wicket application, the Wicket filter
 * that serves it, and Spring injection into its components. Whatever the application defines
 * itself takes the starter's place.
 *
 * @author Daniel Bartl
 */
class WicketAutoConfigurationTest {

	private final WebApplicationContextRunner servletApplication = new WebApplicationContextRunner()
			.withConfiguration(AutoConfigurations.of(WicketAutoConfiguration.class));

	@Test
	void givenNoWicketApplicationOfItsOwn_whenTheContextStarts_thenTheStartersDefaultApplicationRuns() {
		// given: the starter alone

		// when
		servletApplication.run(context -> {

			// then
			assertThat(context.getBean(WebApplication.class)).isInstanceOf(DefaultWebApplication.class);
		});
	}

	@Test
	void whenTheContextStarts_thenTheWicketFilterIsRegisteredWithTheDefaults() {
		// when
		servletApplication.run(context -> {

			// then
			FilterRegistrationBean<?> registration = context.getBean(FilterRegistrationBean.class);
			assertThat(registration.getFilter()).isInstanceOf(WicketFilter.class);
			assertThat(registration.getUrlPatterns()).containsExactly("/*");
			assertThat(registration.getFilterName()).isEqualTo("wicket-filter");
			assertThat(registration.getOrder()).isEqualTo(Ordered.LOWEST_PRECEDENCE);
			assertThat(registration.determineDispatcherTypes()).containsExactly(DispatcherType.REQUEST);
			assertThat(registration.getInitParameters())
					.containsEntry("configuration", RuntimeConfigurationType.DEVELOPMENT.name());
		});
	}

	@Test
	void givenWicketProperties_whenTheContextStarts_thenTheWicketFilterIsRegisteredWithThem() {
		// given
		WebApplicationContextRunner configured = servletApplication.withPropertyValues(
				"wicket.filter-path=/app/*",
				"wicket.filter-name=custom-wicket-filter",
				"wicket.filter-order=-50",
				"wicket.dispatcher-types=REQUEST,ERROR",
				"wicket.configuration=DEPLOYMENT");

		// when
		configured.run(context -> {

			// then
			FilterRegistrationBean<?> registration = context.getBean(FilterRegistrationBean.class);
			assertThat(registration.getUrlPatterns()).containsExactly("/app/*");
			assertThat(registration.getFilterName()).isEqualTo("custom-wicket-filter");
			assertThat(registration.getOrder()).isEqualTo(-50);
			assertThat(registration.determineDispatcherTypes())
					.containsExactlyInAnyOrder(DispatcherType.REQUEST, DispatcherType.ERROR);
			assertThat(registration.getInitParameters())
					.containsEntry("configuration", RuntimeConfigurationType.DEPLOYMENT.name());
		});
	}

	@Test
	void givenAWicketApplicationOfItsOwn_whenTheContextStarts_thenItRunsInsteadOfTheDefault() {
		// given
		WebApplicationContextRunner withOwnApplication = servletApplication
				.withUserConfiguration(OwnWebApplicationConfig.class);

		// when
		withOwnApplication.run(context -> {

			// then
			assertThat(context.getBean(WebApplication.class)).isInstanceOf(OwnWebApplication.class);
		});
	}

	@Test
	void givenAWicketFilterRegistrationOfItsOwn_whenTheContextStarts_thenItIsTheOnlyOne() {
		// given
		WebApplicationContextRunner withOwnRegistration = servletApplication
				.withUserConfiguration(OwnFilterRegistrationConfig.class);

		// when
		withOwnRegistration.run(context -> {

			// then
			assertThat(registeredFilters(context)).singleElement()
					.isSameAs(context.getBean(OwnFilterRegistrationConfig.class).filter);
		});
	}

	@Test
	void givenAPlainWicketFilterBean_whenTheContextStarts_thenTheStarterRegistersNoFilterOfItsOwn() {
		// given
		WebApplicationContextRunner withPlainFilter = servletApplication
				.withUserConfiguration(PlainWicketFilterConfig.class);

		// when
		withPlainFilter.run(context -> {

			// then
			assertThat(registeredFilters(context)).isEmpty();
		});
	}

	@Test
	void givenAnUnrelatedFilterRegistration_whenTheContextStarts_thenTheWicketFilterIsRegisteredBesideIt() {
		// given
		WebApplicationContextRunner withUnrelatedFilter = servletApplication
				.withUserConfiguration(UnrelatedFilterRegistrationConfig.class);

		// when
		withUnrelatedFilter.run(context -> {

			// then
			assertThat(registeredFilters(context)).hasSize(2)
					.containsOnlyOnce(context.getBean(UnrelatedFilterRegistrationConfig.class).filter)
					.anySatisfy(filter -> assertThat(filter).isInstanceOf(WicketFilter.class));
		});
	}

	@Test
	void givenTheDefaultApplication_whenAComponentIsCreated_thenItsSpringBeanFieldsAreInjected() {
		// given
		WebApplicationContextRunner withGreeting = servletApplication.withUserConfiguration(GreetingConfig.class);

		// when
		withGreeting.run(context -> withTester(context, tester -> {
			GreetingComponent component = new GreetingComponent();

			// then
			assertThat(component.greeting()).isEqualTo("Hello from Spring");
		}));
	}

	@Test
	void givenAWicketApplicationOfItsOwn_whenAComponentIsCreated_thenItsSpringBeanFieldsAreInjected() {
		// given
		WebApplicationContextRunner withOwnApplication = servletApplication
				.withUserConfiguration(GreetingConfig.class, OwnWebApplicationConfig.class);

		// when
		withOwnApplication.run(context -> withTester(context, tester -> {
			GreetingComponent component = new GreetingComponent();

			// then
			assertThat(component.greeting()).isEqualTo("Hello from Spring");
		}));
	}

	@Test
	void givenASpringComponentInjectorOfItsOwn_whenAComponentIsCreated_thenTheStarterInjectsNothing() {
		// given: the application's injector, which it deliberately doesn't install
		WebApplicationContextRunner withOwnInjector = servletApplication
				.withUserConfiguration(GreetingConfig.class, OwnSpringComponentInjectorConfig.class);

		// when
		withOwnInjector.run(context -> withTester(context, tester -> {
			GreetingComponent component = new GreetingComponent();

			// then
			assertThat(component.greeting).isNull();
		}));
	}

	@Test
	void givenWicketSwitchedOff_whenTheContextStarts_thenNoWicketRuns() {
		// given
		WebApplicationContextRunner switchedOff = servletApplication.withPropertyValues("wicket.enabled=false");

		// when
		switchedOff.run(context -> {

			// then
			assertThat(context).doesNotHaveBean(WebApplication.class);
			assertThat(registeredFilters(context)).isEmpty();
		});
	}

	@Test
	void givenAnApplicationThatIsNotAServletWebApplication_whenTheContextStarts_thenNoWicketRuns() {
		// given
		ApplicationContextRunner notAServletApplication = new ApplicationContextRunner()
				.withConfiguration(AutoConfigurations.of(WicketAutoConfiguration.class));

		// when
		notAServletApplication.run(context -> {

			// then
			assertThat(context).doesNotHaveBean(WebApplication.class);
		});
	}

	@Test
	void givenANameAContextStillStartingHasChosen_whenAnotherContextChoosesIt_thenItGetsTheNextFreeName() {
		// given: Wicket's registry learns a name only when the container starts the filter
		String first = WicketAutoConfiguration.availableFilterName("starting");

		// when
		String second = WicketAutoConfiguration.availableFilterName("starting");

		// then
		assertThat(first).isEqualTo("starting");
		assertThat(second).isEqualTo("starting-2");

		WicketAutoConfiguration.releaseFilterName(first);
		WicketAutoConfiguration.releaseFilterName(second);
	}

	@Test
	void givenAStartedContextWithoutAServer_whenAnotherContextStarts_thenBothKeepTheConfiguredName() {
		// given: a context such as one in Spring's test context cache
		servletApplication.run(first -> {

			// when
			servletApplication.run(second -> {

				// then
				assertThat(filterName(first)).isEqualTo("wicket-filter");
				assertThat(filterName(second)).isEqualTo("wicket-filter");
			});
		});
	}

	private static List<Filter> registeredFilters(ApplicationContext context) {
		return context.getBeansOfType(FilterRegistrationBean.class).values().stream()
				.map(registration -> (Filter) registration.getFilter())
				.toList();
	}

	private static String filterName(ApplicationContext context) {
		return context.getBean(FilterRegistrationBean.class).getFilterName();
	}

	/** Runs the context's Wicket application in a tester, as the container would. */
	private static void withTester(ApplicationContext context, Consumer<WicketTester> test) {
		WicketTester tester = new WicketTester(context.getBean(WebApplication.class));
		try {
			test.accept(tester);
		}
		finally {
			tester.destroy();
		}
	}

	interface Greeting {
		String text();
	}

	static class GreetingComponent extends WebMarkupContainer {

		@SpringBean
		private Greeting greeting;

		GreetingComponent() {
			super("greeting");
		}

		String greeting() {
			return greeting.text();
		}
	}

	@Configuration(proxyBeanMethods = false)
	static class GreetingConfig {

		@Bean
		Greeting greeting() {
			return () -> "Hello from Spring";
		}
	}

	@Configuration(proxyBeanMethods = false)
	static class OwnWebApplicationConfig {

		@Bean
		WebApplication webApplication() {
			return new OwnWebApplication();
		}
	}

	@Configuration
	static class OwnFilterRegistrationConfig {

		final WicketFilter filter = new WicketFilter(new OwnWebApplication());

		@Bean
		FilterRegistrationBean<WicketFilter> ownWicketFilterRegistration() {
			FilterRegistrationBean<WicketFilter> registration = new FilterRegistrationBean<>(filter);
			registration.addUrlPatterns("/own/*");
			registration.setName("own-wicket-filter");
			return registration;
		}
	}

	@Configuration(proxyBeanMethods = false)
	static class OwnSpringComponentInjectorConfig {

		@Bean
		SpringComponentInjector springComponentInjector(WebApplication webApplication, ApplicationContext context) {
			// Deliberately not added as a listener: the application takes over wiring injection itself
			return new SpringComponentInjector(webApplication, context);
		}
	}

	@Configuration(proxyBeanMethods = false)
	static class PlainWicketFilterConfig {

		@Bean
		WicketFilter wicketFilter() {
			return new WicketFilter(new OwnWebApplication());
		}
	}

	@Configuration
	static class UnrelatedFilterRegistrationConfig {

		final Filter filter = (request, response, chain) -> chain.doFilter(request, response);

		@Bean
		FilterRegistrationBean<Filter> unrelatedFilterRegistration() {
			return new FilterRegistrationBean<>(filter);
		}
	}

	static class OwnWebApplication extends WebApplication {

		@Override
		public Class<? extends Page> getHomePage() {
			return DefaultHomePage.class;
		}
	}
}
