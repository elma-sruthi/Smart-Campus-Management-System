
const API = "/api";

const $ = id => document.getElementById(id);

let studentsCache = [];
let booksCache = [];

// TOAST MESSAGE
function showToast(message, error = false) {
    const toast = $("toast");

    toast.textContent = message;
    toast.style.background = error ? "#a83d4b" : "#262944";
    toast.classList.add("show");

    clearTimeout(window.toastTimer);

    window.toastTimer = setTimeout(() => {
        toast.classList.remove("show");
    }, 3500);
}

// API CONNECTION
async function api(path, options = {}) {

    const response = await fetch(API + path, {
        headers: {
            "Content-Type": "application/json"
        },
        ...options
    });

    const text = await response.text();

    let data = {};

    try {
        data = text ? JSON.parse(text) : {};
    } catch {
        data = { message: text };
    }

    if (!response.ok) {
        throw new Error(
            data.error || data.message || "Request failed"
        );
    }

    if (data.success === false) {
        throw new Error(data.error || data.message);
    }

    return data;
}

// GET ARRAY DATA
function getRows(data) {

    if (Array.isArray(data)) {
        return data;
    }

    for (const key of [
        "data",
        "students",
        "books",
        "issuedBooks",
        "issued_books",
        "records"
    ]) {
        if (Array.isArray(data?.[key])) {
            return data[key];
        }
    }

    return [];
}

// GET OBJECT VALUE
function value(obj, keys) {

    for (const key of keys) {
        if (obj?.[key] !== undefined && obj[key] !== null) {
            return obj[key];
        }
    }

    return "—";
}

// PREVENT HTML INJECTION
function safe(text) {

    return String(text ?? "—").replace(/[&<>"']/g, char => ({
        "&": "&amp;",
        "<": "&lt;",
        ">": "&gt;",
        '"': "&quot;",
        "'": "&#39;"
    }[char]));
}

// PAGE NAVIGATION
function go(page) {

    document.querySelectorAll(".page").forEach(section => {
        section.classList.remove("active");
    });

    $("page-" + page).classList.add("active");

    document.querySelectorAll(".nav-item").forEach(button => {
        button.classList.toggle(
            "active",
            button.dataset.page === page
        );
    });

    const names = {
        dashboard: "Dashboard",
        students: "Students",
        books: "Books",
        issue: "Issue Book",
        issued: "Issued Books"
    };

    $("pageTitle").textContent = names[page];

    $("sidebar").classList.remove("open");

    if (page === "dashboard") loadDashboard();
    if (page === "students") loadStudents();
    if (page === "books") loadBooks();

    if (page === "issue") {
        loadStudents();
        loadBooks();
    }

    if (page === "issued") loadIssued();
}

// NAVIGATION BUTTONS
document.querySelectorAll(".nav-item").forEach(button => {
    button.addEventListener("click", () => {
        go(button.dataset.page);
    });
});

document.querySelectorAll("[data-go]").forEach(button => {
    button.addEventListener("click", () => {
        go(button.dataset.go);
    });
});

$("menuToggle").addEventListener("click", () => {
    $("sidebar").classList.toggle("open");
});

// TABLE DISPLAY
function renderTable(id, data, columns) {

    const body = $(id);

    if (!data.length) {
        body.innerHTML = `
            <tr>
                <td colspan="${columns.length}" class="empty">
                    No records found.
                </td>
            </tr>
        `;
        return;
    }

    body.innerHTML = data.map(row => {

        return `
            <tr>
                ${columns.map(keys => `
                    <td>${safe(value(row, keys))}</td>
                `).join("")}
            </tr>
        `;

    }).join("");
}

// DASHBOARD
async function loadDashboard() {

    try {

        const [dashboard, students, books, issued] =
            await Promise.all([
                api("/dashboard"),
                api("/students"),
                api("/books"),
                api("/issued-books")
            ]);

        studentsCache = getRows(students);
        booksCache = getRows(books);

        const issuedRows = getRows(issued);

        const totalStudents = value(
            dashboard,
            ["totalStudents", "students", "studentCount"]
        );

        const totalBooks = value(
            dashboard,
            ["totalBooks", "books", "bookCount"]
        );

        const totalIssued = value(
            dashboard,
            ["totalIssued", "issuedBooks", "issuedCount"]
        );

        const available = value(
            dashboard,
            ["availableBooks", "available", "availableCount"]
        );

        $("statStudents").textContent =
            totalStudents !== "—" ? totalStudents : studentsCache.length;

        $("statBooks").textContent =
            totalBooks !== "—" ? totalBooks : booksCache.length;

        $("statIssued").textContent =
            totalIssued !== "—" ? totalIssued : issuedRows.length;

        $("statAvailable").textContent =
            available !== "—"
                ? available
                : Math.max(0, booksCache.length - issuedRows.length);

        renderTable(
            "recentStudents",
            studentsCache.slice(-5).reverse(),
            [
                ["name", "student_name"],
                ["email"],
                ["course", "department"]
            ]
        );

    } catch (error) {

        showToast("Dashboard error: " + error.message, true);

    }
}

// STUDENTS
async function loadStudents() {

    try {

        const data = await api("/students");

        studentsCache = getRows(data);

        renderTable(
            "studentsTable",
            studentsCache,
            [
                ["id", "student_id"],
                ["name", "student_name"],
                ["email"],
                ["phone", "mobile"],
                ["course", "department"]
            ]
        );

        fillSelects();

    } catch (error) {

        showToast("Could not load students: " + error.message, true);

    }
}

// SHOW STUDENT FORM
$("showStudentForm").addEventListener("click", () => {
    $("studentFormPanel").classList.remove("hidden");
});

// RELOAD STUDENTS
$("reloadStudents").addEventListener("click", loadStudents);

// ADD STUDENT
$("studentForm").addEventListener("submit", async event => {

    event.preventDefault();

    const body = Object.fromEntries(
        new FormData(event.target).entries()
    );

    try {

        await api("/add-student", {
            method: "POST",
            body: JSON.stringify(body)
        });

        event.target.reset();

        $("studentFormPanel").classList.add("hidden");

        showToast("Student added successfully!");

        loadStudents();

    } catch (error) {

        showToast("Could not add student: " + error.message, true);

    }
});

// BOOKS
async function loadBooks() {

    try {

        const data = await api("/books");

        booksCache = getRows(data);

        renderTable(
            "booksTable",
            booksCache,
            [
                ["id", "book_id"],
                ["title", "book_name", "name"],
                ["author"],
                ["quantity", "available_quantity", "copies"]
            ]
        );

        fillSelects();

    } catch (error) {

        showToast("Could not load books: " + error.message, true);

    }
}

// SHOW BOOK FORM
$("showBookForm").addEventListener("click", () => {
    $("bookFormPanel").classList.remove("hidden");
});

// RELOAD BOOKS
$("reloadBooks").addEventListener("click", loadBooks);

// ADD BOOK
$("bookForm").addEventListener("submit", async event => {

    event.preventDefault();

    const body = Object.fromEntries(
        new FormData(event.target).entries()
    );

    body.quantity = Number(body.quantity || 1);

    try {

        await api("/add-book", {
            method: "POST",
            body: JSON.stringify(body)
        });

        event.target.reset();

        $("bookFormPanel").classList.add("hidden");

        showToast("Book added successfully!");

        loadBooks();

    } catch (error) {

        showToast("Could not add book: " + error.message, true);

    }
});

// FILL STUDENT AND BOOK DROPDOWNS
function fillSelects() {

    $("issueStudent").innerHTML =
        '<option value="">Choose a student</option>' +

        studentsCache.map(student => `
            <option value="${safe(value(student, ["id", "student_id"]))}">
                ${safe(value(student, ["name", "student_name"]))}
            </option>
        `).join("");

    $("issueBook").innerHTML =
        '<option value="">Choose a book</option>' +

        booksCache.map(book => `
            <option value="${safe(value(book, ["id", "book_id"]))}">
                ${safe(value(book, ["title", "book_name", "name"]))}
            </option>
        `).join("");
}

// ISSUE BOOK
$("issueForm").addEventListener("submit", async event => {

    event.preventDefault();

    const body = Object.fromEntries(
        new FormData(event.target).entries()
    );

    body.student_id = Number(body.student_id);
    body.book_id = Number(body.book_id);

    try {

        await api("/issue-book", {
            method: "POST",
            body: JSON.stringify(body)
        });

        event.target.reset();

        showToast("Book issued successfully!");

        loadIssued();
        loadDashboard();

    } catch (error) {

        showToast("Could not issue book: " + error.message, true);

    }
});

// ISSUED BOOKS
async function loadIssued() {

    try {

        const data = await api("/issued-books");

        const issued = getRows(data);

        renderTable(
            "issuedTable",
            issued,
            [
                ["id", "issue_id"],
                ["student_name", "name"],
                ["book_title", "title", "book_name"],
                ["issue_date", "date"]
            ]
        );

    } catch (error) {

        showToast("Could not load issued books: " + error.message, true);

    }
}

// RELOAD BUTTONS
$("reloadIssued").addEventListener("click", loadIssued);

$("refreshDashboard").addEventListener("click", loadDashboard);

// INITIAL LOAD
loadDashboard();
