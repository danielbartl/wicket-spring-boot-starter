package com.example.secured;

import org.apache.wicket.ajax.AjaxRequestTarget;
import org.apache.wicket.ajax.markup.html.form.AjaxButton;
import org.apache.wicket.markup.html.WebPage;
import org.apache.wicket.markup.html.form.Form;
import org.apache.wicket.request.resource.CssResourceReference;
import org.apache.wicket.markup.head.CssHeaderItem;
import org.apache.wicket.markup.head.IHeaderResponse;

/** A stateful page with a plain form and an Ajax form, neither carrying a Spring CSRF token. */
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
		Form<Void> ajaxForm = new Form<>("ajaxForm");
		ajaxForm.add(new AjaxButton("save") {
			private static final long serialVersionUID = 1L;

			@Override
			protected void onSubmit(AjaxRequestTarget target) {
				target.appendJavaScript("saved();");
			}
		});
		add(ajaxForm);
	}

	@Override
	public void renderHead(IHeaderResponse response) {
		response.render(CssHeaderItem.forReference(new CssResourceReference(FormPage.class, "style.css")));
	}
}
