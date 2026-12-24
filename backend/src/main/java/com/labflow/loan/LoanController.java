package com.labflow.loan;

import com.labflow.auth.Auth;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestParam;

@RestController
@RequestMapping("/api")
public class LoanController {
    private final Auth auth;
    private final LoanService loans;

    public LoanController(Auth auth, LoanService loans) {
        this.auth = auth;
        this.loans = loans;
    }

    @GetMapping("/loans")
    Object list(HttpServletRequest request) {
        var user=auth.user(request);
        return loans.list(user, !user.staff() || user.admin());
    }

    @GetMapping("/loans/history")
    Object history(HttpServletRequest request, @RequestParam(defaultValue="0") int page,
                   @RequestParam(defaultValue="ALL") String scope) {
        return loans.history(auth.user(request), page, scope);
    }
}
