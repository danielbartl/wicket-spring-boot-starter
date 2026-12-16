package com.example.secured;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class EchoController {

	@PostMapping("/api/echo")
	public String echo() {
		return "echo";
	}
}
