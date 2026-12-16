package com.example.secured;

import org.apache.wicket.markup.html.WebPage;
import org.apache.wicket.markup.html.form.Form;

public class FormPage extends WebPage {
	private static final long serialVersionUID = 1L;

	public FormPage() {
		add(new Form<Void>("form") {
			private static final long serialVersionUID = 1L;

			@Override
			protected void onSubmit() {
				setResponsePage(DonePage.class);
			}
		});
	}
}
