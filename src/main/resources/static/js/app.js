// Spring Security rejects POST requests without the CSRF token. Thymeleaf puts the token in
// every <form>, and this adds it as a header to HTMX requests too (layout.html has the meta tags).
document.addEventListener('htmx:configRequest', (event) => {
    const header = document.querySelector('meta[name="csrf-header"]')?.content;
    const token = document.querySelector('meta[name="csrf-token"]')?.content;
    if (header && token) {
        event.detail.headers[header] = token;
    }
});

// Forms with data-confirm="..." ask before submitting (used for delete buttons).
document.addEventListener('submit', (event) => {
    const message = event.target.dataset?.confirm;
    if (message && !window.confirm(message)) {
        event.preventDefault();
    }
});

// Theme: "system" (follow the OS), "light" or "dark", remembered in localStorage.
// layout.html applies the saved choice before the page paints, so there is no flash of the wrong theme.
(() => {
    const root = document.documentElement;
    const media = window.matchMedia('(prefers-color-scheme: dark)');

    const apply = (choice) => {
        const dark = choice === 'dark' || (choice === 'system' && media.matches);
        root.setAttribute('data-bs-theme', dark ? 'dark' : 'light');
        root.dataset.themeChoice = choice;
        document.querySelectorAll('[data-theme-value]').forEach((button) => {
            button.setAttribute('aria-pressed', String(button.dataset.themeValue === choice));
        });
    };

    const saved = () => localStorage.getItem('gs-theme') || 'system';

    document.addEventListener('click', (event) => {
        const button = event.target.closest('[data-theme-value]');
        if (button) {
            localStorage.setItem('gs-theme', button.dataset.themeValue);
            apply(button.dataset.themeValue);
        }
    });
    // Follow the OS live when the choice is "system".
    media.addEventListener('change', () => apply(saved()));
    document.addEventListener('DOMContentLoaded', () => apply(saved()));
})();

// "Read more" buttons: data-expand="#id" toggles the target open and closed.
document.addEventListener('click', (event) => {
    const button = event.target.closest('[data-expand]');
    if (!button) return;
    const target = document.querySelector(button.dataset.expand);
    const open = target.classList.toggle('expanded');
    button.setAttribute('aria-expanded', String(open));
    button.textContent = open ? 'Show less' : 'Read the full description';
});

// Steam trailers are HLS streams. Safari plays them natively; other browsers get hls.js,
// loaded only when a page has a trailer, and the video only downloads once someone presses play.
(() => {
    let hlsLoading;
    const loadHls = () => hlsLoading ??= new Promise((resolve, reject) => {
        const script = document.createElement('script');
        script.src = 'https://cdn.jsdelivr.net/npm/hls.js@1.6/dist/hls.min.js';
        script.onload = () => resolve(window.Hls);
        script.onerror = reject;
        document.head.append(script);
    });

    const setUp = (video) => {
        const source = video.dataset.hls;
        if (video.canPlayType('application/vnd.apple.mpegurl')) {
            video.src = source;
            return;
        }
        loadHls().then((Hls) => {
            if (!Hls.isSupported()) return;
            const hls = new Hls({ autoStartLoad: false });
            hls.loadSource(source);
            hls.attachMedia(video);
            video.addEventListener('play', () => hls.startLoad(), { once: true });
        }).catch(() => video.closest('figure')?.remove());
    };

    // htmx.onLoad runs for the first page and for every piece HTMX swaps in (the Steam panel).
    document.addEventListener('DOMContentLoaded', () => {
        window.htmx?.onLoad((root) => root.querySelectorAll?.('video[data-hls]').forEach(setUp));
    });
})();

// Links like "3 add-ons for this game" open a tab further down the page and scroll to it.
document.addEventListener('click', (event) => {
    const link = event.target.closest('[data-show-tab]');
    if (!link) return;
    const tab = document.querySelector(link.dataset.showTab);
    if (tab && window.bootstrap) {
        window.bootstrap.Tab.getOrCreateInstance(tab).show();
        tab.scrollIntoView({ behavior: 'smooth', block: 'start' });
    }
});

// Discover: ← passes, → is "into it". Ignored while typing in a field.
document.addEventListener('keydown', (event) => {
    if (event.altKey || event.ctrlKey || event.metaKey || event.target.closest('input, textarea, select')) return;
    const button = document.querySelector(`[data-key="${event.key}"]`);
    if (button) {
        event.preventDefault();
        button.click();
    }
});

// Header search: the magnifier (or "/") opens the search row under the bar, Escape closes it.
(() => {
    const drawer = document.getElementById('search-drawer');
    const toggle = document.querySelector('[data-search-toggle]');
    if (!drawer || !toggle) return;
    const input = drawer.querySelector('input');
    const open = (show) => {
        drawer.hidden = !show;
        toggle.setAttribute('aria-expanded', String(show));
        if (show) input.focus();
    };
    toggle.addEventListener('click', (event) => {
        event.preventDefault();
        open(drawer.hidden);
    });
    document.addEventListener('keydown', (event) => {
        if (event.key === '/' && drawer.hidden && !event.target.closest('input, textarea, select, [contenteditable]')) {
            event.preventDefault();
            open(true);
        } else if (event.key === 'Escape' && !drawer.hidden) {
            open(false);
            toggle.focus();
        }
    });
    if (new URLSearchParams(location.search).get('focus') === 'search') open(true);

    // Like Steam's: × clears, clicking elsewhere hides the results (your text stays),
    // and the arrow keys move between the input and the results.
    const results = document.getElementById('search-results');
    const clear = drawer.querySelector('[data-search-clear]');
    const links = () => [...results.querySelectorAll('a')];
    input.addEventListener('input', () => { clear.hidden = input.value === ''; });
    clear.addEventListener('click', () => {
        input.value = '';
        clear.hidden = true;
        results.replaceChildren();
        input.focus();
    });
    document.addEventListener('click', (event) => {
        if (!drawer.contains(event.target)) results.hidden = true;
    });
    input.addEventListener('focus', () => { results.hidden = false; });
    drawer.addEventListener('keydown', (event) => {
        if (event.key !== 'ArrowDown' && event.key !== 'ArrowUp') return;
        const all = links();
        if (all.length === 0) return;
        event.preventDefault();
        const at = all.indexOf(document.activeElement);
        if (event.key === 'ArrowDown') {
            all[Math.min(at + 1, all.length - 1)].focus();
        } else if (at <= 0) {
            input.focus();
        } else {
            all[at - 1].focus();
        }
    });
})();

// Admin game editor: the shop card on the right follows the form as you type.
(() => {
    const card = document.querySelector('.preview-card');
    if (!card) return;
    const out = (key) => card.querySelector(`[data-preview-out="${key}"]`);
    const money = (value) => {
        const n = Number(value);
        return !value || Number.isNaN(n) || n === 0 ? 'Free' : '$' + n.toFixed(2);
    };
    const update = (field) => {
        const key = field.dataset.preview;
        const target = out(key);
        if (!target) return;
        if (key === 'image') target.src = field.value;
        else if (key === 'price') target.textContent = money(field.value);
        else if (key === 'pick') target.hidden = !field.checked;
        else if (key === 'category') target.textContent = field.value ? field.options[field.selectedIndex].text : '';
        else if (key === 'date') target.textContent = field.value ? field.value.slice(0, 4) : '';
        else target.textContent = field.value;
    };
    document.querySelectorAll('[data-preview]').forEach((field) => {
        update(field);
        field.addEventListener('input', () => update(field));
        field.addEventListener('change', () => update(field));
    });
})();
