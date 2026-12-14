package com.coachbook.frontend.security;

public record Identity(String role, String email, String name, Long customerId, Long coachId) {}
