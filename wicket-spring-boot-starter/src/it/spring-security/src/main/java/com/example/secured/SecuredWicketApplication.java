package com.example.secured;

import org.apache.wicket.Page;
import org.apache.wicket.request.resource.ByteArrayResource;
import org.apache.wicket.protocol.http.WebApplication;
import org.springframework.stereotype.Component;

@Component
public class SecuredWicketApplication extends WebApplication {

	@Override
	protected void init() {
		super.init();
		mountPage("/form", FormPage.class);
		mountPage("/done", DonePage.class);
		mountPage("/admin", AdminPage.class);
		mountPage("/tickets/missing", MissingTicketPage.class);
		mountPage("/errors/404", NotFoundPage.class);
		// A resource the application generates, served under wicket/resource/: not a packaged file
		getSharedResources().add("report", new ByteArrayResource("text/plain", "for signed-in users".getBytes()));
	}

	@Override
	public Class<? extends Page> getHomePage() {
		return FormPage.class;
	}
}
