"use strict";

// Notes UI. Server data is written with textContent only (never as HTML). Validation rules live on the server; the
// field messages shown here come from the server's fieldErrors (REQ-026).
(function () {
  const API = "/api/notes";

  const form = document.getElementById("note-form");
  const formHeading = document.getElementById("form-heading");
  const titleInput = document.getElementById("title");
  const descriptionInput = document.getElementById("description");
  const titleError = document.getElementById("title-error");
  const descriptionError = document.getElementById("description-error");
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
  // Edit pre-fill state (CR-002): the form is disabled while the fresh read is pending, and a response that is no longer
  // the latest request (or was cancelled) is ignored.
  let editSeq = 0;
  let loadingEdit = false;
  // One key per create submission (REQ-005). Kept for a retry after a 400, a 5xx or a network failure; replaced after
  // a 2xx, after Cancel and after a 409.
  let createKey = newKey();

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

  function setFieldError(input, slot, message) {
    slot.textContent = message;
    slot.hidden = false;
    input.setAttribute("aria-invalid", "true");
  }

  function clearFieldErrors() {
    [
      [titleInput, titleError],
      [descriptionInput, descriptionError],
    ].forEach(function (pair) {
      pair[1].textContent = "";
      pair[1].hidden = true;
      pair[0].removeAttribute("aria-invalid");
    });
  }

  function showFieldErrors(fieldErrors) {
    clearFieldErrors();
    if (!Array.isArray(fieldErrors)) {
      return;
    }
    const messages = { title: [], description: [] };
    fieldErrors.forEach(function (e) {
      if (e && messages[e.field] && typeof e.message === "string") {
        messages[e.field].push(e.message);
      }
    });
    if (messages.title.length > 0) {
      setFieldError(titleInput, titleError, messages.title.join("; "));
    }
    if (messages.description.length > 0) {
      setFieldError(descriptionInput, descriptionError, messages.description.join("; "));
    }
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

  // ariaLabel (optional) gives repeated list buttons an accessible name that includes the note title (CR-005). It is set
  // as an attribute, so it is text and never HTML.
  function button(label, className, handler, ariaLabel) {
    const b = document.createElement("button");
    b.type = "button";
    b.textContent = label;
    if (ariaLabel) {
      b.setAttribute("aria-label", ariaLabel);
    }
    if (className) {
      b.className = className;
    }
    b.addEventListener("click", handler);
    return b;
  }

  // The list shows the title only (REQ-007); the description is shown in the details panel.
  function renderNotes(notes) {
    list.textContent = "";
    notes.forEach(function (note) {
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
        }, "View note: " + note.title)
      );
      actions.appendChild(
        button("Edit", "secondary", function () {
          startEdit(note.id);
        }, "Edit note: " + note.title)
      );
      actions.appendChild(
        button("Delete", "danger", function () {
          deleteNote(note.id);
        }, "Delete note: " + note.title)
      );

      item.appendChild(title);
      item.appendChild(actions);
      list.appendChild(item);
    });
    // The empty state is shown only after a successful load of an empty list (REQ-009).
    emptyState.hidden = notes.length !== 0;
  }

  async function loadNotes() {
    const result = await call("GET", API);
    if (!result.ok || !Array.isArray(result.body)) {
      // An error is not "no notes": keep the empty state hidden.
      emptyState.hidden = true;
      showAlert(failure(result));
      return false;
    }
    renderNotes(result.body);
    return true;
  }

  function setLoadingEdit(loading) {
    loadingEdit = loading;
    titleInput.disabled = loading;
    descriptionInput.disabled = loading;
    saveButton.disabled = loading;
  }

  function resetForm() {
    // Invalidates a pending Edit pre-fill and unlocks the form.
    editSeq++;
    setLoadingEdit(false);
    editingId = null;
    form.reset();
    clearFieldErrors();
    formHeading.textContent = "New note";
    createKey = newKey();
  }

  function detailShows(id) {
    return !detail.hidden && detail.dataset.noteId === String(id);
  }

  // Edit pre-fills from a fresh read, so the form shows the stored values and a deleted note gives a 404 path
  // (REQ-012, REQ-017).
  async function startEdit(id) {
    // Not while a save is in flight: its success path would reset the form and drop edit mode.
    if (saving) {
      return;
    }
    clearAlert();
    clearStatus();
    const token = ++editSeq;
    // The form is locked until the stored values arrive, so nothing typed can be overwritten.
    setLoadingEdit(true);
    try {
      const result = await call("GET", API + "/" + id);
      if (token !== editSeq) {
        // A newer Edit click or a Cancel replaced this request: ignore the stale response.
        return;
      }
      if (!result.ok) {
        setLoadingEdit(false);
        showAlert(failure(result));
        if (result.status === 404) {
          if (editingId === id) {
            resetForm();
          }
          if (detailShows(id)) {
            detail.hidden = true;
          }
          await loadNotes();
        }
        return;
      }
      clearFieldErrors();
      editingId = id;
      titleInput.value = result.body.title;
      descriptionInput.value = result.body.description;
      formHeading.textContent = "Edit note";
      setLoadingEdit(false);
      titleInput.focus();
    } finally {
      if (token === editSeq && loadingEdit) {
        setLoadingEdit(false);
      }
    }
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
    // Cancel sends no request and changes nothing (REQ-019, REQ-021, BR-003).
    if (!window.confirm("Delete this note?")) {
      return;
    }
    clearAlert();
    clearStatus();
    const result = await call("DELETE", API + "/" + id);
    if (result.ok) {
      showStatus("Note deleted.");
    } else {
      showAlert(failure(result));
    }
    if (result.ok || result.status === 404) {
      if (detailShows(id)) {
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
    // A second click while a save is in flight is ignored (REQ-005, first line of defence).
    if (saving || loadingEdit) {
      return;
    }
    saving = true;
    saveButton.disabled = true;
    clearAlert();
    clearStatus();
    clearFieldErrors();
    try {
      const payload = { title: titleInput.value, description: descriptionInput.value };
      const updatingId = editingId;
      const result =
        updatingId !== null
          ? await call("PUT", API + "/" + updatingId, payload)
          : await call("POST", API, payload, { "Idempotency-Key": createKey });

      if (result.ok) {
        // Any 2xx is success: 201 for a new note, 200 for a replay of the same key or an update.
        if (updatingId !== null && detailShows(updatingId)) {
          detailTitle.textContent = result.body.title;
          detailDescription.textContent = result.body.description;
        }
        resetForm();
        showStatus(updatingId !== null ? "Note updated." : "Note created.");
        await loadNotes();
        return;
      }

      // Every failure keeps what the user typed (REQ-028). No success message is shown.
      if (result.status === 409 && updatingId === null) {
        showAlert(failure(result) + " Your values are still in the form.");
        // The key was used for different content: use a new key for the next Save, and refresh the list so a note
        // stored by the earlier attempt becomes visible.
        createKey = newKey();
        await loadNotes();
      } else if (result.status === 404 && updatingId !== null) {
        showAlert(failure(result));
        if (detailShows(updatingId)) {
          detail.hidden = true;
        }
        resetForm();
        await loadNotes();
      } else {
        showAlert(failure(result));
        if (result.status === 400) {
          showFieldErrors(result.body && result.body.fieldErrors);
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
