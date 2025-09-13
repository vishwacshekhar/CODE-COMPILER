// File: PistonCompilerServer.java
import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpExchange;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.json.JSONObject;

// Main class for our simple Java web server.
public class PistonCompilerServer {

    // Piston API endpoint. No credentials needed.
    private static final String PISTON_API_URL = "https://emkc.org/api/v2/piston/execute";

    // Main method to start the server.
    public static void main(String[] args) throws IOException {
        int port = 8000;
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/runCode", new RunCodeHandler());
        server.setExecutor(null); 
        System.out.println("Server is listening on port " + port);
        server.start();
    }

    // This handler will process the incoming HTTP requests from the front-end.
    static class RunCodeHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            // Set CORS headers to allow communication from the front-end.
            exchange.getResponseHeaders().add("Access-Control-Allow-Origin", "*");
            exchange.getResponseHeaders().add("Access-Control-Allow-Methods", "POST, OPTIONS");
            exchange.getResponseHeaders().add("Access-Control-Allow-Headers", "Content-Type");

            // Handle preflight OPTIONS request
            if ("OPTIONS".equals(exchange.getRequestMethod())) {
                exchange.sendResponseHeaders(204, -1);
                return;
            }

            if (!"POST".equals(exchange.getRequestMethod())) {
                String response = "Invalid request method.";
                exchange.sendResponseHeaders(405, response.length());
                OutputStream os = exchange.getResponseBody();
                os.write(response.getBytes());
                os.close();
                return;
            }

            // Read the JSON request body from the front-end.
            InputStream requestBody = exchange.getRequestBody();
            String requestJson = new String(requestBody.readAllBytes());
            JSONObject jsonObject = new JSONObject(requestJson);

            String code = jsonObject.getString("code");
            String language = jsonObject.getString("language");
            String version = "15.0.2"; 
            String input = jsonObject.getString("input"); // Get the user input from the JSON

            // Create the JSON payload for the Piston API.
            JSONObject pistonPayload = new JSONObject();
            pistonPayload.put("language", language);
            pistonPayload.put("version", version);
            pistonPayload.put("files", new JSONObject[] {
                new JSONObject().put("name", "Main.java").put("content", code)
            });
            pistonPayload.put("stdin", input); // Add the user input to the payload

            try {
                // Set up the HTTP client and request to the Piston API.
                HttpClient client = HttpClient.newHttpClient();
                HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(PISTON_API_URL))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(pistonPayload.toString()))
                    .build();

                // Send the request and get the response from Piston.
                HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

                // Send the response from Piston back to the front-end.
                exchange.sendResponseHeaders(200, response.body().getBytes().length);
                OutputStream os = exchange.getResponseBody();
                os.write(response.body().getBytes());
                os.close();

            } catch (Exception e) {
                // Handle any exceptions during the API call.
                String errorResponse = "{\"output\": \"An internal server error occurred: " + e.getMessage() + "\"}";
                exchange.sendResponseHeaders(500, errorResponse.length());
                OutputStream os = exchange.getResponseBody();
                os.write(errorResponse.getBytes());
                os.close();
            }
        }
    }
}
