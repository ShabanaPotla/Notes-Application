"use strict";

(function () {
  const API = "/api/notes";

  const form = document.getElementById("note-form");
  const formHeading = document.getElementById("form-heading");
  const titleInput = document.getElementById("title");
  const descriptionInput = document.getElementById("description");
  const saveButton = document.getElementById("save");
  const cancelButton = document.getElementById("cancel");
  const alertBox = document.getElementById("alert");
  const emptyState = document.getElementById("empty-state");
  const list = document.getElementById("notes");
  const detail = document.getElementById("detail");
  const detailTitle = document.getElementById("detail-title");
  const detailDescription = document.getElementById("detail-description");
  const detailClose = document.getElementById("detail-close");
  const searchInput = document.getElementById("search");

  let editingId = null;
  let saving = false;
  let allNotes = [];
  let searchQuery = "";

  // All server text is written with textContent, never as HTML.

  function showAlert(message) {
    alertBox.textContent = message;
    alertBox.hidden = false;
  }

  function clearAlert() {
    alertBox.textContent = "";
    alertBox.hidden = true;
  }

  function describeError(status, body) {
    const parts = [];
    if (body && typeof body.message === "string" && body.message) {
      parts.push(body.message);
    } else {
      parts.push("Request failed (" + status + ")");
    }
    if (body && Array.isArray(body.fieldErrors) && body.fieldErrors.length > 0) {
      parts.push(
        body.fieldErrors
          .map(function (e) {
            return e.message;
          })
          .join("; ")
      );
    }
    return parts.join(": ");
  }

  // Resolves to {ok, status, body}; a network failure resolves to {ok: false, status: 0}.
  async function call(method, path, payload) {
    const options = { method: method, headers: {} };
    if (payload !== undefined) {
      options.headers["Content-Type"] = "application/json";
      options.body = JSON.stringify(payload);
    }
    let response;
    try {
      response = await fetch(path, options);
    } catch (e) {
      return { ok: false, status: 0, body: null };
    }
    let body = null;
    if (response.status !== 204) {
      try {
        body = await response.json();
      } catch (e) {
        body = null;
      }
    }
    return { ok: response.ok, status: response.status, body: body };
  }

  function failure(result) {
    if (result.status === 0) {
      return "Could not reach the server.";
    }
    return describeError(result.status, result.body);
  }

  function normalize(value) {
    if (value === null || value === undefined) {
      return "";
    }
    return String(value).toLowerCase();
  }

  function matchesNote(note, query) {
    const q = normalize(query).trim();
    if (!q) {
      return true;
    }
    const title = normalize(note && note.title);
    const description = normalize(note && note.description);
    return title.indexOf(q) !== -1 || description.indexOf(q) !== -1;
  }

  function getVisibleNotes() {
    const q = normalize(searchQuery).trim();
    if (!q) {
      return allNotes.slice();
    }
    return allNotes.filter(function (note) {
      return matchesNote(note, q);
    });
  }

  function button(label, className, handler) {
    const b = document.createElement("button");
    b.type = "button";
    b.textContent = label;
    if (className) {
      b.className = className;
    }
    b.addEventListener("click", handler);
    return b;
  }

  function renderNotes(visibleNotes) {
    list.textContent = "";
    visibleNotes.forEach(function (note) {
      const item = document.createElement("li");
      item.dataset.noteId = String(note.id);

      const title = document.createElement("p");
      title.className = "note-title";
      title.textContent = note.title;

      const description = document.createElement("p");
      description.className = "note-description";
      description.textContent = note.description;

      const actions = document.createElement("div");
      actions.className = "note-actions";
      actions.appendChild(
        button("View", "secondary", function () {
          viewNote(note.id);
        })
      );
      actions.appendChild(
        button("Edit", "secondary", function () {
          startEdit(note.id);
        })
      );
      actions.appendChild(
        button("Delete", "danger", function () {
          deleteNote(note.id);
        })
      );

      item.appendChild(title);
      item.appendChild(description);
      item.appendChild(actions);
      list.appendChild(item);
    });
    // The empty state is only shown after a successful list that is empty.
    // It is not affected by client-side filtering.
    emptyState.hidden = allNotes.length !== 0;
  }

  async function loadNotes() {
    const result = await call("GET", API);
    if (!result.ok || !Array.isArray(result.body)) {
      emptyState.hidden = true;
      showAlert(failure(result));
      return false;
    }
    allNotes = result.body;
    renderNotes(getVisibleNotes());
    return true;
  }

  function resetForm() {
    editingId = null;
    form.reset();
    formHeading.textContent = "New note";
  }

  function startEdit(id) {
    const note = allNotes.find(function (n) {
      return n.id === id;
    });
    if (!note) {
      return;
    }
    clearAlert();
    editingId = id;
    titleInput.value = note.title;
    descriptionInput.value = note.description;
    formHeading.textContent = "Edit note";
    titleInput.focus();
  }

  async function viewNote(id) {
    clearAlert();
    const result = await call("GET", API + "/" + id);
    if (!result.ok) {
      detail.hidden = true;
      showAlert(failure(result));
      if (result.status === 404) {
        await loadNotes();
      }
      return;
    }
    detail.dataset.noteId = String(result.body.id);
    detailTitle.textContent = result.body.title;
    detailDescription.textContent = result.body.description;
    detail.hidden = false;
  }

  async function deleteNote(id) {
    if (!window.confirm("Delete this note?")) {
      return;
    }
    clearAlert();
    const result = await call("DELETE", API + "/" + id);
    if (!result.ok) {
      showAlert(failure(result));
    }
    if (result.ok || result.status === 404) {
      if (detail.dataset.noteId === String(id)) {
        detail.hidden = true;
      }
      if (editingId === id) {
        resetForm();
      }
      await loadNotes();
    }
  }

  async function save(event) {
    event.preventDefault();
    if (saving) {
      return;
    }
    saving = true;
    saveButton.disabled = true;
    clearAlert();
    try {
      const payload = { title: titleInput.value, description: descriptionInput.value };
      const wasEditing = editingId !== null;
      const result = wasEditing
        ? await call("PUT", API + "/" + editingId, payload)
        : await call("POST", API, payload);
      if (result.ok) {
        resetForm();
        detail.hidden = true;
        await loadNotes();
      } else {
        // Keep what the user typed so they can correct it.
        showAlert(failure(result));
        if (result.status === 404) {
          resetForm();
          await loadNotes();
        }
      }
    } finally {
      saving = false;
      saveButton.disabled = false;
    }
  }

  form.addEventListener("submit", save);
  cancelButton.addEventListener("click", function () {
    clearAlert();
    resetForm();
  });
  detailClose.addEventListener("click", function () {
    detail.hidden = true;
  });

  if (searchInput) {
    searchInput.addEventListener("input", function () {
      searchQuery = normalize(searchInput.value);
      renderNotes(getVisibleNotes());
    });
  }

  loadNotes();
})();