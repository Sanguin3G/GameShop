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
