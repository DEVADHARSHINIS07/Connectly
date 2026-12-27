package com.connectly.connectly.controller;

import com.connectly.connectly.service.AccountService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class AccountController {
    public record EmailRequest(String email) {}
    public record ResetRequest(String email, String otp, String newPassword) {}
    public record ChangePasswordRequest(String currentPassword, String newPassword) {}
    public record DeleteAccountRequest(String password) {}

    private final AccountService accounts;

    public AccountController(AccountService accounts) { this.accounts = accounts; }

    @PostMapping("/auth/forgot-password")
    public Map<String, String> forgot(@RequestBody EmailRequest r) {
        accounts.forgotPassword(r.email());
        return Map.of("message", "If the account exists, an OTP has been sent");
    }

    @PostMapping("/auth/reset-password")
    public Map<String, String> reset(@RequestBody ResetRequest r) {
        accounts.resetPassword(r.email(), r.otp(), r.newPassword());
        return Map.of("message", "Password reset. Please log in.");
    }

    @PostMapping("/account/change-password")
    public Map<String, String> change(@RequestBody ChangePasswordRequest r, Authentication a,
                                      @RequestHeader("Authorization") String header) {
        accounts.changePassword(a.getName(), r.currentPassword(), r.newPassword(), accounts.sessionId(header));
        return Map.of("message", "Password changed");
    }

    @GetMapping("/account/sessions")
    public List<AccountService.SessionInfo> sessions(Authentication a, @RequestHeader("Authorization") String header) {
        return accounts.sessions(a.getName(), accounts.sessionId(header));
    }

    @DeleteMapping("/account/sessions/{id}")
    public void revoke(@PathVariable Long id, Authentication a) { accounts.logout(a.getName(), id); }

    @PostMapping("/account/logout")
    public void logout(Authentication a, @RequestHeader("Authorization") String header) {
        accounts.logout(a.getName(), accounts.sessionId(header));
    }

    @PostMapping("/account/delete")
    public void delete(@RequestBody DeleteAccountRequest r, Authentication a) {
        accounts.deleteAccount(a.getName(), r.password());
    }
}
