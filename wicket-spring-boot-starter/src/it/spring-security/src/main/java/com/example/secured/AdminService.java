package com.example.secured;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;

@Service
public class AdminService {

	@PreAuthorize("hasRole('ADMIN')")
	public String secret() {
		return "for administrators";
	}
}
