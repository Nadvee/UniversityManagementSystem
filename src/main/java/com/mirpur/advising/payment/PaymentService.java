package com.mirpur.advising.payment;

import com.mirpur.advising.shared.security.Access;
import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import static com.mirpur.advising.shared.db.JdbcDatabase.number;
import static com.mirpur.advising.shared.db.JdbcDatabase.require;
import static com.mirpur.advising.shared.security.FeaturePermission.PAYMENT_ACCESS;

@Service
public class PaymentService {
    private static final BigDecimal RATE = BigDecimal.valueOf(5000);
    private static final Set<String> METHODS = Set.of("Card", "bKash", "Nagad");
    private static final Map<String, String> OUTCOMES = Map.of("success", "SUCCESS", "fail", "FAILED", "cancel", "CANCELLED");
    private final PaymentRepository db;
    private final Access access;

    public PaymentService(PaymentRepository db, Access access) {
        this.db = db;
        this.access = access;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void backfill() {
        db.backfillInvoices();
        db.backfillLines(RATE);
        db.invoiceIds().forEach(db::refresh);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void confirmed(long student, long semester, long enrollment) {
        require(db.enrollmentLines(enrollment).stream().noneMatch(line -> "REFUND_PENDING".equals(line.get("status"))),
                "Complete the pending refund before confirming this course again.");
        db.ensureInvoice(student, semester);
        long invoice = db.invoiceId(student, semester);
        db.ensureLine(invoice, enrollment, RATE);
        db.refresh(invoice);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void dropped(long enrollment) {
        closeEnrollment(enrollment, false);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void removedOffering(long section) {
        db.sectionEnrollments(section).forEach(enrollment -> closeEnrollment(enrollment, true));
    }

    private void closeEnrollment(long enrollment, boolean cancelPayment) {
        for (var row : db.enrollmentLines(enrollment)) {
            long line = number(row, "id");
            var pending = db.pendingPayments(line);
            require(cancelPayment || pending.isEmpty(), "Complete or cancel the pending payment before dropping this course.");
            pending.forEach(id -> db.finish(id, "CANCELLED", null));
            if ("PAID".equals(row.get("status"))) db.setLineStatus(line, "REFUND_PENDING");
            if ("UNPAID".equals(row.get("status"))) db.setLineStatus(line, "CANCELLED");
            db.refresh(number(row, "invoice_id"));
        }
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Map<String, Object> invoice() {
        access.requirePermission(PAYMENT_ACCESS);
        long student = access.id(), semester = db.semester();
        return Map.of("invoices", db.invoice(student, semester), "items", db.invoiceLines(student, semester));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Map<String, Object> initiate(List<Long> items) {
        access.requirePermission(PAYMENT_ACCESS);
        require(items != null && !items.isEmpty() && items.stream().allMatch(Objects::nonNull),
                "Choose at least one unpaid course.");
        long student = access.id(), semester = db.semester();
        db.lockStudent(student);
        var invoices = db.invoice(student, semester);
        require(!invoices.isEmpty(), "You have no invoice for this semester.");
        long invoice = number(invoices.get(0), "id");
        var lines = new HashSet<>(items);
        BigDecimal amount = BigDecimal.ZERO;
        for (long line : lines) {
            var item = db.payableLine(line, invoice);
            require("UNPAID".equals(item.get("status")), "Only unpaid courses can be paid.");
            require(db.pendingPayments(line).isEmpty(), "Resume or cancel the pending payment in Payment history.");
            amount = amount.add((BigDecimal) item.get("amount"));
        }
        long payment = db.newPayment(invoice, student, amount, "UM-" + UUID.randomUUID(), UUID.randomUUID().toString());
        lines.forEach(line -> db.attachLine(payment, line));
        db.audit(student, "PAYMENT_INITIATE", "payment", payment, "Mock payment for BDT " + amount);
        return Map.of("paymentId", payment, "redirectUrl", "/mock-gateway.html?payment=" + payment);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Map<String, Object> complete(String action, long payment, String method) {
        access.requirePermission(PAYMENT_ACCESS);
        require(OUTCOMES.containsKey(action) && method != null && METHODS.contains(method), "Choose a valid mock payment outcome and method.");
        long student = access.id();
        db.lockStudent(student);
        var row = db.ownedPayment(payment, student);
        require("MOCK".equals(row.get("gateway")), "This transaction cannot be completed through the mock gateway.");
        if (!"INITIATED".equals(row.get("status"))) return Map.of("id", payment, "status", row.get("status"));
        String status = OUTCOMES.get(action);
        if ("SUCCESS".equals(status)) {
            var lines = db.paymentLines(payment);
            require(!lines.isEmpty() && lines.stream().allMatch(line -> "UNPAID".equals(line.get("status"))),
                    "These courses are no longer payable.");
            lines.forEach(line -> db.setLineStatus(number(line, "id"), "PAID"));
        }
        db.finish(payment, status, method);
        db.refresh(number(row, "invoice_id"));
        db.audit(student, "PAYMENT_" + status, "payment", payment, "Mock payment for BDT " + row.get("amount"));
        return Map.of("id", payment, "status", status);
    }

    public Map<String, Object> session(long id) {
        access.requirePermission(PAYMENT_ACCESS);
        var row = db.ownedPayment(id, access.id());
        require("MOCK".equals(row.get("gateway")), "This transaction has no mock gateway session.");
        return row;
    }

    public List<Map<String, Object>> history() {
        return db.history(access.id());
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Map<String, Object> receipt(long id) {
        var payment = db.ownedPayment(id, access.id());
        return Map.of("payment", payment, "items", db.paymentLines(id));
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Map<String, Object> overview(String query) {
        String search = "%" + query.trim() + "%";
        return Map.of("totals", db.adminTotals(), "payments", db.transactions(search),
                "refunds", db.pendingRefunds(search), "completedRefunds", db.completedRefunds(search));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Map<String, String> completeRefund(long line, boolean confirmed, String note) {
        require(confirmed, "Confirm that the refund has been handed to the student.");
        String detail = Objects.toString(note, "").trim();
        require(detail.length() <= 500, "Refund notes can contain at most 500 characters.");
        db.lockStudent(number(db.refundLine(line), "student_id"));
        var item = db.refundLine(line);
        if ("REFUNDED".equals(item.get("status"))) return Map.of("message", "Refund already recorded.");
        require("REFUND_PENDING".equals(item.get("status")), "Only pending refunds can be recorded.");
        long admin = access.id();
        db.recordRefund(line, item.get("amount"), admin, detail);
        db.setLineStatus(line, "REFUNDED");
        db.audit(admin, "COMPLETE_REFUND", "invoice_item", line, "Refund recorded for BDT " + item.get("amount"));
        return Map.of("message", "Refund recorded.");
    }
}
