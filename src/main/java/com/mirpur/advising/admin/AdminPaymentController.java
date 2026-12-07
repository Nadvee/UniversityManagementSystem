package com.mirpur.advising.admin;

import com.mirpur.advising.payment.PaymentService;
import java.util.Map;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin")
public class AdminPaymentController {
    public record Refund(boolean cashPaid, String note) {}
    private final PaymentService payments;

    public AdminPaymentController(PaymentService payments) { this.payments = payments; }

    @GetMapping("/payments")
    public Map<String, Object> overview(@RequestParam(defaultValue = "") String q) {
        return payments.overview(q);
    }

    @PostMapping("/refunds/{id}/complete")
    public Map<String, String> refund(@PathVariable long id, @RequestBody Refund body) {
        return payments.completeRefund(id, body.cashPaid(), body.note());
    }
}
