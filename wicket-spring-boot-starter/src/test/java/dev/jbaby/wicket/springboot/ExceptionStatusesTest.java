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

import java.util.function.Consumer;

import org.apache.wicket.DefaultExceptionMapper;
import org.apache.wicket.MarkupContainer;
import org.apache.wicket.ajax.AjaxRequestTarget;
import org.apache.wicket.ajax.markup.html.AjaxLink;
import org.apache.wicket.markup.IMarkupResourceStreamProvider;
import org.apache.wicket.Page;
import org.apache.wicket.markup.html.WebPage;
import org.apache.wicket.protocol.http.WebApplication;
import org.apache.wicket.util.resource.IResourceStream;
import org.apache.wicket.util.resource.StringResourceStream;
import org.apache.wicket.util.tester.WicketTester;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.server.ResponseStatusException;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A page that loads its data lets the use case's exceptions through, and the starter answers
 * them the way Spring MVC does: an exception class annotated with {@link ResponseStatus}, or a
 * {@link ResponseStatusException}, anywhere in the cause chain gives its status instead of
 * Wicket's internal error page (500).
 *
 * @author Daniel Bartl
 */
class ExceptionStatusesTest {

	private final WebApplicationContextRunner servletApplication = new WebApplicationContextRunner()
			.withConfiguration(AutoConfigurations.of(WicketAutoConfiguration.class));

	private final WebApplicationContextRunner withPages = servletApplication.withUserConfiguration(PagesConfig.class);

	@Test
	void givenAServiceThatFindsNoRecord_whenAPageLoadsIt_thenTheAnswerIs404() {
		// given: MissingRecordPage, whose service throws an exception annotated with @ResponseStatus(NOT_FOUND)

		// when
		withPages.run(context -> withTester(context, tester -> {
			tester.startPage(MissingRecordPage.class);

			// then
			assertThat(tester.getLastResponse().getStatus()).isEqualTo(404);
		}));
	}

	@Test
	void givenAServiceThatRefusesWithAResponseStatusException_whenAPageLoadsIt_thenTheAnswerIsThatStatus() {
		// given: RefusingPage, whose service throws a ResponseStatusException(FORBIDDEN)

		// when
		withPages.run(context -> withTester(context, tester -> {
			tester.startPage(RefusingPage.class);

			// then
			assertThat(tester.getLastResponse().getStatus()).isEqualTo(403);
		}));
	}

	@Test
	void givenAServiceThatFindsNoRecord_whenAPageLoadsIt_thenTheAnswerIsNotCached() {
		// given: MissingRecordPage

		// when
		withPages.run(context -> withTester(context, tester -> {
			tester.startPage(MissingRecordPage.class);

			// then
			assertThat(tester.getLastResponse().getHeader("Cache-Control")).contains("no-store");
		}));
	}

	@Test
	void givenAServiceThatFindsNoRecord_whenAnAjaxCallLoadsIt_thenTheBrowserIsSentToWicketsErrorPage() {
		// given: AjaxMissingRecordPage, whose Ajax link's service finds no record

		// when
		withPages.run(context -> withTester(context, tester -> {
			tester.startPage(AjaxMissingRecordPage.class);
			tester.clickLink("load", true);

			// then: wicket-ajax.js couldn't show a bare 404
			assertThat(tester.getLastRenderedPage().isErrorPage()).isTrue();
		}));
	}

	@Test
	void givenAnExceptionWithoutAStatus_whenAPageThrowsIt_thenWicketsInternalErrorPageAnswers500() {
		// given: FailingPage, which throws an IllegalStateException

		// when
		withPages.run(context -> withTester(context, tester -> {
			tester.startPage(FailingPage.class);

			// then
			assertThat(tester.getLastResponse().getStatus()).isEqualTo(500);
		}));
	}

	@Test
	void givenAnExceptionMapperOfTheApplicationsOwn_whenAServiceFindsNoRecord_thenThatMapperAnswers() {
		// given
		WebApplicationContextRunner withOwnMapper = servletApplication.withUserConfiguration(OwnMapperConfig.class);

		// when
		withOwnMapper.run(context -> withTester(context, tester -> {
			tester.startPage(MissingRecordPage.class);

			// then: Wicket's mapper, which knows no statuses
			assertThat(tester.getLastResponse().getStatus()).isEqualTo(500);
		}));
	}

	@Test
	void givenExceptionStatusesSwitchedOff_whenAServiceFindsNoRecord_thenWicketsInternalErrorPageAnswers500() {
		// given
		WebApplicationContextRunner switchedOff = withPages.withPropertyValues("wicket.exception-statuses.enabled=false");

		// when
		switchedOff.run(context -> withTester(context, tester -> {
			tester.startPage(MissingRecordPage.class);

			// then
			assertThat(tester.getLastResponse().getStatus()).isEqualTo(500);
		}));
	}

	/** Runs the context's Wicket application in a tester that shows what a browser would get. */
	private static void withTester(ApplicationContext context, Consumer<WicketTester> test) {
		WicketTester tester = new WicketTester(context.getBean(WebApplication.class));
		try {
			tester.setExposeExceptions(false);
			test.accept(tester);
		}
		finally {
			tester.destroy();
		}
	}

	@ResponseStatus(HttpStatus.NOT_FOUND)
	static class RecordNotFoundException extends RuntimeException {
		RecordNotFoundException(String message) {
			super(message);
		}
	}

	public static class MissingRecordPage extends WebPage {
		public MissingRecordPage() {
			throw new IllegalStateException("loading failed", new RecordNotFoundException("no such ticket"));
		}
	}

	public static class RefusingPage extends WebPage {
		public RefusingPage() {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "not yours");
		}
	}

	public static class AjaxMissingRecordPage extends WebPage implements IMarkupResourceStreamProvider {
		public AjaxMissingRecordPage() {
			add(new AjaxLink<Void>("load") {
				@Override
				public void onClick(AjaxRequestTarget target) {
					throw new RecordNotFoundException("no such ticket");
				}
			});
		}

		@Override
		public IResourceStream getMarkupResourceStream(MarkupContainer container, Class<?> containerClass) {
			return new StringResourceStream("<html><body><a wicket:id=\"load\">Load</a></body></html>");
		}
	}

	public static class FailingPage extends WebPage {
		public FailingPage() {
			throw new IllegalStateException("broken");
		}
	}

	public static class PagesApplication extends WebApplication {
		@Override
		public Class<? extends Page> getHomePage() {
			return FailingPage.class;
		}
	}

	@Configuration(proxyBeanMethods = false)
	static class PagesConfig {
		@Bean
		WebApplication webApplication() {
			return new PagesApplication();
		}
	}

	@Configuration(proxyBeanMethods = false)
	static class OwnMapperConfig {
		@Bean
		WebApplication webApplication() {
			return new PagesApplication() {
				@Override
				protected void init() {
					super.init();
					setExceptionMapperProvider(OwnExceptionMapper::new);
				}
			};
		}
	}

	static class OwnExceptionMapper extends DefaultExceptionMapper {
	}
}
