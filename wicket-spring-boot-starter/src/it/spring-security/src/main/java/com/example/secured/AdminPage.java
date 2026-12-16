package com.example.secured;

import org.apache.wicket.markup.html.WebPage;
import org.apache.wicket.markup.html.basic.Label;
import org.apache.wicket.spring.injection.annot.SpringBean;

/** Loads its data from a service that refuses anyone but administrators. */
public class AdminPage extends WebPage {
	private static final long serialVersionUID = 1L;

	@SpringBean
	private AdminService adminService;

	public AdminPage() {
		add(new Label("secret", adminService.secret()));
	}
}
