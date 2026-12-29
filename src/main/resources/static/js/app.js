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

function disableRootContainer() {
    let rootEl = document.querySelector("#root");
    rootEl.classList.remove("container");
    return false;
}
