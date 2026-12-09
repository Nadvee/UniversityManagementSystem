import { Component } from '../core/Component.js';

const DAY_NAMES = new Map([
    ['SAT', 'Saturday'], ['SUN', 'Sunday'], ['MON', 'Monday'], ['TUE', 'Tuesday'],
    ['WED', 'Wednesday'], ['THU', 'Thursday'], ['FRI', 'Friday']
]);

export class DashboardSchedule extends Component {
    #content;
    #title;
    #href;
    #day = new Intl.DateTimeFormat('en-US', { weekday: 'short', timeZone: 'Asia/Dhaka' }).format().toUpperCase();
    #slots = new Map();
    #measure = 'classes';

    constructor(kit, content, { title, href }) {
        super(kit);
        this.#content = content;
        this.#title = title;
        this.#href = href;
    }

    render(rows) {
        const { panel, body, esc } = this.dependencies;
        this.#slots = new Map([...DAY_NAMES.keys()].map(day => [day, []]));
        for (const row of rows) this.#slots.get(row.day)?.push(row);
        return panel(this.#title, body('<div class="dashboard-schedule-split">' +
            '<div id="dashboard-day-classes" aria-live="polite">' + this.#classList() + '</div>' +
            '<div class="dashboard-weekly-chart"><div class="chart-heading"><label for="dashboard-measure">This week</label>' +
            '<select id="dashboard-measure" aria-label="Weekly chart measure"><option value="classes">Classes</option>' +
            '<option value="hours"' + (this.#measure === 'hours' ? ' selected' : '') + '>Hours</option></select></div>' +
            '<div class="dashboard-week" role="radiogroup" aria-label="Choose a day" data-measure="' + this.#measure + '">' + this.#bars() + '</div></div></div>'),
            '', '<a class="dashboard-panel-link" href="' + esc(this.#href) + '">Full routine <span aria-hidden="true">→</span></a>');
    }

    #bars() {
        const minutes = time => Number(time.slice(0, 2)) * 60 + Number(time.slice(3, 5));
        const totals = [...this.#slots].map(([day, slots]) => ({
            day, count: slots.length, hours: slots.reduce((sum, slot) => sum + minutes(slot.end_time) - minutes(slot.start_time), 0) / 60
        }));
        const peak = Math.max(1, ...totals.map(total => Math.max(total.count, total.hours)));
        return totals.map(total => {
            const { day, count, hours } = total;
            const name = DAY_NAMES.get(day);
            const formattedHours = Number(hours.toFixed(2));
            const description = name + ', ' + count + (count === 1 ? ' class' : ' classes') + ', ' + formattedHours + (hours === 1 ? ' hour' : ' hours');
            return '<label class="dashboard-day"><input type="radio" name="dashboard-day" id="dashboard-day-' + day +
                '" value="' + day + '"' + (this.#day === day ? ' checked' : '') + ' aria-controls="dashboard-day-classes" aria-label="' +
                description + '" title="' + description + '">' +
                '<span class="dashboard-day-count" aria-hidden="true"><span class="class-count">' + count +
                '</span><span class="hour-count">' + formattedHours + '</span></span><span class="dashboard-day-track" aria-hidden="true">' +
                '<span style="--class-fill:' + (count * 100 / peak) + '%;--hour-fill:' + (hours * 100 / peak) + '%"></span></span>' +
                '<span class="dashboard-day-label">' + name.slice(0, 3) + '</span></label>';
        }).join('');
    }

    bind() {
        const { $ } = this.dependencies;
        this.#content.addEventListener('change', ({ target }) => {
            if (target.id === 'dashboard-measure') {
                this.#measure = target.value === 'hours' ? 'hours' : 'classes';
                $('.dashboard-week', this.#content).dataset.measure = this.#measure;
                return;
            }
            if (target.name !== 'dashboard-day' || !DAY_NAMES.has(target.value)) return;
            this.#day = target.value;
            $('#dashboard-day-classes', this.#content).innerHTML = this.#classList();
        }, { signal: this.signal });
    }

    #classList() {
        const { esc } = this.dependencies;
        const slots = [...(this.#slots.get(this.#day) || [])].sort((a, b) => a.start_time.localeCompare(b.start_time));
        const today = new Intl.DateTimeFormat('en-US', { weekday: 'short', timeZone: 'Asia/Dhaka' }).format().toUpperCase();
        const heading = '<h3 class="dashboard-day-heading">' + (today === this.#day ? 'Today · ' : '') + esc(DAY_NAMES.get(this.#day)) + '</h3>';
        if (!slots.length) return heading + '<p class="dashboard-empty">No classes scheduled for this day.</p>';
        return heading + '<ol class="dashboard-classes">' + slots.map(row => {
            const meta = [row.code, row.section_no ? 'Section ' + row.section_no : '', row.faculty].filter(Boolean);
            return '<li><span class="dashboard-class-time"><strong>' + esc(row.start_time.slice(0, 5)) +
                '</strong><small>' + esc(row.end_time.slice(0, 5)) + '</small></span><div class="dashboard-class-title">' +
                '<strong>' + esc(row.name || row.code) + '</strong><small>' + esc(meta.join(' · ')) +
                '</small></div><span class="dashboard-class-room">' + esc(row.room || 'Room to be announced') + '</span></li>';
        }).join('') + '</ol>';
    }
}
