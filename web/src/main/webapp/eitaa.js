// Eitaa mini app support. Does nothing when the page is opened outside Eitaa.
'use strict';
var eitaa = (() => {
    const COLOR = '#160a32';
    let app = null;
    let playing = false;

    const dialog = () => document.getElementById('options');

    // دکمه‌ی بازگشت فقط وقتی دیده می‌شود که چیزی برای برگشتن هست؛ بقیه‌ی وقت‌ها ایتا دکمه‌ی بستن دارد
    function refresh() {
        if (!app) return;
        if (playing || dialog().open) app.BackButton.show();
        else app.BackButton.hide();
    }

    return {
        connect(pause) {
            const webApp = window.Eitaa && window.Eitaa.WebApp;
            if (!webApp || !webApp.initData) return;
            app = webApp;
            app.ready();
            app.expand();
            // کشیدن انگشت رو به پایین باید مار را بچرخاند، نه اینکه برنامک را ببندد
            if (app.disableVerticalSwipes) app.disableVerticalSwipes();
            app.setHeaderColor(COLOR);
            app.setBackgroundColor(COLOR);
            app.BackButton.onClick(() => {
                if (dialog().open) dialog().close();
                else pause();
            });
            refresh();
        },
        update(isPlaying) {
            playing = isPlaying;
            refresh();
        },
        refresh
    };
})();
