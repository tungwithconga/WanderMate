package com.travelplanner.ai;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.http.MediaType;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Gemini generateContent với structured output (responseMimeType JSON + responseJsonSchema). */
public class GeminiJsonClient implements AiJson {

    private final RestClient client;
    private final String model;

    public GeminiJsonClient(RestClient client, String model) {
        this.client = client;
        this.model = model;
    }

    @Override
    public boolean enabled() {
        return true;
    }

    @Override
    public String generate(String system, String prompt, Map<String, Object> schema, double temperature) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("systemInstruction", Map.of("parts", List.of(Map.of("text", system))));
        body.put("contents", List.of(Map.of("role", "user", "parts", List.of(Map.of("text", prompt)))));
        body.put("generationConfig", Map.of(
                "responseMimeType", "application/json",
                "responseJsonSchema", schema,
                "temperature", temperature));
        try {
            JsonNode res = client.post()
                    .uri("/v1beta/models/{model}:generateContent", model)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(JsonNode.class);
            StringBuilder sb = new StringBuilder();
            if (res != null) {
                for (JsonNode part : res.path("candidates").path(0).path("content").path("parts")) {
                    sb.append(part.path("text").asText(""));
                }
            }
            if (sb.isEmpty()) throw new AiUnavailableException("Gemini trả về rỗng", false, null);
            return sb.toString();
        } catch (HttpClientErrorException.TooManyRequests e) {
            throw new AiUnavailableException("Gemini hết lượt tạm thời", true, e);
        } catch (RestClientException e) {
            throw new AiUnavailableException("Gemini lỗi: " + e.getMessage(), false, e);
        }
    }

    /** Lấy phần JSON object trong chuỗi (phòng khi mô hình thêm chữ thừa). */
    public static String jsonObject(String text) {
        int a = text.indexOf('{'), b = text.lastIndexOf('}');
        if (a < 0 || b <= a) throw new IllegalStateException("Không có JSON");
        return text.substring(a, b + 1);
    }
}
