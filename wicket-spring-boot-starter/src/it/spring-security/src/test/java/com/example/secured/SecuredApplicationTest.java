package com.example.secured;

import java.net.CookieManager;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Wicket beside Spring Security, over real HTTP, with nothing in the application's security
 * configuration that knows about Wicket:
 * <ul>
 * <li>Wicket's forms and Ajax calls work without a Spring CSRF token, and Wicket's resource
 * isolation refuses them from another site instead; Spring MVC keeps Spring's CSRF check.</li>
 * <li>Wicket's packaged resources load before signing in; resources the application generates
 * don't.</li>
 * <li>A service's refusal is answered by Spring Security, as in Spring MVC: sign-in for anonymous
 * users, 403 for signed-in ones.</li>
 * <li>A missing record answers 404 with the application's own Wicket error page.</li>
 * </ul>
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class SecuredApplicationTest {

	@LocalServerPort
	private int port;

	@Test
	void givenASignedInUserOnAPageWithAForm_whenTheySubmitItFromThisSite_thenWicketHandlesTheSubmit() throws Exception {
		// given
		Browser browser = new Browser().signIn();
		HttpResponse<String> page = browser.get("/form");

		// when
		HttpResponse<String> submit = browser.post(formAction(page), "", "same-origin");

		// then
		assertThat(submit.statusCode()).isEqualTo(302);
		assertThat(submit.headers().firstValue("Location")).hasValueSatisfying(location -> assertThat(location).contains("done"));
	}

	@Test
	void givenASignedInUserOnAPageWithAForm_whenTheFormIsSubmittedFromAnotherSite_thenItIsRefused() throws Exception {
		// given
		Browser browser = new Browser().signIn();
		HttpResponse<String> page = browser.get("/form");

		// when
		HttpResponse<String> submit = browser.post(formAction(page), "", "cross-site");

		// then
		assertThat(submit.statusCode()).isEqualTo(403);
	}

	@Test
	void givenASignedInUserOnAPageWithAnAjaxButton_whenTheyClickItOnThisSite_thenWicketAnswersTheAjaxCall() throws Exception {
		// given
		Browser browser = new Browser().signIn();
		HttpResponse<String> page = browser.get("/form");

		// when
		HttpResponse<String> submit = browser.send(HttpRequest.newBuilder(ajaxUrl(page, "ajaxForm-save"))
				.header("Content-Type", "application/x-www-form-urlencoded")
				.header("Wicket-Ajax", "true")
				.header("Wicket-Ajax-BaseURL", page.uri().getRawPath().substring(1) + "?" + page.uri().getRawQuery())
				.header("Sec-Fetch-Site", "same-origin")
				.POST(HttpRequest.BodyPublishers.ofString("save=1")));

		// then
		assertThat(submit.statusCode()).isEqualTo(200);
		assertThat(submit.body()).contains("saved();");
	}

	@Test
	void givenASignedInUser_whenTheyPostToASpringMvcEndpointWithoutSpringsCsrfToken_thenItIsRefused() throws Exception {
		// given
		Browser browser = new Browser().signIn();

		// when
		HttpResponse<String> response = browser.post(browser.uri("/api/echo"), "", "same-origin");

		// then
		assertThat(response.statusCode()).isEqualTo(403);
	}

	@Test
	void givenAnAnonymousVisitor_whenTheyLoadAStylesheetPackagedWithAPage_thenItLoads() throws Exception {
		// given
		Browser anonymous = new Browser();

		// when
		HttpResponse<String> response = anonymous.get("/wicket/resource/com.example.secured.FormPage/style.css");

		// then
		assertThat(response.statusCode()).isEqualTo(200);
		assertThat(response.body()).contains("margin");
	}

	@Test
	void givenAnAnonymousVisitor_whenTheyLoadAResourceTheApplicationGenerates_thenTheyAreSentToSignIn() throws Exception {
		// given
		Browser anonymous = new Browser();

		// when
		HttpResponse<String> response = anonymous.getOnce("/wicket/resource/org.apache.wicket.Application/report");

		// then
		assertThat(response.statusCode()).isEqualTo(302);
		assertThat(response.headers().firstValue("Location")).hasValueSatisfying(location -> assertThat(location).endsWith("/login"));
	}

	@Test
	void givenAnAnonymousVisitor_whenTheAdminPagesServiceRefusesThem_thenTheyAreSentToSignIn() throws Exception {
		// given
		Browser anonymous = new Browser();

		// when
		HttpResponse<String> response = anonymous.getOnce("/admin");

		// then
		assertThat(response.statusCode()).isEqualTo(302);
		assertThat(response.headers().firstValue("Location")).hasValueSatisfying(location -> assertThat(location).endsWith("/login"));
	}

	@Test
	void givenASignedInUserWithoutTheAdminRole_whenTheAdminPagesServiceRefusesThem_thenTheAnswerIs403() throws Exception {
		// given
		Browser user = new Browser().signIn();

		// when
		HttpResponse<String> response = user.getOnce("/admin");

		// then
		assertThat(response.statusCode()).isEqualTo(403);
	}

	@Test
	void givenATicketThatDoesNotExist_whenItsPageIsRequested_thenTheApplicationsErrorPageAnswers404() throws Exception {
		// given: MissingTicketPage, whose ticket can't be found

		// when
		HttpResponse<String> response = new Browser().getOnce("/tickets/missing");

		// then
		assertThat(response.statusCode()).isEqualTo(404);
		assertThat(response.body()).contains("No such page here");
	}

	private static URI ajaxUrl(HttpResponse<String> page, String listener) {
		Matcher matcher = Pattern.compile("\"u\":\"([^\"]*" + Pattern.quote(listener) + "[^\"]*)\"").matcher(page.body());
		assertThat(matcher.find()).as("Ajax URL in %s", page.body()).isTrue();
		return page.uri().resolve(matcher.group(1));
	}

	private static URI formAction(HttpResponse<String> page) {
		Matcher matcher = Pattern.compile("<form[^>]*action=\"([^\"]+)\"").matcher(page.body());
		assertThat(matcher.find()).as("form in %s", page.body()).isTrue();
		return page.uri().resolve(matcher.group(1).replace("&amp;", "&"));
	}

	/** A browser without JavaScript: keeps cookies, follows redirects only where asked to. */
	private class Browser {

		private final HttpClient client = HttpClient.newBuilder()
				.cookieHandler(new CookieManager())
				.followRedirects(HttpClient.Redirect.NEVER)
				.build();

		URI uri(String path) {
			return URI.create("http://localhost:" + port + path);
		}

		Browser signIn() throws Exception {
			HttpResponse<String> login = get("/login");
			Matcher csrf = Pattern.compile("name=\"_csrf\"[^>]*value=\"([^\"]+)\"").matcher(login.body());
			assertThat(csrf.find()).as("CSRF token on the sign-in page").isTrue();
			HttpResponse<String> signedIn = post(uri("/login"), "username=user&password=secret&_csrf="
					+ URLEncoder.encode(csrf.group(1), StandardCharsets.UTF_8), "same-origin");
			assertThat(signedIn.statusCode()).as("sign-in").isEqualTo(302);
			assertThat(signedIn.headers().firstValue("Location")).hasValueSatisfying(
					location -> assertThat(location).doesNotContain("error"));
			return this;
		}

		HttpResponse<String> getOnce(String path) throws Exception {
			return send(HttpRequest.newBuilder(uri(path)).GET());
		}

		HttpResponse<String> get(String path) throws Exception {
			URI uri = uri(path);
			for (int redirects = 0; redirects < 5; redirects++) {
				HttpResponse<String> response = send(HttpRequest.newBuilder(uri).GET());
				if (response.statusCode() != 302) {
					return response;
				}
				uri = uri.resolve(response.headers().firstValue("Location").orElseThrow());
			}
			throw new AssertionError("too many redirects from " + path);
		}

		HttpResponse<String> post(URI uri, String body, String fetchSite) throws Exception {
			HttpRequest.Builder request = HttpRequest.newBuilder(uri)
					.header("Content-Type", "application/x-www-form-urlencoded")
					.header("Sec-Fetch-Site", fetchSite)
					.POST(HttpRequest.BodyPublishers.ofString(body));
			if (fetchSite.equals("cross-site")) {
				request.header("Origin", "https://elsewhere.example");
			}
			return send(request);
		}

		HttpResponse<String> send(HttpRequest.Builder request) throws Exception {
			return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
		}
	}
}
