document.addEventListener('DOMContentLoaded', function () {
    if (typeof M !== 'undefined' && M.Tooltip) {
        M.Tooltip.init(document.querySelectorAll('.tooltipped'));
    }
    if (typeof M !== 'undefined' && M.Dropdown) {
        document.querySelectorAll('.dropdown-trigger').forEach(function (trigger) {
            M.Dropdown.init(trigger, {
                alignment: 'right',
                coverTrigger: false,
                constrainWidth: false,
                closeOnClick: true
            });
        });
    }
});

document.addEventListener('click', function (event) {
    const confirmTrigger = event.target.closest('[data-confirm]');
    if (confirmTrigger && !window.confirm(confirmTrigger.getAttribute('data-confirm'))) {
        event.preventDefault();
        return;
    }

    const card = event.target.closest('.film-card[data-card-href]');
    if (card && !event.target.closest('a, button')) {
        window.location.href = card.getAttribute('data-card-href');
    }

    const addButton = event.target.closest('[data-add-row]');
    if (addButton) {
        const container = document.querySelector(addButton.getAttribute('data-add-row'));
        const template = container && container.querySelector('template');
        if (template) {
            container.appendChild(template.content.cloneNode(true));
        }
        return;
    }

    const removeButton = event.target.closest('[data-remove-row]');
    if (removeButton) {
        const row = removeButton.closest('[data-row]');
        const container = row.parentElement;
        if (container.querySelectorAll('[data-row]').length > 1) {
            row.remove();
        } else {
            row.querySelectorAll('input').forEach(function (input) {
                input.value = '';
            });
        }
    }
});

document.addEventListener('DOMContentLoaded', function () {
    const modalEl = document.getElementById('film-links-modal');
    if (!modalEl || typeof M === 'undefined' || !M.Modal) {
        return;
    }

    const openButton = document.getElementById('edit-film-links');
    const form = document.getElementById('film-links-form');
    const rowsContainer = document.getElementById('film-links-rows');
    const rowTemplate = document.getElementById('film-link-row-template');
    const addRowButton = document.getElementById('film-link-add');
    const cancelButton = document.getElementById('film-links-cancel');
    const saveButton = document.getElementById('film-links-save');
    const errorEl = document.getElementById('film-links-error');
    const pageList = document.getElementById('film-links-list');
    const linksUrl = modalEl.getAttribute('data-links-url');

    const modal = M.Modal.init(modalEl, {
        dismissible: false,
        onCloseEnd: function () {
            if (openButton) {
                openButton.focus();
            }
        }
    });

    let rowSequence = 0;
    let saving = false;

    function updateLabel(input) {
        if (!input || !input.matches('[data-link-title], [data-link-url]')) {
            return;
        }
        const field = input.closest('.input-field');
        const label = field && field.querySelector('label');
        if (label) {
            label.classList.toggle('active', document.activeElement === input || input.value.length > 0);
        }
    }

    function appendRow(link) {
        const fragment = rowTemplate.content.cloneNode(true);
        const row = fragment.querySelector('[data-link-row]');
        const titleInput = row.querySelector('[data-link-title]');
        const titleLabel = row.querySelector('[data-link-title-label]');
        const urlInput = row.querySelector('[data-link-url]');
        const urlLabel = row.querySelector('[data-link-url-label]');

        rowSequence += 1;
        titleInput.id = 'film-link-title-' + rowSequence;
        titleLabel.setAttribute('for', titleInput.id);
        urlInput.id = 'film-link-url-' + rowSequence;
        urlLabel.setAttribute('for', urlInput.id);

        titleInput.value = link && link.title != null ? link.title : '';
        urlInput.value = link && link.link != null ? link.link : '';
        if (link && link.id != null) {
            row.dataset.linkId = String(link.id);
        }

        titleLabel.classList.toggle('active', titleInput.value.length > 0);
        urlLabel.classList.toggle('active', urlInput.value.length > 0);
        rowsContainer.appendChild(fragment);
    }

    function renderFormRows(links) {
        rowsContainer.replaceChildren();
        links.forEach(function (link) {
            appendRow(link);
        });
    }

    function renderPageLinks(links) {
        if (!pageList) {
            return;
        }
        pageList.replaceChildren();
        links.forEach(function (item) {
            const li = document.createElement('li');
            const a = document.createElement('a');
            a.href = item.link;
            a.textContent = item.title != null && item.title !== '' ? item.title : item.link;
            a.target = '_blank';
            a.rel = 'noopener noreferrer';
            li.appendChild(a);
            pageList.appendChild(li);
        });
    }

    function showError(message) {
        errorEl.textContent = message;
        errorEl.hidden = false;
    }

    function clearError() {
        errorEl.textContent = '';
        errorEl.hidden = true;
    }

    function setSaving(value) {
        saving = value;
        saveButton.disabled = value;
        cancelButton.disabled = value;
        addRowButton.disabled = value;
    }

    async function readJson(response) {
        try {
            return await response.json();
        } catch (e) {
            return null;
        }
    }

    if (openButton) {
        openButton.addEventListener('click', async function () {
            if (modal.isOpen || openButton.disabled) {
                return;
            }
            openButton.disabled = true;
            try {
                const response = await fetch(linksUrl, {
                    method: 'GET',
                    headers: { Accept: 'application/json' },
                    credentials: 'same-origin'
                });
                const data = await readJson(response);
                if (!response.ok || !Array.isArray(data)) {
                    throw new Error('Failed to load links');
                }
                renderFormRows(data);
                renderPageLinks(data);
                clearError();
                modal.open();
            } catch (e) {
                window.alert('Не удалось загрузить ссылки. Попробуйте ещё раз.');
            } finally {
                openButton.disabled = false;
            }
        });
    }

    addRowButton.addEventListener('click', function () {
        appendRow({ id: null, title: '', link: '' });
        const rows = rowsContainer.querySelectorAll('[data-link-row]');
        const lastRow = rows[rows.length - 1];
        const urlInput = lastRow && lastRow.querySelector('[data-link-url]');
        if (urlInput) {
            urlInput.focus();
        }
    });

    rowsContainer.addEventListener('click', function (event) {
        const removeButton = event.target.closest('[data-link-remove]');
        if (removeButton && !saving) {
            const row = removeButton.closest('[data-link-row]');
            if (row) {
                row.remove();
            }
        }
    });

    ['focusin', 'focusout', 'input'].forEach(function (type) {
        rowsContainer.addEventListener(type, function (event) {
            updateLabel(event.target);
        });
    });

    cancelButton.addEventListener('click', function () {
        if (saving) {
            return;
        }
        if (window.confirm('Закрыть без сохранения? Все несохранённые изменения будут потеряны.')) {
            modal.close();
        }
    });

    form.addEventListener('submit', async function (event) {
        event.preventDefault();
        if (saving || !form.reportValidity()) {
            return;
        }

        const payload = [];
        rowsContainer.querySelectorAll('[data-link-row]').forEach(function (row) {
            const title = row.querySelector('[data-link-title]').value.trim();
            const url = row.querySelector('[data-link-url]').value.trim();
            if (!url && !title) {
                return;
            }
            payload.push({
                id: row.dataset.linkId ? Number(row.dataset.linkId) : null,
                title: title,
                link: url
            });
        });

        setSaving(true);
        clearError();
        try {
            const response = await fetch(linksUrl, {
                method: 'PUT',
                headers: {
                    'Content-Type': 'application/json',
                    Accept: 'application/json'
                },
                credentials: 'same-origin',
                body: JSON.stringify(payload)
            });
            const data = await readJson(response);
            if (!response.ok || !Array.isArray(data)) {
                const message = data && data.message
                    ? data.message
                    : 'Не удалось сохранить ссылки. Проверьте данные и попробуйте ещё раз.';
                showError(message);
                return;
            }
            renderPageLinks(data);
            renderFormRows(data);
            modal.close();
        } catch (e) {
            showError('Ошибка сети при сохранении ссылок. Проверьте соединение и попробуйте ещё раз.');
        } finally {
            setSaving(false);
        }
    });
});

document.addEventListener('DOMContentLoaded', function () {
    const more = document.querySelector('[data-film-list-more]');
    const list = document.querySelector('.film-cards');
    const nextLink = more && more.querySelector('[data-film-list-next]');
    if (!more || !list || !nextLink || typeof fetch !== 'function' || typeof DOMParser !== 'function') {
        return;
    }

    const statusEl = more.querySelector('[data-film-list-status]');
    const storageKey = 'filmListState:' + window.location.pathname + window.location.search;
    const preloadMargin = 1000;
    const loadedUrls = [];
    const shownCards = new Set();
    list.querySelectorAll('.film-card[data-card-href]').forEach(function (card) {
        shownCards.add(card.getAttribute('data-card-href'));
    });

    let nextUrl = nextLink.getAttribute('href');
    let loading = false;
    let failed = false;
    let observer = null;

    async function fetchPage(url) {
        const response = await fetch(url, {
            method: 'GET',
            headers: { Accept: 'text/html' },
            credentials: 'same-origin'
        });
        if (!response.ok) {
            throw new Error('Failed to load films: ' + response.status);
        }
        const doc = new DOMParser().parseFromString(await response.text(), 'text/html');
        if (!doc.querySelector('.page-block')) {
            throw new Error('Unexpected response');
        }
        return doc;
    }

    function appendPage(url, doc) {
        const fragment = document.createDocumentFragment();
        let firstCard = null;
        doc.querySelectorAll('.film-cards .film-card').forEach(function (card) {
            const href = card.getAttribute('data-card-href');
            if (href && shownCards.has(href)) {
                return;
            }
            shownCards.add(href);
            const node = document.importNode(card, true);
            firstCard = firstCard || node;
            fragment.appendChild(node);
        });
        list.appendChild(fragment);
        loadedUrls.push(url);

        const following = doc.querySelector('[data-film-list-next]');
        nextUrl = following ? following.getAttribute('href') : null;
        if (nextUrl) {
            nextLink.setAttribute('href', nextUrl);
        }
        return firstCard;
    }

    function setState(isLoading, isFailed) {
        loading = isLoading;
        failed = isFailed;
        more.classList.toggle('has-error', isFailed);
        list.setAttribute('aria-busy', isLoading ? 'true' : 'false');
        statusEl.textContent = isLoading
            ? 'Загрузка…'
            : (isFailed ? 'Не удалось загрузить фильмы.' : '');
        nextLink.textContent = isFailed ? 'Повторить' : 'Показать ещё';
        nextLink.hidden = isLoading;
        more.hidden = !nextUrl;
    }

    function watch() {
        if (!nextUrl || failed) {
            return;
        }
        if (observer) {
            // Повторная подписка заново проверяет, виден ли конец списка.
            observer.unobserve(more);
            observer.observe(more);
        } else if (more.getBoundingClientRect().top < window.innerHeight + preloadMargin) {
            loadNext();
        }
    }

    async function loadNext() {
        if (loading || !nextUrl) {
            return;
        }
        const url = nextUrl;
        const hadFocus = document.activeElement === nextLink;
        setState(true, false);
        try {
            const firstCard = appendPage(url, await fetchPage(url));
            setState(false, false);
            const target = firstCard && firstCard.querySelector('a');
            if (hadFocus && target && (!document.activeElement || document.activeElement === document.body)) {
                target.focus();
            }
            watch();
        } catch (e) {
            setState(false, true);
            if (hadFocus) {
                nextLink.focus();
            }
        }
    }

    function saveState() {
        try {
            if (loadedUrls.length > 0) {
                sessionStorage.setItem(storageKey, JSON.stringify({ urls: loadedUrls, scrollY: window.scrollY }));
            } else {
                sessionStorage.removeItem(storageKey);
            }
        } catch (e) {
            // Хранилище недоступно: при возврате список начнётся сначала.
        }
    }

    function readSavedState() {
        try {
            const navigation = performance.getEntriesByType('navigation')[0];
            const saved = JSON.parse(sessionStorage.getItem(storageKey));
            sessionStorage.removeItem(storageKey);
            if (navigation && navigation.type === 'back_forward' && saved && Array.isArray(saved.urls)) {
                return saved;
            }
        } catch (e) {
            // Игнорируем повреждённое или недоступное состояние.
        }
        return null;
    }

    async function restore(saved) {
        setState(true, false);
        try {
            const docs = await Promise.all(saved.urls.map(fetchPage));
            docs.forEach(function (doc, index) {
                appendPage(saved.urls[index], doc);
            });
            setState(false, false);
            window.scrollTo(0, saved.scrollY || 0);
        } catch (e) {
            setState(false, false);
        }
    }

    nextLink.addEventListener('click', function (event) {
        if (event.ctrlKey || event.metaKey || event.shiftKey || event.altKey) {
            return;
        }
        event.preventDefault();
        loadNext();
    });

    list.addEventListener('click', saveState);
    window.addEventListener('pagehide', saveState);

    if ('IntersectionObserver' in window) {
        observer = new IntersectionObserver(function (entries) {
            if (entries.some(function (entry) { return entry.isIntersecting; }) && !failed) {
                loadNext();
            }
        }, { rootMargin: '0px 0px ' + preloadMargin + 'px 0px' });
    } else {
        window.addEventListener('scroll', watch, { passive: true });
    }

    const saved = readSavedState();
    if (saved) {
        restore(saved).then(watch);
    } else {
        watch();
    }
});

document.addEventListener('DOMContentLoaded', function () {
    const modalEl = document.getElementById('playlist-add-modal');
    if (!modalEl || typeof M === 'undefined' || !M.Modal) {
        return;
    }

    const form = document.getElementById('playlist-add-form');
    const titleInput = document.getElementById('playlist-title');
    const openButton = document.getElementById('playlist-add-open');
    const cancelButton = document.getElementById('playlist-add-cancel');
    const label = titleInput ? titleInput.nextElementSibling : null;

    function updateLabel() {
        if (label && titleInput) {
            label.classList.toggle('active', titleInput.value.length > 0);
        }
    }

    function resetForm() {
        form.reset();
        if (titleInput) {
            titleInput.value = '';
        }
        updateLabel();
    }

    const modal = M.Modal.init(modalEl, {
        onOpenEnd: function () {
            updateLabel();
            if (titleInput) {
                titleInput.focus();
            }
        },
        onCloseStart: function () {
            resetForm();
        },
        onCloseEnd: function () {
            if (openButton) {
                openButton.focus();
            }
        }
    });

    openButton.addEventListener('click', function () {
        resetForm();
        modal.open();
    });

    cancelButton.addEventListener('click', function () {
        resetForm();
        modal.close();
    });

    titleInput.addEventListener('input', updateLabel);

    if (modalEl.getAttribute('data-open-on-load') === 'true') {
        modal.open();
    }
});

document.addEventListener('DOMContentLoaded', function () {
    const toast = document.body ? document.body.getAttribute('data-toast') : null;
    if (toast && typeof M !== 'undefined' && M.toast) {
        const message = document.createElement('div');
        message.textContent = toast;
        M.toast({ html: message.innerHTML, classes: 'app-toast', displayLength: 2600 });
        document.body.removeAttribute('data-toast');
    }
});

document.addEventListener('DOMContentLoaded', function () {
    const modalEl = document.getElementById('film-add-to-list-modal');
    if (!modalEl || typeof M === 'undefined' || !M.Modal) {
        return;
    }

    const openButton = document.getElementById('film-add-to-list-open');
    const menuTrigger = document.querySelector('.film-detail-header .film-actions-trigger');
    const cancelButton = document.getElementById('film-add-to-list-cancel');

    const modal = M.Modal.init(modalEl, {
        onOpenEnd: function () {
            const firstAction = modalEl.querySelector('.playlist-select-item, #film-add-to-list-cancel');
            if (firstAction) {
                firstAction.focus();
            }
        },
        onCloseEnd: function () {
            if (menuTrigger) {
                menuTrigger.focus();
            }
        }
    });

    if (openButton) {
        openButton.addEventListener('click', function () {
            if (menuTrigger && typeof M.Dropdown !== 'undefined') {
                const dropdown = M.Dropdown.getInstance(menuTrigger);
                if (dropdown && dropdown.isOpen) {
                    dropdown.close();
                }
            }
            modal.open();
        });
    }

    if (cancelButton) {
        cancelButton.addEventListener('click', function () {
            modal.close();
        });
    }
});

document.addEventListener('DOMContentLoaded', function () {
    const modalEl = document.getElementById('playlist-edit-modal');
    if (!modalEl || typeof M === 'undefined' || !M.Modal) {
        return;
    }

    const form = document.getElementById('playlist-edit-form');
    const titleInput = document.getElementById('playlist-edit-title');
    const openButton = document.getElementById('playlist-edit-open');
    const menuTrigger = document.getElementById('playlist-menu-trigger');
    const cancelButton = document.getElementById('playlist-edit-cancel');
    const label = titleInput ? titleInput.nextElementSibling : null;
    const initialTitle = form ? (form.getAttribute('data-initial-title') || '') : '';
    let openingFromServerError = modalEl.getAttribute('data-open-on-load') === 'true';

    function updateLabel() {
        if (label && titleInput) {
            label.classList.toggle('active', titleInput.value.length > 0);
        }
    }

    function restoreTitle() {
        if (titleInput) {
            titleInput.value = initialTitle;
        }
        updateLabel();
    }

    const modal = M.Modal.init(modalEl, {
        onOpenEnd: function () {
            if (openingFromServerError) {
                openingFromServerError = false;
            } else {
                restoreTitle();
            }
            updateLabel();
            if (titleInput) {
                titleInput.focus();
            }
        },
        onCloseStart: function () {
            restoreTitle();
        },
        onCloseEnd: function () {
            if (menuTrigger) {
                menuTrigger.focus();
            }
        }
    });

    if (openButton) {
        openButton.addEventListener('click', function () {
            if (menuTrigger && typeof M.Dropdown !== 'undefined') {
                const dropdown = M.Dropdown.getInstance(menuTrigger);
                if (dropdown && dropdown.isOpen) {
                    dropdown.close();
                }
            }
            modal.open();
        });
    }

    if (cancelButton) {
        cancelButton.addEventListener('click', function () {
            restoreTitle();
            modal.close();
        });
    }

    if (titleInput) {
        titleInput.addEventListener('input', updateLabel);
    }

    if (openingFromServerError) {
        modal.open();
    }
});

function disableRootContainer() {
    let rootEl = document.querySelector("#root");
    rootEl.classList.remove("container");
    return false;
}
