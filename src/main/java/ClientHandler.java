import java.io.*;
import java.net.Socket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

public class ClientHandler implements Runnable {
    private static final Set<String> VALID_PATHS = new HashSet<>(Arrays.asList(
            "/index.html", "/spring.svg", "/spring.png", "/resources.html",
            "/styles.css", "/app.js", "/links.html", "/forms.html",
            "/classic.html", "/events.html", "/events.js"
    ));

    private final Socket socket;

    public ClientHandler(Socket socket) {
        this.socket = socket;
    }

    @Override
    public void run() {
        try (
                BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
                BufferedOutputStream out = new BufferedOutputStream(socket.getOutputStream())
        ) {
            String requestLine = in.readLine();
            if (requestLine == null || requestLine.isEmpty()) {
                return;
            }

            Request request;
            try {
                request = new Request(requestLine);
            } catch (IllegalArgumentException e) {
                respondWithError(out, 400, "Bad Request");
                return;
            }

            String path = request.getPath(); // ← только путь, без query!

            if (!VALID_PATHS.contains(path)) {
                respondWithError(out, 404, "Not Found");
                return;
            }

            Path filePath = Path.of(".", "public", path);
            if (!Files.exists(filePath)) {
                respondWithError(out, 404, "Not Found");
                return;
            }

            String mimeType = Files.probeContentType(filePath);
            if (mimeType == null) {
                mimeType = "application/octet-stream";
            }

            if ("/classic.html".equals(path)) {
                handleClassicHtml(out, filePath, mimeType, request);
            } else {
                sendStaticFile(out, filePath, mimeType);
            }

        } catch (Exception e) {
            System.err.println("Error handling client: " + e.getMessage());
            e.printStackTrace();
        } finally {
            try {
                socket.close();
            } catch (IOException e) {
                System.err.println("Error closing client socket: " + e.getMessage());
            }
        }
    }

    private void respondWithError(BufferedOutputStream out, int statusCode, String statusText) throws IOException {
        String response = String.format(
                "HTTP/1.1 %d %s\r\n" +
                        "Content-Length: 0\r\n" +
                        "Connection: close\r\n" +
                        "\r\n",
                statusCode, statusText
        );
        out.write(response.getBytes());
        out.flush();
    }

    private void handleClassicHtml(BufferedOutputStream out, Path filePath, String mimeType, Request request)
            throws IOException {
        String template = Files.readString(filePath);


        String name = request.getQueryParam("name");
        String time = LocalDateTime.now().toString();

        String contentStr = template
                .replace("{time}", time)
                .replace("{name}", name != null ? name : "Anonymous");

        byte[] content = contentStr.getBytes();

        String header = String.format(
                "HTTP/1.1 200 OK\r\n" +
                        "Content-Type: %s\r\n" +
                        "Content-Length: %d\r\n" +
                        "Connection: close\r\n" +
                        "\r\n",
                mimeType, content.length
        );
        out.write(header.getBytes());
        out.write(content);
        out.flush();
    }

    private void sendStaticFile(BufferedOutputStream out, Path filePath, String mimeType) throws IOException {
        long length = Files.size(filePath);
        String header = String.format(
                "HTTP/1.1 200 OK\r\n" +
                        "Content-Type: %s\r\n" +
                        "Content-Length: %d\r\n" +
                        "Connection: close\r\n" +
                        "\r\n",
                mimeType, length
        );
        out.write(header.getBytes());
        Files.copy(filePath, out);
        out.flush();
    }
}
