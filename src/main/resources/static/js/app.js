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

// Game page gallery: trailers and screenshots in one slideshow. The film strip below holds every
// frame and scrolls on its own, so 5 or 50 pictures look the same. Arrows, the arrow keys and a
// swipe move between slides; nothing opens a new tab.
//
// Steam trailers are HLS streams with 1080p, 720p, 480p and 360p versions. They play through
// hls.js (loaded only when a page has a trailer) so there is a quality picker; browsers play HLS
// natively these days but give no way to choose. Where hls.js can't run (iPhone), the browser
// plays it itself. A video only downloads once someone presses play, starts at a high quality
// instead of hls.js's cautious 360p, and the picker remembers the last choice.
(() => {
    const QUALITY_KEY = 'gs-video-quality';
    const reduceMotion = window.matchMedia('(prefers-reduced-motion: reduce)');
    let hlsLoading;
    const loadHls = () => hlsLoading ??= new Promise((resolve, reject) => {
        const script = document.createElement('script');
        script.src = 'https://cdn.jsdelivr.net/npm/hls.js@1.6/dist/hls.min.js';
        script.onload = () => resolve(window.Hls);
        script.onerror = reject;
        document.head.append(script);
    });

    const setUpVideo = (video, onLevels) => {
        const playNatively = () => {
            if (video.canPlayType('application/vnd.apple.mpegurl')) video.src = video.dataset.hls;
            else throw new Error('no HLS');
        };
        loadHls().catch(() => null).then((Hls) => {
            if (!Hls?.isSupported()) return playNatively();
            const hls = new Hls({ autoStartLoad: false, capLevelToPlayerSize: false, abrEwmaDefaultEstimate: 6_000_000 });
            video.hls = hls;
            hls.on(Hls.Events.MANIFEST_PARSED, () => {
                const saved = Number(localStorage.getItem(QUALITY_KEY) ?? -1);
                const level = hls.levels.findIndex((l) => l.height === saved);
                if (level >= 0) hls.startLevel = level;
                onLevels(video);
            });
            hls.on(Hls.Events.LEVEL_SWITCHED, () => onLevels(video));
            hls.loadSource(video.dataset.hls);
            hls.attachMedia(video);
            video.addEventListener('play', () => hls.startLoad(), { once: true });
        }).catch(() => video.closest('.slide')?.replaceChildren(Object.assign(document.createElement('p'),
            { className: 'gallery-error', textContent: "This trailer won't play here. It's on the game's Steam page." })));
    };

    const setUpGallery = (gallery) => {
        if (gallery.dataset.ready) return;
        gallery.dataset.ready = 'true';
        const slides = [...gallery.querySelectorAll('.slide')];
        const frames = [...gallery.querySelectorAll('[data-goto]')];
        const strip = gallery.querySelector('.filmstrip');
        const at = gallery.querySelector('[data-gallery-at]');
        const caption = gallery.querySelector('[data-gallery-caption]');
        const quality = gallery.querySelector('[data-gallery-quality]');
        const full = gallery.querySelector('[data-gallery-full]');
        let current = 0;

        const showQuality = (video) => {
            const hls = video?.hls;
            const visible = Boolean(hls?.levels?.length) && slides[current].contains(video);
            quality.closest('label').hidden = !visible;
            if (!visible) return;
            const playing = hls.levels[hls.currentLevel]?.height;
            quality.replaceChildren(
                new Option(playing && hls.autoLevelEnabled ? `Auto (${playing}p)` : 'Auto', '-1'),
                ...hls.levels.map((l, i) => new Option(`${l.height}p`, String(i)))
                    .sort((a, b) => parseInt(b.text) - parseInt(a.text)));
            quality.value = hls.autoLevelEnabled ? '-1' : String(hls.currentLevel);
        };

        quality.addEventListener('change', () => {
            const hls = slides[current].querySelector('video')?.hls;
            if (!hls) return;
            const level = Number(quality.value);
            hls.currentLevel = level; // switches right away; -1 goes back to automatic
            localStorage.setItem(QUALITY_KEY, level < 0 ? '-1' : String(hls.levels[level].height));
        });

        const show = (index) => {
            const next = (index + slides.length) % slides.length;
            if (next === current && !slides[next].hidden) return;
            slides[current].querySelector('video')?.pause();
            slides.forEach((slide, i) => { slide.hidden = i !== next; });
            frames.forEach((frame, i) => frame.toggleAttribute('aria-current', i === next));
            current = next;
            at.textContent = String(next + 1);
            caption.textContent = slides[next].dataset.caption ?? '';
            showQuality(slides[next].querySelector('video'));
            full.hidden = !slides[next].querySelector('img') || !document.fullscreenEnabled;
            // Fetch the next picture early so stepping through doesn't wait on Steam.
            const ahead = slides[(next + 1) % slides.length].querySelector('img');
            if (ahead) ahead.loading = 'eager';
            const frame = frames[next];
            if (strip && frame) {
                strip.scrollTo({ left: frame.offsetLeft - (strip.clientWidth - frame.offsetWidth) / 2,
                    behavior: reduceMotion.matches ? 'auto' : 'smooth' });
            }
        };

        gallery.addEventListener('click', (event) => {
            const step = event.target.closest('[data-gallery-step]');
            const frame = event.target.closest('[data-goto]');
            if (step) show(current + Number(step.dataset.galleryStep));
            if (frame) {
                event.preventDefault();
                show(Number(frame.dataset.goto));
            }
        });
        gallery.addEventListener('keydown', (event) => {
            if (event.target.matches('select, video')) return;
            if (event.key === 'ArrowRight') { event.preventDefault(); show(current + 1); }
            if (event.key === 'ArrowLeft') { event.preventDefault(); show(current - 1); }
        });

        // Swipe on touch screens; video slides keep their own controls.
        let startX = null;
        const stage = gallery.querySelector('.gallery-stage');
        stage.addEventListener('pointerdown', (event) => {
            startX = event.pointerType === 'touch' && !event.target.closest('video') ? event.clientX : null;
        });
        stage.addEventListener('pointerup', (event) => {
            if (startX === null) return;
            const moved = event.clientX - startX;
            if (Math.abs(moved) > 40) show(current + (moved < 0 ? 1 : -1));
            startX = null;
        });

        full.addEventListener('click', () => stage.requestFullscreen?.());
        stage.addEventListener('dblclick', (event) => {
            if (event.target.closest('img')) {
                document.fullscreenElement ? document.exitFullscreen() : stage.requestFullscreen?.();
            }
        });

        gallery.querySelectorAll('video[data-hls]').forEach((video) => setUpVideo(video, showQuality));
        full.hidden = !slides[0].querySelector('img') || !document.fullscreenEnabled;
    };

    // htmx.onLoad runs for the first page and for every piece HTMX swaps in (the Steam panel).
    document.addEventListener('DOMContentLoaded', () => {
        window.htmx?.onLoad((root) => root.querySelectorAll?.('[data-gallery]').forEach(setUpGallery));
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

// Profile editor: at most four favourites; the rest are disabled once four are picked.
document.addEventListener('change', (event) => {
    const list = event.target.closest('[data-pick-max]');
    if (!list) return;
    const boxes = [...list.querySelectorAll('input[type=checkbox]')];
    const full = boxes.filter((b) => b.checked).length >= Number(list.dataset.pickMax);
    boxes.forEach((b) => { b.disabled = full && !b.checked; });
});
document.querySelectorAll('[data-pick-max] input:checked').forEach((box) => box.dispatchEvent(new Event('change', { bubbles: true })));

// A link to /games/1#reviews opens that tab: #name shows the tab whose pane is #tab-name.
document.addEventListener('DOMContentLoaded', () => {
    const tab = location.hash && document.querySelector(`[data-bs-target="#tab-${CSS.escape(location.hash.slice(1))}"]`);
    if (tab && window.bootstrap) {
        window.bootstrap.Tab.getOrCreateInstance(tab).show();
        tab.scrollIntoView({ block: 'start' });
    }
});
