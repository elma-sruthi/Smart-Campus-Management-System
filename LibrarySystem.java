import java.io.*;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.sql.*;
import java.util.*;
import com.sun.net.httpserver.*;

public class LibrarySystem {

    // ==============================
    // MYSQL DATABASE DETAILS
    // ==============================

    private static final String URL =
            "jdbc:mysql://localhost:3306/college_library";

    private static final String USER = "root";

    // Change this if your MySQL password is different
    private static final String PASSWORD = "sruthi9505";


    // ==============================
    // MAIN METHOD
    // ==============================

    public static void main(String[] args) throws Exception {

        HttpServer server =
                HttpServer.create(new InetSocketAddress(8080), 0);


        // ==============================
        // API ENDPOINTS
        // ==============================

        add(server,
                "/api/dashboard",
                "GET",
                LibrarySystem::dashboard);

        add(server,
                "/api/students",
                "GET",
                e -> sendJson(
                        e,
                        query(
                                "SELECT * FROM students ORDER BY student_id DESC"
                        )
                )
        );

        add(server,
                "/api/books",
                "GET",
                e -> sendJson(
                        e,
                        query(
                                "SELECT * FROM books ORDER BY book_id DESC"
                        )
                )
        );

        add(server,
                "/api/issued-books",
                "GET",
                e -> sendJson(
                        e,
                        query(
                                "SELECT * FROM issued_books ORDER BY issue_id DESC"
                        )
                )
        );

        add(server,
                "/api/add-student",
                "POST",
                LibrarySystem::addStudent);

        add(server,
                "/api/add-book",
                "POST",
                LibrarySystem::addBook);

        add(server,
                "/api/issue-book",
                "POST",
                LibrarySystem::issueBook);


        // ==============================
        // SERVE FRONTEND FILES
        // ==============================

        server.createContext("/", LibrarySystem::serveStatic);


        // ==============================
        // START SERVER
        // ==============================

        server.setExecutor(null);

        System.out.println("==============================================");
        System.out.println(" Smart Campus Management System");
        System.out.println(" Server: http://localhost:8080");
        System.out.println(" Database: college_library");
        System.out.println("==============================================");

        server.start();
    }


    // ==============================
    // HANDLER INTERFACE
    // ==============================

    private interface Handler {

        void run(HttpExchange e) throws Exception;

    }


    // ==============================
    // ADD API HANDLER
    // ==============================

    private static void add(
            HttpServer server,
            String path,
            String method,
            Handler handler) {

        server.createContext(path, e -> {

            try {

                cors(e);

                if ("OPTIONS".equalsIgnoreCase(
                        e.getRequestMethod())) {

                    return;
                }

                if (!method.equalsIgnoreCase(
                        e.getRequestMethod())) {

                    send(
                            e,
                            405,
                            "{\"status\":\"Error\",\"message\":\"Method not allowed\"}"
                    );

                    return;
                }

                handler.run(e);

            } catch (Exception ex) {

                ex.printStackTrace();

                send(
                        e,
                        500,
                        error(ex.getMessage())
                );
            }
        });
    }


    // ==============================
    // CORS
    // ==============================

    private static void cors(HttpExchange e)
            throws IOException {

        e.getResponseHeaders().set(
                "Access-Control-Allow-Origin",
                "*"
        );

        e.getResponseHeaders().set(
                "Access-Control-Allow-Headers",
                "Content-Type"
        );

        e.getResponseHeaders().set(
                "Access-Control-Allow-Methods",
                "GET, POST, OPTIONS"
        );

        if ("OPTIONS".equalsIgnoreCase(
                e.getRequestMethod())) {

            e.sendResponseHeaders(204, -1);
        }
    }


    // ==============================
    // DATABASE CONNECTION
    // ==============================

    private static Connection connect()
            throws SQLException {

        return DriverManager.getConnection(
                URL,
                USER,
                PASSWORD
        );
    }


    // ==============================
    // DASHBOARD
    // ==============================

    private static void dashboard(
            HttpExchange e) throws Exception {

        try (Connection c = connect()) {

            int students =
                    count(c, "students");

            int books =
                    count(c, "books");

            int issued =
                    count(c, "issued_books");

            int available =
                    availableBooks(c);

            String json =
                    "{"
                    + "\"students\":" + students + ","
                    + "\"books\":" + books + ","
                    + "\"issued\":" + issued + ","
                    + "\"available\":" + available
                    + "}";

            sendJson(e, json);
        }
    }


    // ==============================
    // COUNT TABLE RECORDS
    // ==============================

    private static int count(
            Connection c,
            String table)
            throws SQLException {

        String sql =
                "SELECT COUNT(*) FROM " + table;

        try (
                Statement st = c.createStatement();
                ResultSet rs = st.executeQuery(sql)
        ) {

            rs.next();

            return rs.getInt(1);
        }
    }


    // ==============================
    // AVAILABLE BOOKS
    // ==============================

    private static int availableBooks(
            Connection c)
            throws SQLException {

        String availableColumn =
                findColumn(
                        c,
                        "books",
                        "available",
                        "available_quantity",
                        "available_copies"
                );

        if (availableColumn != null) {

            String sql =
                    "SELECT COALESCE(SUM("
                    + availableColumn
                    + "),0) FROM books";

            try (
                    Statement st = c.createStatement();
                    ResultSet rs = st.executeQuery(sql)
            ) {

                rs.next();

                return rs.getInt(1);
            }
        }

        return Math.max(
                0,
                count(c, "books")
                        - count(c, "issued_books")
        );
    }


    // ==============================
    // ADD STUDENT
    // ==============================

    private static void addStudent(
            HttpExchange e)
            throws Exception {

        Map<String, String> body =
                body(e);

        String sql =
                "INSERT INTO students "
                + "(name,email,phone,course) "
                + "VALUES (?,?,?,?)";

        try (
                Connection c = connect();
                PreparedStatement p =
                        c.prepareStatement(sql)
        ) {

            p.setString(
                    1,
                    body.getOrDefault(
                            "name",
                            ""
                    )
            );

            p.setString(
                    2,
                    body.getOrDefault(
                            "email",
                            ""
                    )
            );

            p.setString(
                    3,
                    body.getOrDefault(
                            "phone",
                            ""
                    )
            );

            p.setString(
                    4,
                    body.getOrDefault(
                            "course",
                            ""
                    )
            );

            p.executeUpdate();
        }

        sendMessage(
                e,
                "Student added successfully"
        );
    }


    // ==============================
    // ADD BOOK
    // ==============================

    private static void addBook(
            HttpExchange e)
            throws Exception {

        Map<String, String> body =
                body(e);

        try (Connection c = connect()) {

            String title =
                    findColumn(
                            c,
                            "books",
                            "title",
                            "book_title",
                            "book_name",
                            "name"
                    );

            String author =
                    findColumn(
                            c,
                            "books",
                            "author",
                            "writer"
                    );

            String quantity =
                    findColumn(
                            c,
                            "books",
                            "quantity",
                            "total_quantity",
                            "total_copies",
                            "copies"
                    );

            String available =
                    findColumn(
                            c,
                            "books",
                            "available",
                            "available_quantity",
                            "available_copies"
                    );


            if (title == null ||
                    author == null) {

                throw new SQLException(
                        "Could not find title/author columns in books table. "
                        + "Run DESCRIBE books; in MySQL."
                );
            }


            List<String> columns =
                    new ArrayList<>();

            List<Object> values =
                    new ArrayList<>();


            columns.add(title);

            values.add(
                    body.getOrDefault(
                            "title",
                            ""
                    )
            );


            columns.add(author);

            values.add(
                    body.getOrDefault(
                            "author",
                            ""
                    )
            );


            if (quantity != null) {

                columns.add(quantity);

                values.add(
                        Integer.parseInt(
                                body.getOrDefault(
                                        "quantity",
                                        "1"
                                )
                        )
                );
            }


            if (available != null) {

                columns.add(available);

                values.add(
                        Integer.parseInt(
                                body.getOrDefault(
                                        "quantity",
                                        "1"
                                )
                        )
                );
            }


            String marks =
                    String.join(
                            ",",
                            Collections.nCopies(
                                    columns.size(),
                                    "?"
                            )
                    );


            String sql =
                    "INSERT INTO books ("
                    + String.join(
                            ",",
                            columns
                    )
                    + ") VALUES ("
                    + marks
                    + ")";


            try (
                    PreparedStatement p =
                            c.prepareStatement(sql)
            ) {

                for (
                        int i = 0;
                        i < values.size();
                        i++
                ) {

                    p.setObject(
                            i + 1,
                            values.get(i)
                    );
                }

                p.executeUpdate();
            }
        }


        sendMessage(
                e,
                "Book added successfully"
        );
    }


    // ==============================
    // ISSUE BOOK
    // ==============================

    private static void issueBook(
            HttpExchange e)
            throws Exception {

        Map<String, String> body =
                body(e);

        int studentId =
                Integer.parseInt(
                        body.getOrDefault(
                                "studentId",
                                "0"
                        )
                );

        int bookId =
                Integer.parseInt(
                        body.getOrDefault(
                                "bookId",
                                "0"
                        )
                );


        try (Connection c = connect()) {

            c.setAutoCommit(false);

            try {

                if (!exists(
                        c,
                        "students",
                        "student_id",
                        studentId
                )) {

                    throw new SQLException(
                            "Student ID not found"
                    );
                }


                if (!exists(
                        c,
                        "books",
                        "book_id",
                        bookId
                )) {

                    throw new SQLException(
                            "Book ID not found"
                    );
                }


                String available =
                        findColumn(
                                c,
                                "books",
                                "available",
                                "available_quantity",
                                "available_copies"
                        );


                if (available != null) {

                    String sql =
                            "UPDATE books SET "
                            + available
                            + "="
                            + available
                            + "-1 WHERE book_id=? "
                            + "AND "
                            + available
                            + ">0";


                    try (
                            PreparedStatement p =
                                    c.prepareStatement(sql)
                    ) {

                        p.setInt(
                                1,
                                bookId
                        );

                        if (
                                p.executeUpdate()
                                == 0
                        ) {

                            throw new SQLException(
                                    "This book is not available"
                            );
                        }
                    }
                }


                String sql =
                        "INSERT INTO issued_books "
                        + "(student_id,book_id,issue_date) "
                        + "VALUES (?,?,CURDATE())";


                try (
                        PreparedStatement p =
                                c.prepareStatement(sql)
                ) {

                    p.setInt(
                            1,
                            studentId
                    );

                    p.setInt(
                            2,
                            bookId
                    );

                    p.executeUpdate();
                }


                c.commit();

            } catch (Exception ex) {

                c.rollback();

                throw ex;
            }
        }


        sendMessage(
                e,
                "Book issued successfully"
        );
    }


    // ==============================
    // CHECK RECORD EXISTS
    // ==============================

    private static boolean exists(
            Connection c,
            String table,
            String key,
            int id)
            throws SQLException {

        String sql =
                "SELECT 1 FROM "
                + table
                + " WHERE "
                + key
                + "=? LIMIT 1";


        try (
                PreparedStatement p =
                        c.prepareStatement(sql)
        ) {

            p.setInt(
                    1,
                    id
            );

            try (
                    ResultSet r =
                            p.executeQuery()
            ) {

                return r.next();
            }
        }
    }


    // ==============================
    // FIND COLUMN
    // ==============================

    private static String findColumn(
            Connection c,
            String table,
            String... candidates)
            throws SQLException {

        Set<String> names =
                new HashSet<>();


        String sql =
                "SHOW COLUMNS FROM "
                + table;


        try (
                PreparedStatement p =
                        c.prepareStatement(sql);
                ResultSet r =
                        p.executeQuery()
        ) {

            while (r.next()) {

                names.add(
                        r.getString(
                                "Field"
                        ).toLowerCase()
                );
            }
        }


        for (String candidate : candidates) {

            if (
                    names.contains(
                            candidate.toLowerCase()
                    )
            ) {

                return candidate;
            }
        }


        return null;
    }


    // ==============================
    // DATABASE QUERY
    // ==============================

    private static String query(
            String sql)
            throws SQLException {

        StringBuilder out =
                new StringBuilder(
                        "{\"status\":\"Success\",\"data\":["
                );


        try (
                Connection c = connect();
                Statement st = c.createStatement();
                ResultSet r =
                        st.executeQuery(sql)
        ) {

            ResultSetMetaData metadata =
                    r.getMetaData();

            boolean firstRow = true;


            while (r.next()) {

                if (!firstRow) {

                    out.append(",");
                }

                firstRow = false;

                out.append("{");


                for (
                        int i = 1;
                        i <= metadata.getColumnCount();
                        i++
                ) {

                    if (i > 1) {

                        out.append(",");
                    }


                    String name =
                            metadata.getColumnLabel(i);


                    out.append("\"")
                            .append(
                                    escape(name)
                            )
                            .append("\":");


                    Object value =
                            r.getObject(i);


                    if (value == null) {

                        out.append("null");

                    } else {

                        out.append("\"")
                                .append(
                                        escape(
                                                String.valueOf(
                                                        value
                                                )
                                        )
                                )
                                .append("\"");
                    }
                }


                out.append("}");
            }
        }


        out.append("]}");

        return out.toString();
    }


    // ==============================
    // READ REQUEST BODY
    // ==============================

    private static Map<String, String> body(
            HttpExchange e)
            throws IOException {

        String s =
                new String(
                        e.getRequestBody()
                                .readAllBytes(),
                        StandardCharsets.UTF_8
                );


        Map<String, String> map =
                new HashMap<>();


        java.util.regex.Matcher matcher =
                java.util.regex.Pattern
                        .compile(
                                "\"([^\"]+)\"\\s*:\\s*"
                                + "(?:\"([^\"]*)\"|"
                                + "(-?\\d+(?:\\.\\d+)?))"
                        )
                        .matcher(s);


        while (matcher.find()) {

            map.put(
                    matcher.group(1),
                    matcher.group(2) != null
                            ? matcher.group(2)
                            : matcher.group(3)
            );
        }


        return map;
    }


    // ==============================
    // JSON RESPONSE
    // ==============================

    private static void sendJson(
            HttpExchange e,
            String json)
            throws IOException {

        send(
                e,
                200,
                json
        );
    }


    private static void sendMessage(
            HttpExchange e,
            String message)
            throws IOException {

        send(
                e,
                200,
                "{\"status\":\"Success\",\"message\":\""
                        + escape(message)
                        + "\"}"
        );
    }


    private static String error(
            String message) {

        return
                "{\"status\":\"Error\",\"message\":\""
                        + escape(
                                message == null
                                        ? "Unknown error"
                                        : message
                        )
                        + "\"}";
    }


    // ==============================
    // ESCAPE JSON
    // ==============================

    private static String escape(
            String s) {

        if (s == null) {

            return "";
        }

        return s
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\r", "")
                .replace("\n", "\\n");
    }


    // ==============================
    // SEND RESPONSE
    // ==============================

    private static void send(
            HttpExchange e,
            int code,
            String response)
            throws IOException {

        byte[] data =
                response.getBytes(
                        StandardCharsets.UTF_8
                );


        e.getResponseHeaders().set(
                "Content-Type",
                "application/json; charset=UTF-8"
        );


        e.sendResponseHeaders(
                code,
                data.length
        );


        try (
                OutputStream os =
                        e.getResponseBody()
        ) {

            os.write(data);
        }
    }


    // ==========================================================
    // SERVE HTML / CSS / JAVASCRIPT FILES
    // ==========================================================

    private static void serveStatic(
            HttpExchange e)
            throws IOException {

        String path =
                e.getRequestURI().getPath();


        // When user opens http://localhost:8080/
        // automatically open index.html

        if (
                path.equals("/")
                || path.isEmpty()
        ) {

            path = "/index.html";
        }


        // Security check

        if (path.contains("..")) {

            send(
                    e,
                    403,
                    "{\"status\":\"Error\",\"message\":\"Forbidden\"}"
            );

            return;
        }


        // Remove first /

        String fileName =
                path.substring(1);


        File file =
                new File(fileName);


        // File does not exist

        if (
                !file.exists()
                || !file.isFile()
        ) {

            send(
                    e,
                    404,
                    "{\"status\":\"Error\",\"message\":\"File not found\"}"
            );

            return;
        }


        // Read file

        byte[] data =
                Files.readAllBytes(
                        file.toPath()
                );


        // Determine file type

        String contentType =
                "text/plain; charset=UTF-8";


        if (
                fileName.endsWith(
                        ".html"
                )
        ) {

            contentType =
                    "text/html; charset=UTF-8";

        } else if (
                fileName.endsWith(
                        ".css"
                )
        ) {

            contentType =
                    "text/css; charset=UTF-8";

        } else if (
                fileName.endsWith(
                        ".js"
                )
        ) {

            contentType =
                    "application/javascript; charset=UTF-8";

        } else if (
                fileName.endsWith(
                        ".json"
                )
        ) {

            contentType =
                    "application/json; charset=UTF-8";

        } else if (
                fileName.endsWith(
                        ".png"
                )
        ) {

            contentType =
                    "image/png";

        } else if (
                fileName.endsWith(
                        ".jpg"
                )
                || fileName.endsWith(
                        ".jpeg"
                )
        ) {

            contentType =
                    "image/jpeg";

        } else if (
                fileName.endsWith(
                        ".svg"
                )
        ) {

            contentType =
                    "image/svg+xml";

        } else if (
                fileName.endsWith(
                        ".ico"
                )
        ) {

            contentType =
                    "image/x-icon";
        }


        // Send file

        e.getResponseHeaders().set(
                "Content-Type",
                contentType
        );


        e.sendResponseHeaders(
                200,
                data.length
        );


        try (
                OutputStream os =
                        e.getResponseBody()
        ) {

            os.write(data);
        }
    }
}