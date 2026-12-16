package com.example.secured;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.jbaby.wicket.springboot.test.WicketTest;
import dev.jbaby.wicket.testkit.WicketTestkit;
import org.apache.wicket.util.tester.WicketTester;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * A {@code WicketTester} runs no security filter chain, so the starter can't hand a page's refusal
 * back to Spring Security: the tester throws it. The sign-in redirect and the 403 are checked over
 * HTTP, by the starter's own spring-security integration test.
 */
@WicketTest
class AdminPageTest {

	@AfterEach
	void signOut() {
		SecurityContextHolder.clearContext();
	}

	@Test
	void givenAnAdministrator_whenTheAdminPageStarts_thenItShowsTheSecret(WicketTester tester) {
		// given
		signIn("ROLE_ADMIN");

		// when
		tester.startPage(AdminPage.class);

		// then
		WicketTestkit.of(tester).assertText("for administrators");
	}

	@Test
	void givenAUserWithoutTheAdminRole_whenTheAdminPageStarts_thenTheTesterThrowsSpringSecuritysRefusal(
			WicketTester tester) {
		// given
		signIn("ROLE_USER");

		// when / then
		assertThatThrownBy(() -> tester.startPage(AdminPage.class))
				.hasRootCauseInstanceOf(AccessDeniedException.class);
	}

	private static void signIn(String role) {
		SecurityContextHolder.getContext().setAuthentication(
				new UsernamePasswordAuthenticationToken("user", "n/a", AuthorityUtils.createAuthorityList(role)));
	}
}
