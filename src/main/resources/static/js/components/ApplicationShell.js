import { Component } from '../core/Component.js';
export class ApplicationShell extends Component {
    #menus = {
        STUDENT: [['dashboard', 'Dashboard', '◫'], ['profile', 'Profile', '♧'], ['rules', 'Advising Rules', '☷'], ['pre-advising', 'Pre-Advising', '▤'], ['advising', 'Advising', '▤'], ['routine', 'Class Routine', '▦'], ['drop', 'Semester Drop', '⊖'], ['grade-report', 'Grade Report', '▤'], ['payment', 'Payment', '▣']],
        TEACHER: [['dashboard', 'Dashboard', '◫'], ['profile', 'Profile', '♧'], ['course-selection', 'Course Selection', '▤'], ['my-courses', 'My Courses', '▦'], ['attendance', 'Attendance', '✓'], ['grade-entry', 'Grade Entry', '▤']],
        ADMIN: [['dashboard', 'Dashboard', '◫'], ['teachers', 'Teachers', '♧'], ['students', 'Students', '♧'], ['teacher-requests', 'Teacher Requests', '☷'], ['offerings', 'Course Offerings', '▤'], ['routine', 'Class Routine', '▦'], ['advising-control', 'Advising Control', '◷'], ['permissions', 'Permissions', '⚿'], ['payments', 'Payments', '▣'], ['audit', 'Audit Log', '≡'], ['alumni-card', 'Alumni Card', '▣']]
    };
    render(user, page) {
        const { $, esc } = this.dependencies;
        const role = this.#menus[user.role];
        const workspace = user.role.toLowerCase();
        const roleName = workspace.charAt(0).toUpperCase() + workspace.slice(1);
        const title = role.find(([key]) => key === page)?.[1] ||
            ({ 'payment-receipt': 'Payment Receipt', 'mock-gateway': 'Mock Payment Gateway' }[page] || 'Dashboard');
        const date = new Intl.DateTimeFormat('en-GB', {
            weekday: 'short', day: 'numeric', month: 'short', year: 'numeric', timeZone: 'Asia/Dhaka'
        }).format();
        const navigation = role.map(([key, label, icon]) =>
            '<a' + (page === key ? ' class="active" aria-current="page"' : '') + ' href="/' + workspace + '/' + key +
            '.html"><span class="nav-icon" aria-hidden="true">' + icon + '</span><span class="nav-text">' + label + '</span></a>'
        ).join('');
        document.title = title + ' | University of Mirpur';
        $('#app').innerHTML =
            '<aside class="sidebar" id="workspace-sidebar" data-workspace="' + workspace + '">' +
                '<div class="sidebar-masthead"><a class="brand" href="/' + workspace + '/dashboard.html" aria-label="University of Mirpur ' + roleName + ' dashboard">' +
                '<img class="university-logo" src="/images/university-of-mirpur.png" width="960" height="960" alt="University of Mirpur">' +
                '<small>ACADEMIC PORTAL</small></a>' +
                '<button class="menu-close" type="button" aria-label="Close navigation">×</button></div>' +
                '<div class="nav-label">' + roleName + ' workspace</div><nav class="nav-items">' + navigation + '</nav>' +
            '</aside><dialog class="workspace-drawer" id="workspace-drawer" aria-label="' + roleName + ' navigation"></dialog>' +
            '<div class="shell" data-workspace="' + workspace + '"><header class="topbar">' +
                '<button class="menu-toggle" type="button" aria-label="Open navigation" aria-controls="workspace-drawer" aria-haspopup="dialog" aria-expanded="false">☰</button>' +
                (page === 'dashboard' ? '<button type="button" id="dashboard-search" class="dashboard-search-trigger" data-action="dashboard-search" ' +
                    'aria-label="Search dashboard" aria-haspopup="dialog"><span class="search-glass" aria-hidden="true"></span>' +
                    '<span>Search dashboard</span><kbd aria-hidden="true">Ctrl K</kbd></button>' :
                    '<span class="topbar-label">' + roleName + ' workspace</span>') +
                '<div class="user-block"><span class="avatar" aria-hidden="true">' + esc(user.full_name.slice(0, 1)) + '</span>' +
                '<div><strong>' + esc(user.full_name) + '</strong><small>' + roleName + '</small></div>' +
                '<button type="button" class="btn small light" data-action="logout">Sign out</button></div></header>' +
                '<main class="main"><div class="print-brand">University of Mirpur</div>' +
                '<div class="page-heading"><div><h1>' + esc(title) + '</h1><p class="subtitle" id="subtitle"></p></div>' +
                '<span class="date-chip">' + esc(date) + '</span></div><div id="content"><div class="loading">Loading your workspace…</div></div></main>' +
                '<footer class="footer">© ' + new Date().getFullYear() + ' University of Mirpur · Course Selection &amp; Advising System</footer></div>';
    }

    bindNavigation() {
        const { $ } = this.dependencies;
        const sidebar = $('#workspace-sidebar');
        const drawer = $('#workspace-drawer');
        const trigger = $('.menu-toggle');
        const close = $('.menu-close', sidebar);
        const mobile = window.matchMedia('(max-width: 720px)');
        const listener = { signal: this.signal };
        const search = $('#dashboard-search');
        if (search) document.addEventListener('keydown', event => {
            if ((event.ctrlKey || event.metaKey) && event.key.toLowerCase() === 'k' && !document.querySelector('dialog[open]')) {
                event.preventDefault();
                search.click();
            }
        }, listener);

        trigger.addEventListener('click', () => {
            drawer.append(sidebar);
            drawer.showModal();
            trigger.setAttribute('aria-expanded', 'true');
            ($('[aria-current="page"]', sidebar) || close).focus();
        }, listener);
        close.addEventListener('click', () => drawer.close(), listener);
        drawer.addEventListener('click', event => {
            if (event.target === drawer) drawer.close();
        }, listener);
        drawer.addEventListener('close', () => {
            if (drawer.open) return;
            drawer.before(sidebar);
            trigger.setAttribute('aria-expanded', 'false');
            if (mobile.matches) trigger.focus();
        }, listener);
        mobile.addEventListener('change', () => {
            if (!mobile.matches && drawer.open) drawer.close();
        }, listener);
    }
}
