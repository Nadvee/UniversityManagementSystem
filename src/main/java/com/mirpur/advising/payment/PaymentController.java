package com.mirpur.advising.payment;

import java.util.List;
import java.util.Map;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/payment")
@PreAuthorize("hasRole('STUDENT')")
public class PaymentController {
    public record Initiate(List<Long> itemIds) {}
    public record Outcome(long paymentId, String method) {}

    private final PaymentService service;

    public PaymentController(PaymentService service) { this.service = service; }

    @GetMapping("/invoice") public Map<String, Object> invoice() { return service.invoice(); }
    @GetMapping("/history") public List<Map<String, Object>> history() { return service.history(); }
    @GetMapping("/session/{id}") public Map<String, Object> session(@PathVariable long id) { return service.session(id); }
    @GetMapping("/receipt/{id}") public Map<String, Object> receipt(@PathVariable long id) { return service.receipt(id); }
    @PostMapping("/initiate") public Map<String, Object> initiate(@RequestBody Initiate body) { return service.initiate(body.itemIds()); }
    @PostMapping("/mock/{action}") public Map<String, Object> mock(@PathVariable String action, @RequestBody Outcome body) {
        return service.complete(action, body.paymentId(), body.method());
    }
}
