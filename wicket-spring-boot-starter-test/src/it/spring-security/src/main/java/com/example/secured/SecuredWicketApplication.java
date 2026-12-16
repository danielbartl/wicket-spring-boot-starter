package com.example.secured;

import org.apache.wicket.Page;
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
	}

	@Override
	public Class<? extends Page> getHomePage() {
		return FormPage.class;
	}
}
