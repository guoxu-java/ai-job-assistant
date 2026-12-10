package org.example;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ChatClient {
    private String apiKey;
    private String url;
    private String model;
    private ObjectMapper mapper = new ObjectMapper();
    public ChatClient(String apiKey, String url, String model) {
        this.apiKey = apiKey;
        this.url = url;
        this.model = model;
    }


    public String chat(String userMessage) {
        try {
            List<Map<String, String>> messages = new ArrayList<>();
            Map<String, String> m = new HashMap<>();
            m.put("role", "user");
            m.put("content", userMessage);
            messages.add(m);

            Map<String, Object> bodyMap = new HashMap<>();
            bodyMap.put("model", model);
            bodyMap.put("messages", messages);

            String body = mapper.writeValueAsString(bodyMap);

            HttpClient client = HttpClient.newHttpClient();
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .header("Authorization", "Bearer " + apiKey)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();

            var response = client.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() == 200) {
                JsonNode root = mapper.readTree(response.body());
                return root.path("choices").get(0).path("message").path("content").asText();
            } else {
                return "请求失败：" + response.statusCode() + " " + response.body();
            }
        } catch (IOException e) {
            return "网络出问题了：" + e.getMessage();
        } catch (InterruptedException e) {
            return "请求被中断";
        }

    }
}

