"use strict";

(function () {
  const API = "/api/notes";
  const SEARCH_DEBOUNCE_MS = 250;
  const QUOTE = String.fromCharCode(34);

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
  const detailCreated = document.getElementById("detail-created");
  const detailUpdated = document.getElementById("detail-updated");
  const detailClose = document.getElementById("detail-close");
  const searchInput = document.getElementById("search");
  const searchClear = document.getElementById("search-clear");
  const resultCount = document.getElementById("result-count");
  const pager = document.getElementById("pager");
  const pagePrev = document.getElementById("page-prev");
  const pageNext = document.getElementById("page-next");
  const pageLabel = document.getElementById("page-label");
  const pageSizeSelect = document.getElementById("page-size");

  let editingId = null;
  let saving = false;
  let currentNotes = [];
  let searchQuery = "";
  let page = 0; // zero-based
  let pageSize = Number(pageSizeSelect.value) || 10;
  let total = 0;
  let requestSeq = 0;
  let searchTimer = null;

  const dateFormat = new Intl.DateTimeFormat(undefined, { dateStyle: "medium", timeStyle: "medium" });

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

  // Resolves to {ok, status, body, totalCount}; a network failure resolves to {ok: false, status: 0}.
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
      return { ok: false, status: 0, body: null, totalCount: null };
    }
    let body = null;
    if (response.status !== 204) {
      try {
        body = await response.json();
      } catch (e) {
        body = null;
      }
    }
    const header = response.headers.get("X-Total-Count");
    return {
      ok: response.ok,
      status: response.status,
      body: body,
      totalCount: header === null ? null : Number(header)
    };
  }

  function failure(result) {
    if (result.status === 0) {
      return "Could not reach the server.";
    }
    return describeError(result.status, result.body);
  }

  function formatTime(isoText) {
    const date = new Date(isoText);
    return Number.isNaN(date.getTime()) ? String(isoText || "") : dateFormat.format(date);
  }

  function setTime(element, isoText) {
    element.textContent = formatTime(isoText);
    element.setAttribute("datetime", String(isoText || ""));
  }

  function timeLine(label, className, isoText) {
    const line = document.createElement("p");
    line.className = "note-time";
    line.appendChild(document.createTextNode(label + ": "));
    const time = document.createElement("time");
    time.className = className;
    setTime(time, isoText);
    line.appendChild(time);
    return line;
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

  function totalPages() {
    return Math.max(1, Math.ceil(total / pageSize));
  }

  function noteWord(count) {
    return count === 1 ? "note" : "notes";
  }

  function renderCount() {
    if (total === 0) {
      resultCount.textContent = searchQuery ? "No notes match " + QUOTE + searchQuery + QUOTE + "." : "0 notes";
      return;
    }
    const from = page * pageSize + 1;
    const to = page * pageSize + currentNotes.length;
    let text = "Showing " + from + "-" + to + " of " + total + " " + noteWord(total);
    if (searchQuery) {
      text += " matching " + QUOTE + searchQuery + QUOTE;
    }
    resultCount.textContent = text;
  }

  function renderPager() {
    pager.hidden = total === 0;
    const pages = totalPages();
    pageLabel.textContent = "Page " + (page + 1) + " of " + pages;
    pagePrev.disabled = page <= 0;
    pageNext.disabled = page >= pages - 1;
  }

  function renderNotes() {
    list.textContent = "";
    currentNotes.forEach(function (note) {
      const item = document.createElement("li");
      item.dataset.noteId = String(note.id);

      const title = document.createElement("p");
      title.className = "note-title";
      title.textContent = note.title;

      const description = document.createElement("p");
      description.className = "note-description";
      description.textContent = note.description;

      const times = document.createElement("div");
      times.className = "note-times";
      times.appendChild(timeLine("Created", "note-created", note.createdAt));
      times.appendChild(timeLine("Updated", "note-updated", note.updatedAt));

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
      item.appendChild(times);
      item.appendChild(actions);
      list.appendChild(item);
    });
    // The first-use hint only appears when there are no notes at all (not when a search matches nothing).
    emptyState.hidden = !(total === 0 && !searchQuery);
    renderCount();
    renderPager();
  }

  // Loads the current page from the server. Out-of-date responses are dropped so that quick typing or clicking
  // can never show an older result over a newer one.
  async function loadNotes() {
    const seq = ++requestSeq;
    const params = new URLSearchParams();
    if (searchQuery) {
      params.set("q", searchQuery);
    }
    params.set("limit", String(pageSize));
    params.set("offset", String(page * pageSize));
    const result = await call("GET", API + "?" + params.toString());
    if (seq !== requestSeq) {
      return false;
    }
    if (!result.ok || !Array.isArray(result.body)) {
      showAlert(failure(result));
      return false;
    }
    total = result.totalCount === null || Number.isNaN(result.totalCount) ? result.body.length : result.totalCount;
    if (result.body.length === 0 && total > 0 && page > 0) {
      page = totalPages() - 1;
      return loadNotes();
    }
    currentNotes = result.body;
    renderNotes();
    return true;
  }

  function resetForm() {
    editingId = null;
    form.reset();
    formHeading.textContent = "New note";
  }

  function startEdit(id) {
    const note = currentNotes.find(function (n) {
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
    setTime(detailCreated, result.body.createdAt);
    setTime(detailUpdated, result.body.updatedAt);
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
        if (!wasEditing) {
          // A new note is the newest, so it is on the first page; clear the search so it is visible.
          page = 0;
          searchQuery = "";
          searchInput.value = "";
        }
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

  function applySearch(value) {
    const next = String(value || "").trim();
    if (next === searchQuery) {
      return;
    }
    searchQuery = next;
    page = 0;
    loadNotes();
  }

  function clearSearch() {
    window.clearTimeout(searchTimer);
    searchInput.value = "";
    applySearch("");
    searchInput.focus();
  }

  form.addEventListener("submit", save);
  cancelButton.addEventListener("click", function () {
    clearAlert();
    resetForm();
  });
  detailClose.addEventListener("click", function () {
    detail.hidden = true;
  });

  searchInput.addEventListener("input", function () {
    window.clearTimeout(searchTimer);
    searchTimer = window.setTimeout(function () {
      applySearch(searchInput.value);
    }, SEARCH_DEBOUNCE_MS);
  });
  searchInput.addEventListener("keydown", function (event) {
    if (event.key === "Escape") {
      clearSearch();
    }
  });
  searchClear.addEventListener("click", clearSearch);

  pagePrev.addEventListener("click", function () {
    if (page > 0) {
      page -= 1;
      loadNotes();
    }
  });
  pageNext.addEventListener("click", function () {
    if (page < totalPages() - 1) {
      page += 1;
      loadNotes();
    }
  });
  pageSizeSelect.addEventListener("change", function () {
    pageSize = Number(pageSizeSelect.value) || 10;
    page = 0;
    loadNotes();
  });

  loadNotes();
})();
