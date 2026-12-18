(function () {
    const storedTheme = localStorage.getItem('app-theme');
    if (storedTheme === 'dark') {
        document.body.classList.add('dark-theme');
    }

    window.toggleDarkMode = function () {
        document.body.classList.toggle('dark-theme');
        localStorage.setItem('app-theme', document.body.classList.contains('dark-theme') ? 'dark' : 'light');
    };
})();
