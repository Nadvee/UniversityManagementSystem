export class AlumniCard {
    #canvas;
    #context;

    constructor(canvas) {
        this.#canvas = canvas;
        this.#context = canvas.getContext('2d');
        if (!this.#context) throw new Error('Your browser could not open the card preview.');
    }

    render({ name, id, department }, photo) {
        const canvas = this.#canvas;
        const ctx = this.#context;
        const center = canvas.width / 2;
        const navy = '#112d4e';
        const gold = '#e7b448';
        const muted = '#53647b';
        ctx.textBaseline = 'middle';
        ctx.imageSmoothingQuality = 'high';

        ctx.fillStyle = '#ffffff';
        ctx.fillRect(0, 0, canvas.width, canvas.height);
        ctx.fillStyle = navy;
        ctx.fillRect(0, 0, canvas.width, 218);
        ctx.fillRect(0, canvas.height - 24, canvas.width, 24);
        ctx.fillStyle = gold;
        ctx.fillRect(0, 218, canvas.width, 7);

        // Match the gold M shield used in the portal sidebar.
        ctx.beginPath();
        ctx.moveTo(center - 34, 30);
        ctx.lineTo(center + 34, 30);
        ctx.lineTo(center + 34, 86);
        ctx.lineTo(center, 106);
        ctx.lineTo(center - 34, 86);
        ctx.closePath();
        ctx.fill();
        this.#text('M', center, 64, 40, navy, { family: 'Georgia, serif' });
        this.#text('University of Mirpur', center, 145, 39, '#ffffff', { family: 'Georgia, serif' });
        this.#text('ALUMNI CARD', center, 189, 22, gold);

        this.#portrait(photo, center);

        this.#text('FULL NAME', center, 588, 18, muted);
        this.#text(name || '—', center, 637, 47, navy, { maxWidth: 526 });
        ctx.fillStyle = '#dce4ed';
        ctx.fillRect(56, 699, canvas.width - 112, 2);

        this.#text('STUDENT ID', 56, 751, 18, muted, { align: 'left' });
        this.#text(id || '—', 56, 794, 33, navy, { align: 'left', maxWidth: 526 });
        this.#text('DEPARTMENT', 56, 860, 18, muted, { align: 'left' });
        this.#text(department || '—', 56, 903, 33, navy, { align: 'left', maxWidth: 526 });
    }

    #portrait(photo, center) {
        const ctx = this.#context;
        const width = 230;
        const height = 270;
        const x = center - width / 2;
        const y = 259;
        ctx.fillStyle = '#dce4ed';
        ctx.fillRect(x - 5, y - 5, width + 10, height + 10);
        ctx.fillStyle = '#edf2f7';
        ctx.fillRect(x, y, width, height);
        if (!photo) {
            this.#text('Photo', center, y + height / 2, 28, '#53647b');
            return;
        }

        const scale = Math.max(width / photo.width, height / photo.height);
        const cropWidth = width / scale;
        const cropHeight = height / scale;
        ctx.drawImage(photo, (photo.width - cropWidth) / 2, (photo.height - cropHeight) / 2,
            cropWidth, cropHeight, x, y, width, height);
    }

    #text(text, x, y, size, color, { align = 'center', family = '"Segoe UI", Arial, sans-serif', maxWidth } = {}) {
        const ctx = this.#context;
        ctx.fillStyle = color;
        ctx.font = '700 ' + size + 'px ' + family;
        ctx.textAlign = align;
        if (maxWidth) ctx.fillText(text, x, y, maxWidth);
        else ctx.fillText(text, x, y);
    }

    download(id) {
        const safeId = id.replace(/[^\p{L}\p{N}_-]+/gu, '-').replace(/^-+|-+$/g, '');
        const link = document.createElement('a');
        link.download = 'alumni-card' + (safeId ? '-' + safeId : '') + '.png';
        link.href = this.#canvas.toDataURL('image/png');
        link.click();
    }
}
