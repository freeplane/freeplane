package org.freeplane.plugin.ai.model;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;

class StubHttpURLConnection extends HttpURLConnection {
    static class Responses {
        private record Response(int status, String body) {}
        private final ArrayDeque<Response> pending = new ArrayDeque<>();
        final List<StubHttpURLConnection> connections = new ArrayList<>();

        void add(String body) {
            pending.add(new Response(200, body));
        }

        void fail() {
            pending.add(new Response(500, ""));
        }

        StubHttpURLConnection open(URL url) {
            if (pending.isEmpty())
                throw new AssertionError("Unexpected request: " + url);
            Response response = pending.remove();
            var connection = new StubHttpURLConnection(url, response.status, response.body);
            connections.add(connection);
            return connection;
        }
    }

    private final int responseCode;
    private final byte[] responseBody;
    private final Map<String, String> requestHeaders = new LinkedHashMap<>();
    private final ByteArrayOutputStream requestBody = new ByteArrayOutputStream();

    StubHttpURLConnection(URL url, int responseCode, String responseBody) {
        super(url);
        this.responseCode = responseCode;
        this.responseBody = responseBody.getBytes(StandardCharsets.UTF_8);
    }

    @Override
    public void disconnect() {
    }

    @Override
    public boolean usingProxy() {
        return false;
    }

    @Override
    public void connect() {
    }

    @Override
    public int getResponseCode() {
        return responseCode;
    }

    @Override
    public InputStream getInputStream() throws IOException {
        if (responseCode >= 400) {
            throw new IOException("HTTP " + responseCode);
        }
        return new ByteArrayInputStream(responseBody);
    }

    @Override
    public OutputStream getOutputStream() {
        return requestBody;
    }

    @Override
    public void setRequestProperty(String key, String value) {
        requestHeaders.put(key, value);
    }

    String getRequestHeader(String key) {
        return requestHeaders.get(key);
    }

    String getRequestBody() {
        return new String(requestBody.toByteArray(), StandardCharsets.UTF_8);
    }
}
