package com.example.secured;

import org.apache.wicket.markup.html.WebPage;

public class MissingTicketPage extends WebPage {
	private static final long serialVersionUID = 1L;

	public MissingTicketPage() {
		throw new TicketNotFoundException("no such ticket");
	}
}
