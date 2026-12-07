package com.mirpur.advising.payment;

import com.mirpur.advising.shared.db.BaseRepository;
import com.mirpur.advising.shared.db.JdbcDatabase;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Repository;

@Repository
public class PaymentRepository extends BaseRepository {
    private static final String TRANSACTION = """
            SELECT p.id,p.invoice_id,p.tran_id,p.amount,p.gateway,p.method,p.status,p.created_at,p.paid_at,
                   u.login_id,u.full_name
            FROM payments p JOIN users u ON u.id=p.student_id
            """;
    private static final String FEE_LINE = """
            SELECT i.id,i.course_code,i.course_name,i.credit,i.amount,i.status
            FROM invoice_items i
            """;

    public PaymentRepository(JdbcDatabase database) { super(database); }

    public void lockStudent(long student) {
        database.one("SELECT user_id FROM students WHERE user_id=? FOR UPDATE", student);
    }

    public void backfillInvoices() {
        database.exec("""
                INSERT INTO invoices(student_id,semester_id)
                SELECT DISTINCT e.student_id,e.semester_id FROM enrollments e
                WHERE e.status='CONFIRMED' AND NOT EXISTS (
                    SELECT 1 FROM invoices v WHERE v.student_id=e.student_id AND v.semester_id=e.semester_id)
                """);
    }

    public void backfillLines(BigDecimal rate) {
        database.exec("""
                INSERT INTO invoice_items(invoice_id,enrollment_id,course_code,course_name,credit,amount,status)
                SELECT v.id,e.id,c.code,c.name,c.credit,c.credit*?,'UNPAID'
                FROM enrollments e JOIN invoices v ON v.student_id=e.student_id AND v.semester_id=e.semester_id
                JOIN sections s ON s.id=e.section_id JOIN courses c ON c.id=s.course_id
                WHERE e.status='CONFIRMED' AND NOT EXISTS (SELECT 1 FROM invoice_items i WHERE i.enrollment_id=e.id)
                """, rate);
    }

    public List<Long> invoiceIds() {
        return database.jdbc().queryForList("SELECT id FROM invoices ORDER BY id", Long.class);
    }

    public void ensureInvoice(long student, long semester) {
        database.exec("""
                INSERT INTO invoices(student_id,semester_id) VALUES(?,?)
                ON DUPLICATE KEY UPDATE semester_id=?
                """, student, semester, semester);
    }

    public long invoiceId(long student, long semester) {
        return database.count("SELECT id FROM invoices WHERE student_id=? AND semester_id=?", student, semester);
    }

    public void ensureLine(long invoice, long enrollment, BigDecimal rate) {
        database.exec("""
                INSERT INTO invoice_items(invoice_id,enrollment_id,course_code,course_name,credit,amount,status)
                SELECT ?,e.id,c.code,c.name,c.credit,c.credit*?,'UNPAID'
                FROM enrollments e JOIN sections s ON s.id=e.section_id JOIN courses c ON c.id=s.course_id
                WHERE e.id=? AND NOT EXISTS (SELECT 1 FROM invoice_items i WHERE i.enrollment_id=e.id)
                """, invoice, rate, enrollment);
        database.exec("""
                UPDATE invoice_items SET status='UNPAID' WHERE enrollment_id=? AND status IN ('CANCELLED','REFUNDED')
                """, enrollment);
    }

    public List<Map<String, Object>> enrollmentLines(long enrollment) {
        return database.list("SELECT id,invoice_id,status FROM invoice_items WHERE enrollment_id=?", enrollment);
    }

    public List<Long> sectionEnrollments(long section) {
        return database.jdbc().queryForList("SELECT id FROM enrollments WHERE section_id=? AND status='CONFIRMED'", Long.class, section);
    }

    public void refresh(long invoice) {
        var totals = database.one("""
                SELECT COALESCE(SUM(CASE WHEN status IN ('UNPAID','PAID') THEN amount ELSE 0 END),0) AS total,
                       COALESCE(SUM(CASE WHEN status='PAID' THEN amount ELSE 0 END),0) AS paid
                FROM invoice_items WHERE invoice_id=?
                """, invoice);
        var total = (BigDecimal) totals.get("total");
        var paid = (BigDecimal) totals.get("paid");
        String status = total.compareTo(paid) == 0 ? "PAID" : paid.signum() == 0 ? "UNPAID" : "PARTIALLY_PAID";
        database.exec("UPDATE invoices SET total_amount=?,paid_amount=?,status=?,updated_at=CURRENT_TIMESTAMP WHERE id=?",
                total, paid, status, invoice);
    }

    public void setLineStatus(long line, String status) {
        database.exec("UPDATE invoice_items SET status=? WHERE id=?", status, line);
    }

    public List<Long> pendingPayments(long line) {
        return database.jdbc().queryForList("""
                SELECT p.id FROM payment_items pi JOIN payments p ON p.id=pi.payment_id
                WHERE pi.invoice_item_id=? AND p.status='INITIATED'
                """, Long.class, line);
    }

    public List<Map<String, Object>> invoice(long student, long semester) {
        return database.list("SELECT id,total_amount,paid_amount,status FROM invoices WHERE student_id=? AND semester_id=?",
                student, semester);
    }

    public List<Map<String, Object>> invoiceLines(long student, long semester) {
        return database.list(FEE_LINE + """
                JOIN invoices v ON v.id=i.invoice_id WHERE v.student_id=? AND v.semester_id=? ORDER BY i.id
                """, student, semester);
    }

    public Map<String, Object> payableLine(long line, long invoice) {
        return database.one(FEE_LINE + """
                JOIN enrollments e ON e.id=i.enrollment_id WHERE i.id=? AND i.invoice_id=? AND e.status='CONFIRMED'
                """, line, invoice);
    }

    public long newPayment(long invoice, long student, BigDecimal amount, String reference, String token) {
        return database.insert("""
                INSERT INTO payments(invoice_id,student_id,amount,gateway,tran_id,callback_token,status)
                VALUES(?,?,?,'MOCK',?,?,'INITIATED')
                """, invoice, student, amount, reference, token);
    }

    public void attachLine(long payment, long line) {
        database.exec("INSERT INTO payment_items(payment_id,invoice_item_id) VALUES(?,?)", payment, line);
    }

    public Map<String, Object> ownedPayment(long payment, long student) {
        return database.one(TRANSACTION + " WHERE p.id=? AND p.student_id=?", payment, student);
    }

    public List<Map<String, Object>> paymentLines(long payment) {
        return database.list(FEE_LINE + """
                JOIN payment_items pi ON pi.invoice_item_id=i.id WHERE pi.payment_id=? ORDER BY i.id
                """, payment);
    }

    public void finish(long payment, String status, String method) {
        database.exec("""
                UPDATE payments SET status=?,method=?,paid_at=CASE WHEN ?='SUCCESS' THEN CURRENT_TIMESTAMP ELSE NULL END
                WHERE id=? AND status='INITIATED'
                """, status, method, status, payment);
    }

    public List<Map<String, Object>> history(long student) {
        return database.list(TRANSACTION + " WHERE p.student_id=? ORDER BY p.id DESC", student);
    }

    public List<Map<String, Object>> transactions(String search) {
        return database.list(TRANSACTION + " WHERE LOWER(u.login_id) LIKE LOWER(?) ORDER BY p.id DESC", search);
    }

    public List<Map<String, Object>> pendingRefunds(String search) {
        return database.list("""
                SELECT i.id,i.course_code,i.amount,i.status,u.login_id FROM invoice_items i
                JOIN invoices v ON v.id=i.invoice_id JOIN users u ON u.id=v.student_id
                WHERE i.status='REFUND_PENDING' AND LOWER(u.login_id) LIKE LOWER(?) ORDER BY i.id DESC
                """, search);
    }

    public List<Map<String, Object>> completedRefunds(String search) {
        return database.list("""
                SELECT r.id,r.amount,r.completed_at,r.note,i.course_code,u.login_id,a.full_name AS completed_by_name
                FROM refund_records r JOIN invoice_items i ON i.id=r.invoice_item_id
                JOIN invoices v ON v.id=i.invoice_id JOIN users u ON u.id=v.student_id
                JOIN users a ON a.id=r.completed_by WHERE LOWER(u.login_id) LIKE LOWER(?) ORDER BY r.id DESC
                """, search);
    }

    public Map<String, Object> adminTotals() {
        return database.one("""
                SELECT (SELECT COALESCE(SUM(amount),0) FROM payments WHERE status='SUCCESS') AS collected,
                       (SELECT COALESCE(SUM(amount),0) FROM invoice_items WHERE status='UNPAID') AS outstanding,
                       (SELECT COUNT(*) FROM invoice_items WHERE status='REFUND_PENDING') AS refund_pending_count
                """);
    }

    public Map<String, Object> refundLine(long id) {
        return database.one("""
                SELECT i.status,i.amount,v.student_id FROM invoice_items i JOIN invoices v ON v.id=i.invoice_id WHERE i.id=?
                """, id);
    }

    public void recordRefund(long line, Object amount, long actor, String note) {
        database.exec("INSERT INTO refund_records(invoice_item_id,amount,completed_by,note) VALUES(?,?,?,?)",
                line, amount, actor, note);
    }
}
