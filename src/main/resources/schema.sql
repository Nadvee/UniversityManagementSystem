CREATE TABLE IF NOT EXISTS departments (id BIGINT AUTO_INCREMENT PRIMARY KEY, code VARCHAR(16) NOT NULL UNIQUE, name VARCHAR(120) NOT NULL, alias VARCHAR(120));
CREATE TABLE IF NOT EXISTS semesters (id BIGINT AUTO_INCREMENT PRIMARY KEY, name VARCHAR(80) NOT NULL UNIQUE, start_date DATE, end_date DATE, is_current BOOLEAN NOT NULL DEFAULT FALSE);
CREATE TABLE IF NOT EXISTS users (id BIGINT AUTO_INCREMENT PRIMARY KEY, login_id VARCHAR(60) NOT NULL UNIQUE, password_hash VARCHAR(100) NOT NULL, role VARCHAR(16) NOT NULL, full_name VARCHAR(120) NOT NULL, active BOOLEAN NOT NULL DEFAULT TRUE, created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, CHECK (role IN ('ADMIN','TEACHER','STUDENT')));
CREATE TABLE IF NOT EXISTS account_password_setup (user_id BIGINT PRIMARY KEY, created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, completed_at TIMESTAMP NULL, FOREIGN KEY (user_id) REFERENCES users(id));
CREATE TABLE IF NOT EXISTS dashboard_tasks (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    title VARCHAR(160) NOT NULL,
    due_date DATE,
    completed BOOLEAN NOT NULL DEFAULT FALSE,
    INDEX ix_dashboard_tasks_owner (user_id, completed, due_date),
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);
CREATE TABLE IF NOT EXISTS account_profiles (
    user_id BIGINT PRIMARY KEY,
    permanent_address VARCHAR(500),
    present_address VARCHAR(500),
    mobile_number VARCHAR(32),
    email VARCHAR(254),
    blood_group VARCHAR(3),
    father_name VARCHAR(120),
    mother_name VARCHAR(120),
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);
CREATE TABLE IF NOT EXISTS permissions (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    code VARCHAR(60) NOT NULL UNIQUE,
    description VARCHAR(200)
);
CREATE TABLE IF NOT EXISTS role_permissions (
    role VARCHAR(16) NOT NULL,
    permission_id BIGINT NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    PRIMARY KEY (role, permission_id),
    FOREIGN KEY (permission_id) REFERENCES permissions(id)
);
CREATE TABLE IF NOT EXISTS user_permission_grants (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    permission_id BIGINT NOT NULL,
    allowed BOOLEAN NOT NULL,
    granted_by BIGINT NOT NULL,
    granted_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    revoked_at TIMESTAMP NULL,
    FOREIGN KEY (user_id) REFERENCES users(id),
    FOREIGN KEY (permission_id) REFERENCES permissions(id),
    FOREIGN KEY (granted_by) REFERENCES users(id),
    INDEX ix_grants (user_id,permission_id,revoked_at)
);
CREATE TABLE IF NOT EXISTS students (user_id BIGINT PRIMARY KEY, student_id VARCHAR(60) NOT NULL UNIQUE, dept_id BIGINT NOT NULL, subject VARCHAR(60), cgpa DECIMAL(4,2), current_semester_id BIGINT, total_credits_completed DECIMAL(6,2) DEFAULT 0, status VARCHAR(20) DEFAULT 'NEW', FOREIGN KEY (user_id) REFERENCES users(id), FOREIGN KEY (dept_id) REFERENCES departments(id), FOREIGN KEY (current_semester_id) REFERENCES semesters(id));
CREATE TABLE IF NOT EXISTS teachers (user_id BIGINT PRIMARY KEY, teacher_id VARCHAR(60) NOT NULL UNIQUE, dept_id BIGINT, designation VARCHAR(80), FOREIGN KEY (user_id) REFERENCES users(id), FOREIGN KEY (dept_id) REFERENCES departments(id));
CREATE TABLE IF NOT EXISTS courses (id BIGINT AUTO_INCREMENT PRIMARY KEY, code VARCHAR(24) NOT NULL UNIQUE, name VARCHAR(120) NOT NULL, credit DECIMAL(4,1) NOT NULL, dept_id BIGINT, CHECK (credit > 0), FOREIGN KEY (dept_id) REFERENCES departments(id));
CREATE TABLE IF NOT EXISTS course_prerequisites (course_id BIGINT NOT NULL, prereq_course_id BIGINT NOT NULL, PRIMARY KEY(course_id,prereq_course_id), FOREIGN KEY (course_id) REFERENCES courses(id), FOREIGN KEY (prereq_course_id) REFERENCES courses(id));
CREATE TABLE IF NOT EXISTS rooms (id BIGINT AUTO_INCREMENT PRIMARY KEY, name VARCHAR(60) NOT NULL UNIQUE, capacity INT NOT NULL);
CREATE TABLE IF NOT EXISTS sections (id BIGINT AUTO_INCREMENT PRIMARY KEY, course_id BIGINT NOT NULL, semester_id BIGINT NOT NULL, section_no VARCHAR(40) NOT NULL, teacher_id BIGINT, room_id BIGINT, capacity INT NOT NULL, seats_taken INT NOT NULL DEFAULT 0, is_offered BOOLEAN NOT NULL DEFAULT TRUE, UNIQUE(course_id,semester_id,section_no), CHECK (capacity > 0), CHECK (seats_taken >= 0 AND seats_taken <= capacity), FOREIGN KEY (course_id) REFERENCES courses(id), FOREIGN KEY (semester_id) REFERENCES semesters(id), FOREIGN KEY (teacher_id) REFERENCES teachers(user_id), FOREIGN KEY (room_id) REFERENCES rooms(id), INDEX ix_section_semester (semester_id,is_offered));
CREATE TABLE IF NOT EXISTS deleted_offerings (section_id BIGINT PRIMARY KEY, original_section_no VARCHAR(40) NOT NULL, deleted_by BIGINT NOT NULL, deleted_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, FOREIGN KEY (section_id) REFERENCES sections(id), FOREIGN KEY (deleted_by) REFERENCES users(id));
CREATE TABLE IF NOT EXISTS section_schedules (id BIGINT AUTO_INCREMENT PRIMARY KEY, section_id BIGINT NOT NULL, day VARCHAR(3) NOT NULL, start_time TIME NOT NULL, end_time TIME NOT NULL, CHECK (day IN ('SAT','SUN','MON','TUE','WED','THU')), CHECK (start_time < end_time), FOREIGN KEY (section_id) REFERENCES sections(id), INDEX ix_schedule (section_id,day,start_time,end_time));
CREATE TABLE IF NOT EXISTS teacher_course_choices (id BIGINT AUTO_INCREMENT PRIMARY KEY, teacher_id BIGINT NOT NULL, course_id BIGINT NOT NULL, semester_id BIGINT NOT NULL, source VARCHAR(12) NOT NULL, status VARCHAR(16) NOT NULL, confirmed_at TIMESTAMP NULL, assigned_section_id BIGINT, decided_by BIGINT, decided_at TIMESTAMP NULL, UNIQUE(teacher_id,course_id,semester_id), FOREIGN KEY (teacher_id) REFERENCES teachers(user_id), FOREIGN KEY (course_id) REFERENCES courses(id), FOREIGN KEY (semester_id) REFERENCES semesters(id), FOREIGN KEY (assigned_section_id) REFERENCES sections(id), FOREIGN KEY (decided_by) REFERENCES users(id));
CREATE TABLE IF NOT EXISTS enrollments (id BIGINT AUTO_INCREMENT PRIMARY KEY, student_id BIGINT NOT NULL, section_id BIGINT NOT NULL, semester_id BIGINT NOT NULL, status VARCHAR(16) NOT NULL, confirmed_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, dropped_at TIMESTAMP NULL, drop_reason VARCHAR(1000), UNIQUE(student_id,section_id), FOREIGN KEY (student_id) REFERENCES students(user_id), FOREIGN KEY (section_id) REFERENCES sections(id), FOREIGN KEY (semester_id) REFERENCES semesters(id));
CREATE TABLE IF NOT EXISTS invoices (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, student_id BIGINT NOT NULL, semester_id BIGINT NOT NULL,
    total_amount DECIMAL(12,2) DEFAULT 0, paid_amount DECIMAL(12,2) DEFAULT 0, status VARCHAR(20) DEFAULT 'UNPAID',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    UNIQUE(student_id,semester_id), FOREIGN KEY (student_id) REFERENCES students(user_id),
    FOREIGN KEY (semester_id) REFERENCES semesters(id)
);
CREATE TABLE IF NOT EXISTS invoice_items (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, invoice_id BIGINT NOT NULL, enrollment_id BIGINT NOT NULL UNIQUE,
    course_code VARCHAR(24) NOT NULL, course_name VARCHAR(120) NOT NULL, credit DECIMAL(4,1) NOT NULL,
    amount DECIMAL(12,2) NOT NULL, status VARCHAR(24) DEFAULT 'UNPAID',
    FOREIGN KEY (invoice_id) REFERENCES invoices(id), FOREIGN KEY (enrollment_id) REFERENCES enrollments(id)
);
CREATE TABLE IF NOT EXISTS payments (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, invoice_id BIGINT NOT NULL, student_id BIGINT NOT NULL,
    amount DECIMAL(12,2) NOT NULL, gateway VARCHAR(30) NOT NULL, tran_id VARCHAR(80) NOT NULL UNIQUE,
    callback_token VARCHAR(100) NOT NULL, val_id VARCHAR(100), method VARCHAR(20), status VARCHAR(16) NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, paid_at TIMESTAMP NULL, gateway_response TEXT,
    FOREIGN KEY (invoice_id) REFERENCES invoices(id), FOREIGN KEY (student_id) REFERENCES students(user_id)
);
CREATE TABLE IF NOT EXISTS payment_items (
    payment_id BIGINT NOT NULL, invoice_item_id BIGINT NOT NULL, PRIMARY KEY(payment_id,invoice_item_id),
    FOREIGN KEY (payment_id) REFERENCES payments(id), FOREIGN KEY (invoice_item_id) REFERENCES invoice_items(id)
);
CREATE TABLE IF NOT EXISTS refund_records (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, invoice_item_id BIGINT NOT NULL, amount DECIMAL(12,2) NOT NULL,
    completed_by BIGINT NOT NULL, completed_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, note VARCHAR(500) NOT NULL DEFAULT '',
    FOREIGN KEY (invoice_item_id) REFERENCES invoice_items(id), FOREIGN KEY (completed_by) REFERENCES users(id),
    INDEX ix_refund_item (invoice_item_id)
);
CREATE TABLE IF NOT EXISTS attendance_records (
    enrollment_id BIGINT NOT NULL,
    class_date DATE NOT NULL,
    status VARCHAR(7) NOT NULL,
    PRIMARY KEY (enrollment_id, class_date),
    CHECK (status IN ('PRESENT', 'ABSENT')),
    FOREIGN KEY (enrollment_id) REFERENCES enrollments(id) ON DELETE CASCADE
);
CREATE TABLE IF NOT EXISTS gradebooks (
    section_id BIGINT PRIMARY KEY,
    revision BIGINT NOT NULL DEFAULT 0,
    calculated_revision BIGINT NULL,
    FOREIGN KEY (section_id) REFERENCES sections(id)
);
CREATE TABLE IF NOT EXISTS section_assessments (
    section_id BIGINT NOT NULL,
    assessment VARCHAR(16) NOT NULL,
    total_marks DECIMAL(8,2) NOT NULL,
    PRIMARY KEY (section_id, assessment),
    CHECK (total_marks > 0),
    CHECK (assessment IN ('QUIZ_1','QUIZ_2','MID_TERM','FINAL','ASSIGNMENT')),
    FOREIGN KEY (section_id) REFERENCES sections(id)
);
CREATE TABLE IF NOT EXISTS assessment_marks (
    section_id BIGINT NOT NULL,
    assessment VARCHAR(16) NOT NULL,
    student_id BIGINT NOT NULL,
    obtained_marks DECIMAL(8,2) NOT NULL,
    PRIMARY KEY (section_id, assessment, student_id),
    CHECK (obtained_marks >= 0),
    FOREIGN KEY (section_id, assessment) REFERENCES section_assessments(section_id, assessment),
    FOREIGN KEY (student_id) REFERENCES students(user_id)
);
CREATE TABLE IF NOT EXISTS results (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    student_id BIGINT NOT NULL,
    course_id BIGINT NOT NULL,
    section_id BIGINT NOT NULL,
    semester_id BIGINT NOT NULL,
    grade VARCHAR(3) NOT NULL,
    grade_point DECIMAL(3,2) NOT NULL,
    credit DECIMAL(4,1) NOT NULL,
    status VARCHAR(16) NOT NULL,
    entered_by BIGINT,
    entered_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    UNIQUE(student_id,section_id),
    FOREIGN KEY (student_id) REFERENCES students(user_id),
    FOREIGN KEY (course_id) REFERENCES courses(id),
    FOREIGN KEY (section_id) REFERENCES sections(id),
    FOREIGN KEY (semester_id) REFERENCES semesters(id),
    FOREIGN KEY (entered_by) REFERENCES users(id),
    INDEX ix_result_student (student_id,status,semester_id)
);
CREATE TABLE IF NOT EXISTS published_assessment_marks (
    result_id BIGINT NOT NULL,
    assessment VARCHAR(16) NOT NULL,
    total_marks DECIMAL(8,2) NOT NULL,
    obtained_marks DECIMAL(8,2) NOT NULL,
    PRIMARY KEY (result_id, assessment),
    CHECK (total_marks > 0 AND obtained_marks >= 0 AND obtained_marks <= total_marks),
    FOREIGN KEY (result_id) REFERENCES results(id)
);
CREATE TABLE IF NOT EXISTS advising_windows (id BIGINT AUTO_INCREMENT PRIMARY KEY, semester_id BIGINT NOT NULL, name VARCHAR(100) NOT NULL, start_at TIMESTAMP NOT NULL, end_at TIMESTAMP NOT NULL, duration_minutes INT DEFAULT 120, status VARCHAR(16) NOT NULL, created_by BIGINT, CHECK (start_at < end_at), FOREIGN KEY (semester_id) REFERENCES semesters(id), FOREIGN KEY (created_by) REFERENCES users(id));
CREATE TABLE IF NOT EXISTS advising_holds (id BIGINT AUTO_INCREMENT PRIMARY KEY, student_id BIGINT NOT NULL, section_id BIGINT NOT NULL, window_id BIGINT, source VARCHAR(16) NOT NULL, selected_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, expires_at TIMESTAMP NOT NULL, status VARCHAR(16) NOT NULL, FOREIGN KEY (student_id) REFERENCES students(user_id), FOREIGN KEY (section_id) REFERENCES sections(id), INDEX ix_holds_expiry (status,expires_at), INDEX ix_holds_student (student_id,section_id,status), FOREIGN KEY (window_id) REFERENCES advising_windows(id));
CREATE TABLE IF NOT EXISTS advising_rules (id BIGINT AUTO_INCREMENT PRIMARY KEY, semester_id BIGINT NOT NULL UNIQUE, min_credit DECIMAL(4,1), max_credit DECIMAL(4,1), drop_deadline DATE, advising_deadline DATE, drop_rules_text VARCHAR(2000), prerequisite_rules_text VARCHAR(2000), probation_cgpa_threshold DECIMAL(3,2), FOREIGN KEY (semester_id) REFERENCES semesters(id));
CREATE TABLE IF NOT EXISTS credit_limit_bands (id BIGINT AUTO_INCREMENT PRIMARY KEY, rule_id BIGINT NOT NULL, min_cgpa DECIMAL(3,2), max_cgpa DECIMAL(3,2), status_label VARCHAR(60), min_credit DECIMAL(4,1), max_credit DECIMAL(4,1), FOREIGN KEY (rule_id) REFERENCES advising_rules(id));
CREATE TABLE IF NOT EXISTS advising_window_sections (window_id BIGINT NOT NULL, section_id BIGINT NOT NULL, PRIMARY KEY(window_id,section_id), FOREIGN KEY (window_id) REFERENCES advising_windows(id), FOREIGN KEY (section_id) REFERENCES sections(id));
CREATE TABLE IF NOT EXISTS pre_advising_list (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    student_id BIGINT NOT NULL,
    section_id BIGINT NOT NULL,
    semester_id BIGINT NOT NULL,
    added_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (student_id, section_id),
    FOREIGN KEY (student_id) REFERENCES students(user_id),
    FOREIGN KEY (section_id) REFERENCES sections(id),
    FOREIGN KEY (semester_id) REFERENCES semesters(id)
);
CREATE TABLE IF NOT EXISTS notices (id BIGINT AUTO_INCREMENT PRIMARY KEY, title VARCHAR(160) NOT NULL, body VARCHAR(3000) NOT NULL, category VARCHAR(20) NOT NULL, related_window_id BIGINT, published_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, expires_at TIMESTAMP NULL, FOREIGN KEY (related_window_id) REFERENCES advising_windows(id));
CREATE TABLE IF NOT EXISTS audit_logs (id BIGINT AUTO_INCREMENT PRIMARY KEY, actor_id BIGINT, action VARCHAR(80) NOT NULL, entity VARCHAR(60), entity_id BIGINT, detail VARCHAR(2000), created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, FOREIGN KEY (actor_id) REFERENCES users(id), INDEX ix_audit_time (created_at));
CREATE TABLE IF NOT EXISTS prerequisite_records (id BIGINT AUTO_INCREMENT PRIMARY KEY, student_id BIGINT NOT NULL, course_id BIGINT NOT NULL, semester_id BIGINT NOT NULL, passed BOOLEAN NOT NULL, recorded_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, FOREIGN KEY (student_id) REFERENCES students(user_id), FOREIGN KEY (course_id) REFERENCES courses(id), FOREIGN KEY (semester_id) REFERENCES semesters(id), INDEX ix_prerequisite_record (student_id,course_id,semester_id));
