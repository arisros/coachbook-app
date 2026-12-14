package com.coachbook.backend.auth;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// Only the frontend, signing as SYSTEM right after Google has confirmed an email, may call this.
@RestController
@RequestMapping("/auth")
public class AuthController {

    @Autowired
    private AuthService authService;

    @PostMapping("/resolve")
    public ResponseEntity<AuthResponse> resolve(@RequestBody ResolveRequest request) {
        return ResponseEntity.ok(new AuthResponse(authService.resolve(request)));
    }
}
