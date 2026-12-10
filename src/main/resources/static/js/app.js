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
