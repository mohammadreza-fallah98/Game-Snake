// The page around the game: loading, buttons, keyboard, touch, settings and sound.
// The rules and the drawing are in game.js, built from the Java sources.
'use strict';
var assets = {strings: null, shaders: {}, models: {}, sounds: {}};
var lang = 'fa';

var shell = (() => {
    const element = id => document.getElementById(id);
    const ARROWS = {up: 0, right: 90, down: 180, left: 270, turnLeft: 270, turnRight: 90};
    const DIRECTIONS = {ArrowUp: 'UP', ArrowDown: 'DOWN', ArrowLeft: 'LEFT', ArrowRight: 'RIGHT',
        KeyW: 'UP', KeyS: 'DOWN', KeyA: 'LEFT', KeyD: 'RIGHT'};
    let act = () => {};
    let shown = '';
    let chaseView = true;
    let ready = false;
    const api = {width: 0, height: 0, scale: 1};

    const text = key => assets.strings[lang][key];
    const send = (name, value = 0, extra = '') => {
        sound.unlock();
        act(name, value, extra);
    };

    const svg = body => `<svg viewBox="-32 -32 64 64" aria-hidden="true" fill="currentColor">${body}</svg>`;
    const line = d => `<path d="${d}" fill="none" stroke="#6fe3ff" stroke-width="3" stroke-linecap="round"/>`;

    function fail(error) {
        console.error(error);
        const box = element('failure');
        box.textContent = assets.strings ? text('web_failed') : 'The game could not start.';
        box.hidden = false;
        element('splash').hidden = true;
    }

    async function fetchOk(url) {
        const response = await fetch(url);
        if (!response.ok) throw new Error(url + ' ' + response.status);
        return response;
    }

    async function load() {
        const [manifest, strings] = await Promise.all(
            ['assets.json', 'strings.json'].map(async url => (await fetchOk(url)).json()));
        assets.strings = strings;
        await Promise.all([
            ...manifest.shaders.map(async name => {
                assets.shaders[name] = await (await fetchOk('assets/shaders/' + name)).text();
            }),
            ...manifest.models.map(async name => {
                const data = await (await fetchOk('assets/models/' + name)).arrayBuffer();
                assets.models[name.replace('.mesh', '')] = new Int8Array(data);
            }),
            ...manifest.sounds.map(async name => {
                assets.sounds[name.replace('.wav', '')] = await (await fetchOk('sound/' + name)).arrayBuffer();
            })
        ]);
    }

    function resize() {
        const board = element('board').getBoundingClientRect();
        // 400 dp عرض مرجع است؛ روی صفحه‌ی بزرگ همه‌چیز متناسب بزرگ می‌شود
        const unit = Math.max(0.8, Math.min(1.5, board.width / 400, board.height / 640));
        document.documentElement.style.setProperty('--unit', unit + 'px');
        api.width = board.width / unit;
        api.height = board.height / unit;
        api.scale = unit * Math.min(2, window.devicePixelRatio || 1);
    }

    function label(id, description, icon) {
        const button = element(id);
        button.setAttribute('aria-label', description);
        button.title = description;
        if (icon !== undefined) button.innerHTML = icon;
    }

    function describe(playing, paused, muted) {
        label('view', text(chaseView ? 'view_to_top' : 'view_to_chase'), svg(
            '<rect x="-16" y="-17" width="20" height="13" rx="3"/><path d="M4 -10L13 -16V-4Z"/>'
            + `<text y="17" text-anchor="middle" font-size="13" font-weight="bold">${text(chaseView ? 'view_label_top' : 'view_label_chase')}</text>`));
        label('sound', text(muted ? 'sound_on' : 'sound_off'), svg(
            '<path d="M-17 -6H-10L-1 -14V14L-10 6H-17Z"/>'
            + (muted ? line('M4 -6L15 6M4 6L15 -6') : line('M5 -6Q10 0 5 6M10 -12Q20 0 10 12'))));
        label('pause', text(paused ? 'resume_game' : 'pause_game'), svg(paused
            ? '<path d="M-8 -13L14 0L-8 13Z"/>'
            : '<rect x="-10" y="-12" width="7" height="24"/><rect x="3" y="-12" width="7" height="24"/>'));
        const teeth = [0, 45, 90, 135, 180, 225, 270, 315]
            .map(angle => `<rect x="-3" y="-18" width="6" height="9" transform="rotate(${angle})"/>`).join('');
        label('settings', text('settings_title'), svg(teeth + '<circle r="12"/><circle r="5" fill="#23114a"/>'));
    }

    function buttons() {
        const names = {turnLeft: 'turn_left', turnRight: 'turn_right', up: 'move_up', down: 'move_down',
            left: 'move_left', right: 'move_right'};
        for (const [id, angle] of Object.entries(ARROWS)) {
            label(id, text(names[id]), svg(`<path d="M0 -14L14 9H-14Z" transform="rotate(${angle})"/>`));
        }
    }

    function input() {
        for (const id of Object.keys(ARROWS)) {
            const press = () => id.startsWith('turn') ? send(id) : send('press', 0, id.toUpperCase());
            // فلش‌ها روی لمس اول عمل می‌کنند؛ click با detail صفر یعنی صفحه‌کلید
            element(id).addEventListener('pointerdown', event => { event.preventDefault(); press(); });
            element(id).addEventListener('click', event => { if (event.detail === 0) press(); });
        }
        element('view').addEventListener('click', () => send('view'));
        element('sound').addEventListener('click', () => send('sound'));
        element('pause').addEventListener('click', () => send('togglePause'));
        element('settings').addEventListener('click', () => send('settings'));

        const surface = element('hud');
        let start = null;
        let swiped = false;
        surface.addEventListener('pointerdown', event => {
            surface.setPointerCapture(event.pointerId);
            start = {x: event.clientX, y: event.clientY};
            swiped = false;
        });
        surface.addEventListener('pointermove', event => {
            if (!start) return;
            const dx = event.clientX - start.x, dy = event.clientY - start.y;
            if (Math.abs(dx) < 24 && Math.abs(dy) < 24) return;
            const direction = Math.abs(dx) > Math.abs(dy) ? (dx > 0 ? 'RIGHT' : 'LEFT') : (dy > 0 ? 'DOWN' : 'UP');
            send('swipe', swiped ? 0 : 1, direction);
            start = {x: event.clientX, y: event.clientY};
            swiped = true;
        });
        surface.addEventListener('pointerup', event => {
            const box = surface.getBoundingClientRect();
            if (start && !swiped) send('tap', event.clientX - box.left < box.width / 2 ? 1 : 0);
            start = null;
        });
        surface.addEventListener('pointercancel', () => { start = null; });

        window.addEventListener('keydown', event => {
            if (element('options').open || event.ctrlKey || event.metaKey || event.altKey) return;
            const onButton = event.target instanceof HTMLButtonElement;
            const direction = DIRECTIONS[event.code];
            if (direction) {
                event.preventDefault();
                if (event.repeat) return;
                if (!chaseView) send('press', 0, direction);
                else if (direction === 'LEFT') send('turnLeft');
                else if (direction === 'RIGHT') send('turnRight');
                else send('swipe', 1, direction);
            } else if (event.repeat) {
                return;
            } else if ((event.code === 'Space' || event.code === 'Enter') && !onButton) {
                event.preventDefault();
                if (element('pause').hidden) send('tap', 0);
                else send('togglePause');
            } else if (event.code === 'KeyP' || event.code === 'Escape') {
                send('togglePause');
            } else if (event.code === 'KeyC') {
                send('view');
            } else if (event.code === 'KeyM') {
                send('sound');
            }
        });
        document.addEventListener('visibilitychange', () => {
            if (document.hidden) act('pause', 0, '');
            sound.hidden(document.hidden);
        });
        document.addEventListener('contextmenu', event => event.preventDefault());
        window.addEventListener('resize', resize);
    }

    api.start = () => {
        resize();
        load().then(() => {
            sound.load();
            main();
            input();
            ready = true;
            api.connectEitaa();
            setTimeout(() => {
                const splash = element('splash');
                splash.style.opacity = '0';
                setTimeout(() => { splash.hidden = true; }, 250);
            }, 1500);
        }).catch(fail);
    };
    api.connect = handler => { act = handler; };
    api.connectEitaa = () => {
        if (ready) eitaa.connect(() => act('pause', 0, ''));
    };
    api.gl = () => {
        const context = element('scene').getContext('webgl', {alpha: false, antialias: true});
        if (!context) throw new Error('WebGL is not available');
        return context;
    };
    // مرورگر ممکن است ذخیره‌سازی را ببندد؛ بازی بدون رکورد هم باید اجرا شود
    api.read = (key, fallback) => {
        try {
            const value = localStorage.getItem('fantasy-snake.' + key);
            return value === null ? fallback : value;
        } catch (error) {
            return fallback;
        }
    };
    api.write = (key, value) => {
        try {
            localStorage.setItem('fantasy-snake.' + key, value);
        } catch (error) {
            console.warn('Progress is not saved', error);
        }
    };
    api.setLanguage = code => {
        lang = code || (navigator.language.startsWith('fa') ? 'fa' : 'en');
        document.documentElement.lang = lang;
        document.documentElement.dir = lang === 'fa' ? 'rtl' : 'ltr';
        buttons();
        shown = '';
        return lang;
    };
    api.controls = (chase, playing, paused, pausable, muted) => {
        const next = [chase, playing, paused, pausable, muted, lang].join();
        if (next === shown) return;
        shown = next;
        chaseView = chase;
        document.querySelectorAll('.chase').forEach(button => { button.hidden = !chase; });
        document.querySelectorAll('.top').forEach(button => { button.hidden = chase; });
        element('pause').hidden = !pausable;
        element('settings').hidden = playing;
        eitaa.update(playing);
        describe(playing, paused, muted);
    };
    api.openSettings = (level, stage, unlocked, language, items) => {
        const number = new Intl.NumberFormat(lang === 'fa' ? 'fa-IR' : 'en-US');
        const dialog = element('options');
        const form = document.createElement('form');
        form.method = 'dialog';
        const add = (tag, content, parent = form) => {
            const node = document.createElement(tag);
            node.textContent = content;
            parent.appendChild(node);
            return node;
        };
        const select = (name, description, options, chosen) => {
            add('h2', description);
            const list = add('select', '');
            list.name = name;
            list.setAttribute('aria-label', description);
            for (const [value, content] of options) add('option', content, list).value = value;
            list.value = chosen;
        };
        add('h1', text('settings_title'));
        select('language', text('settings_language'),
            [['', text('language_auto')], ['fa', text('language_fa')], ['en', text('language_en')]], language);
        const stages = [];
        for (let i = 1; i <= Math.max(unlocked, stage); i++) {
            stages.push([i, text('stage_title').replace('%1$s', number.format(i)).replace('%2$s', text('stage_' + i))]);
        }
        select('stage', text('settings_stage'), stages, stage);
        add('h2', text('settings_level'));
        for (let i = 1; i <= 5; i++) {
            const row = add('label', '');
            row.className = 'choice';
            const radio = document.createElement('input');
            radio.type = 'radio';
            radio.name = 'level';
            radio.value = i;
            radio.checked = i === level;
            row.appendChild(radio);
            row.append(text('level_' + i));
        }
        add('p', text('settings_level_about'));
        add('h2', text('settings_moves'));
        add('p', text('web_moves_about'));
        add('h2', text('settings_guide'));
        const entry = (color, name, about) => {
            const paragraph = add('p', '');
            const dot = add('span', '● ', paragraph);
            dot.style.color = '#' + color.toString(16).padStart(6, '0');
            add('strong', text(name), paragraph);
            paragraph.append('\n' + text(about));
        };
        entry(0xff2a20, 'rival_name', 'rival_about');
        entry(0xff9e1a, 'badger_name', 'badger_about');
        for (const item of items.split(';').filter(Boolean)) {
            const [name, color] = item.split(':');
            entry(Number(color), 'item_' + name, 'item_' + name + '_about');
        }
        add('button', text('settings_close')).className = 'close';
        dialog.replaceChildren(form);
        dialog.onclose = () => {
            eitaa.refresh();
            send('level', Number(form.elements.level.value));
            send('stage', Number(form.elements.stage.value));
            if (form.elements.language.value !== language) send('language', 0, form.elements.language.value);
        };
        dialog.showModal();
        eitaa.refresh();
    };
    return api;
})();

var sound = (() => {
    const MUSIC_VOLUME = 0.5;
    const buffers = {};
    let context = null;
    let output = null;
    let music = null;
    let wanted = false;
    let rate = 1;
    let muted = false;

    function apply() {
        const play = wanted && !muted && context && buffers.music;
        if (play && !music) {
            music = context.createBufferSource();
            music.buffer = buffers.music;
            music.loop = true;
            const volume = context.createGain();
            volume.gain.value = MUSIC_VOLUME;
            music.connect(volume).connect(output);
            music.start();
        }
        if (play) {
            music.playbackRate.value = rate;
        } else if (music) {
            music.stop();
            music = null;
        }
    }

    return {
        load() {
            const Context = window.AudioContext || window.webkitAudioContext;
            if (!Context) return;
            context = new Context();
            output = context.createGain();
            output.connect(context.destination);
            for (const [name, data] of Object.entries(assets.sounds)) {
                context.decodeAudioData(data, buffer => {
                    buffers[name] = buffer;
                    if (name === 'music') apply();
                }, error => console.warn('Cannot decode sound', name, error));
            }
        },
        // مرورگرها صدا را تا اولین لمس یا کلید کاربر قفل نگه می‌دارند
        unlock() {
            if (context && context.state === 'suspended') context.resume();
        },
        hidden(value) {
            if (!context) return;
            if (value) context.suspend();
            else context.resume();
        },
        play(name) {
            if (muted || !context || !buffers[name]) return;
            const source = context.createBufferSource();
            source.buffer = buffers[name];
            source.connect(output);
            source.start();
        },
        music(isWanted, speed) {
            if (isWanted === wanted && speed === rate) return;
            wanted = isWanted;
            rate = speed;
            apply();
        },
        setMuted(value) {
            muted = value;
            apply();
        }
    };
})();
