# Smart Campus Management System

This version gives the existing `college_library` MySQL database a modern web UI.

## What is included
- Dashboard with student/book/issued/available counts
- Student add + view
- Book add + view
- Issue book
- Issued books view
- JDBC connection to `college_library`
- Responsive modern UI

## Before running
1. Keep MySQL Server running.
2. Make sure your database is named `college_library`.
3. In `LibrarySystem.java`, replace:
   `YOUR_PASSWORD`
   with your actual MySQL root password.
4. Add MySQL Connector/J JAR to the Java/Eclipse project classpath.
5. Compile and run `LibrarySystem.java`.
6. Open `index.html` in the browser.

The browser UI talks to:
`http://localhost:8080/api/...`

## Important
Your existing tables are used; this code does not create or delete your database.

The book insert code tries to recognize common column names:
- title / book_title / book_name / name
- author / writer
- quantity / total_quantity / total_copies / copies
- available / available_quantity / available_copies

If your `books` table uses different names, run `DESCRIBE books;` in MySQL Workbench and change the candidate names in `findColumn()`.

## Suggested Eclipse structure
Create a Java project and put:
- LibrarySystem.java in src
- MySQL Connector/J JAR in Referenced Libraries

Keep `index.html`, `style.css`, and `app.js` together in a web folder.
