package com.example.wicket;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Constructor-injected like most services, so it has no default constructor: Wicket can only
 * proxy it for {@code @SpringBean} with Objenesis on the runtime classpath.
 */
@Service
public class GreetingService {

	private final String greeting;

	public GreetingService(@Value("${demo.greeting:Hello from a Spring bean}") String greeting) {
		this.greeting = greeting;
	}

	public String greet() {
		return greeting;
	}
}
