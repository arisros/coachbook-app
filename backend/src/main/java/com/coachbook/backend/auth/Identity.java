package com.coachbook.backend.auth;

import com.fasterxml.jackson.annotation.JsonInclude;

// Who a Google login is inside CoachBook: the frontend keeps this in its session and signs its tokens from it.
@JsonInclude(JsonInclude.Include.NON_NULL)
public record Identity(String role, String email, String name, Long customerId, Long coachId) {}
