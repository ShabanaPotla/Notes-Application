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
  const statusBox = document.getElementById("status");
  const emptyState = document.getElementById("empty-state");
  const list = document.getElementById("notes");
  const detail = document.getElementById("detail");
  const detailTitle = document.getElementById("detail-title");
  const detailDescription = document.getElementById("detail-description");
  const detailClose = document.getElementById("detail-close");

  let editingId = null;
  let saving = false;
  let allNotes = [];
  // One key per create submission (REQ-005): reused for a retry, replaced after success, cancel or a 409.
  let createKey = newKey();

  // All server text is written with textContent, never as HTML.

  function newKey() {
    if (window.crypto && typeof window.crypto.randomUUID === "function") {
      return window.crypto.randomUUID();
    }
    const bytes = new Uint8Array(16);
    window.crypto.getRandomValues(bytes);
    return Array.prototype.map
      .call(bytes, function (b) {
        return ("0" + b.toString(16)).slice(-2);
      })
      .join("");
  }

  function showStatus(message) {
    statusBox.textContent = message;
    statusBox.hidden = false;
  }

  function clearStatus() {
    statusBox.textContent = "";
    statusBox.hidden = true;
  }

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
  async function call(method, path, payload, headers) {
    const options = { method: method, headers: Object.assign({}, headers) };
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
      item.appendChild(actions);
      list.appendChild(item);
    });
    // The empty state is only shown after a successful list that is empty.
    // It depends only on the loaded notes list.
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
    renderNotes(allNotes);
    return true;
  }

  function resetForm() {
    editingId = null;
    form.reset();
    formHeading.textContent = "New note";
    createKey = newKey();
  }

  function startEdit(id) {
    const note = allNotes.find(function (n) {
      return n.id === id;
    });
    if (!note) {
      return;
    }
    clearAlert();
    clearStatus();
    editingId = id;
    titleInput.value = note.title;
    descriptionInput.value = note.description;
    formHeading.textContent = "Edit note";
    titleInput.focus();
  }

  async function viewNote(id) {
    clearAlert();
    clearStatus();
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
    clearStatus();
    const result = await call("DELETE", API + "/" + id);
    if (!result.ok) {
      showAlert(failure(result));
    } else {
      showStatus("Note deleted.");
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
    clearStatus();
    try {
      const payload = { title: titleInput.value, description: descriptionInput.value };
      const wasEditing = editingId !== null;
      // Any 2xx counts as success: 201 for a new note, 200 for a replay of the same key.
      const result = wasEditing
        ? await call("PUT", API + "/" + editingId, payload)
        : await call("POST", API, payload, { "Idempotency-Key": createKey });
      if (result.ok) {
        resetForm();
        detail.hidden = true;
        showStatus(wasEditing ? "Note updated." : "Note created.");
        await loadNotes();
      } else {
        // Keep what the user typed so they can correct it.
        showAlert(failure(result));
        if (!wasEditing && result.status === 409) {
          // The key was used for different content: drop it, a resubmit gets a fresh key.
          createKey = newKey();
        }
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
    clearStatus();
    resetForm();
  });
  detailClose.addEventListener("click", function () {
    detail.hidden = true;
  });

  loadNotes();
})();