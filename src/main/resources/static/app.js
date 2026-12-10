'use strict';

(function () {
  var form = document.getElementById('note-form');
  var titleInput = document.getElementById('title');
  var descriptionInput = document.getElementById('description');
  var titleError = document.getElementById('title-error');
  var descriptionError = document.getElementById('description-error');
  var submitButton = document.getElementById('submit-button');
  var cancelButton = document.getElementById('cancel-button');
  var formHeading = document.getElementById('form-heading');
  var messageBox = document.getElementById('message');
  var listElement = document.getElementById('notes');
  var emptyMessage = document.getElementById('empty-message');
  var searchInput = document.getElementById('search-q');
  var searchClearButton = document.getElementById('search-clear');
  var emptySearchMessage = document.getElementById('empty-search-message');
  var detailPanel = document.getElementById('detail');
  var detailTitle = document.getElementById('detail-title');
  var detailDescription = document.getElementById('detail-description');
  var detailTimes = document.getElementById('detail-times');

  var CONFLICT_MESSAGE = 'This note was already saved earlier with different content. ' +
    'Check the list, then submit again if you still want to save it.';
  var GENERIC_ERROR = 'Something went wrong. Your input is kept; please try again.';
  var NOT_FOUND = 'Note not found.';

  var editingId = null;   // null while the form creates a new note
  var shownId = null;     // id of the note in the detail panel
  var inFlight = false;
  var idempotencyKey = newKey();

  var currentSearch = '';
  var searchDebounceTimer = null;

  function newKey() {
    if (window.crypto && typeof window.crypto.randomUUID === 'function') {
      return window.crypto.randomUUID();
    }
    var bytes = new Uint8Array(16);
    window.crypto.getRandomValues(bytes);
    return Array.prototype.map.call(bytes, function (b) {
      return ('0' + b.toString(16)).slice(-2);
    }).join('');
  }

  // ---- messages ----

  function showMessage(text, isError) {
    messageBox.textContent = text;
    messageBox.className = isError ? 'message error' : 'message';
    messageBox.hidden = false;
  }

  function clearMessage() {
    messageBox.textContent = '';
    messageBox.hidden = true;
  }

  function clearFieldErrors() {
    [[titleInput, titleError], [descriptionInput, descriptionError]].forEach(function (pair) {
      pair[0].removeAttribute('aria-invalid');
      pair[1].textContent = '';
      pair[1].hidden = true;
    });
  }

  function showFieldErrors(fields) {
    var shown = false;
    [['title', titleInput, titleError], ['description', descriptionInput, descriptionError]].forEach(function (f) {
      if (fields && typeof fields[f[0]] === 'string') {
        f[1].setAttribute('aria-invalid', 'true');
        f[2].textContent = fields[f[0]];
        f[2].hidden = false;
        shown = true;
      }
    });
    return shown;
  }

  // ---- API ----

  function api(method, path, body, key) {
    var headers = {};
    var options = { method: method, headers: headers };
    if (body !== undefined) {
      headers['Content-Type'] = 'application/json';
      options.body = JSON.stringify(body);
    }
    if (key) {
      headers['Idempotency-Key'] = key;
    }
    return fetch(path, options).then(function (response) {
      if (response.status === 204) {
        return { status: 204, data: null };
      }
      return response.json().then(function (data) {
        return { status: response.status, data: data };
      }, function () {
        return { status: response.status, data: null };
      });
    });
  }

  function errorFields(result) {
    return result.data && result.data.error && result.data.error.fields;
  }

  // ---- list and detail ----

  function loadList() {
    var q = (currentSearch || '').trim();
    var path = q ? '/api/notes?q=' + encodeURIComponent(q) : '/api/notes';
    return api('GET', path).then(function (result) {
      if (result.status !== 200 || !Array.isArray(result.data)) {
        showMessage(GENERIC_ERROR, true);
        return;
      }
      renderList(result.data);
    }, function () {
      showMessage(GENERIC_ERROR, true);
    });
  }

  function renderList(notes) {
    listElement.replaceChildren();

    var hasSearch = (currentSearch || '').trim() !== '';
    if (notes.length === 0) {
      emptyMessage.hidden = hasSearch;
      emptySearchMessage.hidden = !hasSearch;
    } else {
      emptyMessage.hidden = true;
      emptySearchMessage.hidden = true;
    }

    // Ensure empty / empty-search messages always reflect the latest query.
    setSearch(currentSearch);

    notes.forEach(function (note) {
      var item = document.createElement('li');
      item.className = 'note-item';

      var open = document.createElement('button');
      open.type = 'button';
      open.className = 'note-open';
      open.textContent = note.title;
      open.addEventListener('click', function () { showDetail(note.id); });

      var edit = document.createElement('button');
      edit.type = 'button';
      edit.textContent = 'Edit';
      edit.addEventListener('click', function () { startEdit(note.id); });

      var del = document.createElement('button');
      del.type = 'button';
      del.className = 'danger';
      del.textContent = 'Delete';
      del.addEventListener('click', function () { deleteNote(note.id); });

      item.appendChild(open);
      item.appendChild(edit);
      item.appendChild(del);
      listElement.appendChild(item);
    });
  }

  function showDetail(id) {
    return api('GET', '/api/notes/' + id).then(function (result) {
      if (result.status === 200) {
        renderDetail(result.data);
      } else if (result.status === 404) {
        closeDetail();
        showMessage(NOT_FOUND, true);
        loadList();
      } else {
        showMessage(GENERIC_ERROR, true);
      }
    }, function () {
      showMessage(GENERIC_ERROR, true);
    });
  }

  function renderDetail(note) {
    shownId = note.id;
    detailTitle.textContent = note.title;
    detailDescription.textContent = note.description;
    detailTimes.textContent = 'Created ' + new Date(note.createdAt).toLocaleString() +
      ', last updated ' + new Date(note.updatedAt).toLocaleString();
    detailPanel.hidden = false;
  }

  function closeDetail() {
    shownId = null;
    detailPanel.hidden = true;
    detailTitle.textContent = '';
    detailDescription.textContent = '';
    detailTimes.textContent = '';
  }

  // ---- form ----

  function resetForm() {
    editingId = null;
    form.reset();
    clearFieldErrors();
    formHeading.textContent = 'New note';
    submitButton.textContent = 'Create note';
    cancelButton.hidden = true;
    idempotencyKey = newKey();
  }

  function startEdit(id) {
    clearMessage();
    return api('GET', '/api/notes/' + id).then(function (result) {
      if (result.status === 200) {
        editingId = result.data.id;
        titleInput.value = result.data.title;
        descriptionInput.value = result.data.description;
        clearFieldErrors();
        formHeading.textContent = 'Edit note';
        submitButton.textContent = 'Save changes';
        cancelButton.hidden = false;
        titleInput.focus();
      } else if (result.status === 404) {
        showMessage(NOT_FOUND, true);
        loadList();
      } else {
        showMessage(GENERIC_ERROR, true);
      }
    }, function () {
      showMessage(GENERIC_ERROR, true);
    });
  }

  function setInFlight(value) {
    inFlight = value;
    submitButton.disabled = value;
  }

  function onSubmit(event) {
    event.preventDefault();
    if (inFlight) {
      return;
    }
    clearMessage();
    clearFieldErrors();
    setInFlight(true);

    var body = { title: titleInput.value, description: descriptionInput.value };
    var updating = editingId !== null;
    var id = editingId;
    var request = updating
      ? api('PUT', '/api/notes/' + id, body)
      : api('POST', '/api/notes', body, idempotencyKey);

    request.then(function (result) {
      setInFlight(false);
      handleSaveResult(result, updating, id);
    }, function () {
      setInFlight(false);
      showMessage(GENERIC_ERROR, true);
    });
  }

  function handleSaveResult(result, updating, id) {
    if (result.status === 200 || result.status === 201) {
      // 200 is a replay of an earlier create; it is a success exactly like 201.
      showMessage(updating ? 'Note updated.' : 'Note created.', false);
      resetForm();
      loadList();
      if (updating && shownId === id) {
        showDetail(id);
      }
    } else if (result.status === 400) {
      if (!showFieldErrors(errorFields(result))) {
        showMessage(GENERIC_ERROR, true);
      }
    } else if (result.status === 409) {
      idempotencyKey = newKey();
      showMessage(CONFLICT_MESSAGE, true);
    } else if (result.status === 404 && updating) {
      showMessage(NOT_FOUND, true);
      if (shownId === id) {
        closeDetail();
      }
      loadList();
    } else {
      showMessage(GENERIC_ERROR, true);
    }
  }

  function deleteNote(id) {
    if (!window.confirm('Delete this note? This cannot be undone.')) {
      return;
    }
    clearMessage();
    api('DELETE', '/api/notes/' + id).then(function (result) {
      if (result.status === 204) {
        showMessage('Note deleted.', false);
        if (shownId === id) {
          closeDetail();
        }
        if (editingId === id) {
          resetForm();
        }
        loadList();
      } else if (result.status === 404) {
        showMessage(NOT_FOUND, true);
        if (shownId === id) {
          closeDetail();
        }
        loadList();
      } else {
        showMessage(GENERIC_ERROR, true);
      }
    }, function () {
      showMessage(GENERIC_ERROR, true);
    });
  }

  function setSearch(value) {
    currentSearch = value || '';
    if (searchInput) {
      searchInput.value = currentSearch;
    }

    if (searchClearButton) {
      var trimmedSearch = (currentSearch || '').trim();
      searchClearButton.hidden = trimmedSearch === '';
    }
  }

  function scheduleSearchReload() {
    if (searchDebounceTimer !== null) {
      window.clearTimeout(searchDebounceTimer);
    }
    searchDebounceTimer = window.setTimeout(function () {
      searchDebounceTimer = null;
      loadList();
    }, 200);
  }

  form.addEventListener('submit', onSubmit);
  cancelButton.addEventListener('click', function () {
    clearMessage();
    resetForm();
  });
  document.getElementById('detail-edit').addEventListener('click', function () {
    if (shownId !== null) {
      startEdit(shownId);
    }
  });
  document.getElementById('detail-delete').addEventListener('click', function () {
    if (shownId !== null) {
      deleteNote(shownId);
    }
  });
  document.getElementById('detail-close').addEventListener('click', closeDetail);

  if (searchInput) {
    setSearch(searchInput.value);
    searchInput.addEventListener('input', function () {
      setSearch(searchInput.value);
      scheduleSearchReload();
    });
  }

  if (searchClearButton) {
    searchClearButton.addEventListener('click', function () {
      clearMessage();
      setSearch('');
      loadList();
    });
  }

  loadList();
})();
