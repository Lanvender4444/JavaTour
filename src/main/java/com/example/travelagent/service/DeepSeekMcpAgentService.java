package com.example.travelagent.service;

import com.example.travelagent.dto.ItineraryDayResponse;
import com.example.travelagent.entity.Destination;
import com.example.travelagent.exception.BusinessException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

@Service
public class DeepSeekMcpAgentService {

    private static final Logger log = LoggerFactory.getLogger(DeepSeekMcpAgentService.class);

    private static final String NORMALIZE_BUDGET_TOOL = "mcp_normalize_budget_level";
    private static final String NORMALIZE_INTERESTS_TOOL = "mcp_normalize_interests";
    private static final String ESTIMATE_BUDGET_TOOL = "mcp_estimate_budget";
    private static final String BUILD_ITINERARY_TOOL = "mcp_build_itinerary";

    private static final String SYSTEM_PROMPT = """
            You are a travel planning AI agent.
            Use the MCP-style tools before producing a final travel plan.
            The application executes the tools and sends their results back to you.
            Call tools for budget normalization, interest normalization, budget estimation, and itinerary building.
            After tool results are available, return only JSON with this shape:
            {
              "budgetLevel": "BUDGET|STANDARD|LUXURY",
              "interests": ["interest"],
              "estimatedBudget": 123.45,
              "itinerary": [
                {"day": 1, "theme": "Day 1 - theme", "activities": ["Morning: ...", "Afternoon: ...", "Evening: ..."]}
              ]
            }
            Keep the itinerary array length equal to the requested day count.
            """;

    private final ObjectMapper objectMapper;
    private final RestTemplate restTemplate;
    private final boolean enabled;
    private final String apiKey;
    private final String baseUrl;
    private final String model;
    private final boolean thinkingEnabled;
    private final int maxToolRounds;

    public DeepSeekMcpAgentService(
            ObjectMapper objectMapper,
            RestTemplateBuilder restTemplateBuilder,
            @Value("${travel-agent.deepseek.enabled:false}") boolean enabled,
            @Value("${travel-agent.deepseek.api-key:}") String apiKey,
            @Value("${travel-agent.deepseek.base-url:https://api.deepseek.com}") String baseUrl,
            @Value("${travel-agent.deepseek.model:deepseek-v4-pro}") String model,
            @Value("${travel-agent.deepseek.thinking-enabled:false}") boolean thinkingEnabled,
            @Value("${travel-agent.deepseek.max-tool-rounds:6}") int maxToolRounds
    ) {
        this.objectMapper = objectMapper;
        this.restTemplate = restTemplateBuilder
                .setConnectTimeout(Duration.ofSeconds(5))
                .setReadTimeout(Duration.ofSeconds(30))
                .build();
        this.enabled = enabled;
        this.apiKey = apiKey;
        this.baseUrl = trimTrailingSlash(baseUrl);
        this.model = model;
        this.thinkingEnabled = thinkingEnabled;
        this.maxToolRounds = maxToolRounds;
    }

    public TravelPlanAgentResult createPlan(
            Destination destination,
            int days,
            String budgetLevel,
            List<String> interests
    ) {
        AgentState state = new AgentState(destination, days, budgetLevel, interests);
        if (!enabled) {
            fillMissingWithLocalTools(state);
            return state.toResult();
        }
        if (apiKey == null || apiKey.isBlank()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "DeepSeek API key is required when DeepSeek agent is enabled");
        }

        try {
            return runDeepSeekToolLoop(state);
        } catch (HttpStatusCodeException ex) {
            log.warn("DeepSeek MCP agent call failed: HTTP {}, body={}", ex.getRawStatusCode(), ex.getResponseBodyAsString());
            throw new BusinessException(
                    HttpStatus.BAD_GATEWAY,
                    "DeepSeek MCP agent call failed: HTTP " + ex.getRawStatusCode()
                            + " - " + summarizeDeepSeekError(ex.getResponseBodyAsString())
            );
        } catch (RestClientException | JsonProcessingException | IllegalArgumentException ex) {
            log.warn("DeepSeek MCP agent call failed", ex);
            throw new BusinessException(HttpStatus.BAD_GATEWAY, "DeepSeek MCP agent call failed");
        }
    }

    private TravelPlanAgentResult runDeepSeekToolLoop(AgentState state) throws JsonProcessingException {
        List<Map<String, Object>> messages = new ArrayList<>();
        messages.add(message("system", SYSTEM_PROMPT));
        messages.add(message("user", buildUserPrompt(state)));

        for (int round = 0; round < maxToolRounds; round++) {
            boolean readyForFinalAnswer = state.isComplete();
            JsonNode assistant = sendChatCompletion(messages, readyForFinalAnswer ? "none" : "required");
            messages.add(toAssistantMessage(assistant));

            JsonNode toolCalls = assistant.path("tool_calls");
            if (toolCalls.isArray() && toolCalls.size() > 0) {
                for (JsonNode toolCall : toolCalls) {
                    ToolExecution execution = executeToolCall(toolCall, state);
                    messages.add(toolMessage(execution.toolCallId(), execution.content()));
                }
                continue;
            }

            String content = textValue(assistant, "content", "");
            if (!content.isBlank()) {
                return parseFinalResult(content, state);
            }
        }

        fillMissingWithLocalTools(state);
        return state.toResult();
    }

    private JsonNode sendChatCompletion(
            List<Map<String, Object>> messages,
            String toolChoice
    ) throws JsonProcessingException {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", model);
        body.put("messages", messages);
        body.put("tools", toolDefinitions());
        body.put("thinking", Map.of("type", thinkingEnabled ? "enabled" : "disabled"));
        if (!thinkingEnabled) {
            body.put("tool_choice", toolChoice);
            body.put("temperature", 0.2);
        }
        body.put("stream", false);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setBearerAuth(apiKey);

        ResponseEntity<String> response = restTemplate.postForEntity(
                baseUrl + "/chat/completions",
                new HttpEntity<>(body, headers),
                String.class
        );
        JsonNode root = objectMapper.readTree(response.getBody());
        JsonNode choices = root.path("choices");
        if (!choices.isArray() || choices.size() == 0) {
            throw new IllegalArgumentException("DeepSeek response contains no choices");
        }
        return choices.get(0).path("message");
    }

    private ToolExecution executeToolCall(JsonNode toolCall, AgentState state) throws JsonProcessingException {
        String toolCallId = textValue(toolCall, "id", "tool-call");
        JsonNode function = toolCall.path("function");
        String toolName = textValue(function, "name", "");
        JsonNode arguments = parseArguments(textValue(function, "arguments", "{}"));

        String content = switch (toolName) {
            case NORMALIZE_BUDGET_TOOL -> executeNormalizeBudget(arguments, state);
            case NORMALIZE_INTERESTS_TOOL -> executeNormalizeInterests(arguments, state);
            case ESTIMATE_BUDGET_TOOL -> executeEstimateBudget(arguments, state);
            case BUILD_ITINERARY_TOOL -> executeBuildItinerary(arguments, state);
            default -> writeJson(Map.of("error", "Unknown MCP tool: " + toolName));
        };
        return new ToolExecution(toolCallId, content);
    }

    private String executeNormalizeBudget(JsonNode arguments, AgentState state) throws JsonProcessingException {
        String rawBudgetLevel = textValue(arguments, "budgetLevel", state.rawBudgetLevel());
        state.budgetLevel = normalizeBudgetLevel(rawBudgetLevel);
        return writeJson(Map.of("budgetLevel", state.budgetLevel));
    }

    private String executeNormalizeInterests(JsonNode arguments, AgentState state) throws JsonProcessingException {
        List<String> requestedInterests = stringList(arguments.path("interests"), state.rawInterests());
        String destinationTags = textValue(arguments, "destinationTags", state.destination().getTags());
        state.interests = normalizeInterests(requestedInterests, destinationTags);
        return writeJson(Map.of("interests", state.interests));
    }

    private String executeEstimateBudget(JsonNode arguments, AgentState state) throws JsonProcessingException {
        String normalizedBudget = textValue(arguments, "budgetLevel", state.budgetLevel);
        if (normalizedBudget == null || normalizedBudget.isBlank()) {
            normalizedBudget = normalizeBudgetLevel(state.rawBudgetLevel());
        }
        state.budgetLevel = normalizeBudgetLevel(normalizedBudget);
        state.estimatedBudget = estimateBudget(
                state.destination(),
                intValue(arguments, "days", state.days()),
                state.budgetLevel
        );
        return writeJson(Map.of("estimatedBudget", state.estimatedBudget));
    }

    private String executeBuildItinerary(JsonNode arguments, AgentState state) throws JsonProcessingException {
        if (state.interests == null || state.interests.isEmpty()) {
            state.interests = normalizeInterests(
                    stringList(arguments.path("interests"), state.rawInterests()),
                    state.destination().getTags()
            );
        }
        state.itinerary = buildItinerary(state.destination(), state.days(), state.interests);
        return writeJson(Map.of("itinerary", state.itinerary));
    }

    private TravelPlanAgentResult parseFinalResult(String content, AgentState state) {
        try {
            JsonNode json = objectMapper.readTree(extractJsonObject(content));
            String budgetLevel = textValue(json, "budgetLevel", state.budgetLevel);
            if (budgetLevel != null && !budgetLevel.isBlank()) {
                state.budgetLevel = normalizeBudgetLevel(budgetLevel);
            }

            List<String> interests = stringList(json.path("interests"), state.interests);
            if (interests != null && !interests.isEmpty()) {
                state.interests = interests;
            }

            BigDecimal estimatedBudget = decimalValue(json, "estimatedBudget", state.estimatedBudget);
            if (estimatedBudget != null) {
                state.estimatedBudget = estimatedBudget.setScale(2, RoundingMode.HALF_UP);
            }

            List<ItineraryDayResponse> itinerary = itineraryValue(json.path("itinerary"), state.days());
            if (itinerary != null) {
                state.itinerary = itinerary;
            }
        } catch (RuntimeException | JsonProcessingException ex) {
            log.warn("Failed to parse DeepSeek final answer, falling back to tool results", ex);
        }

        fillMissingWithLocalTools(state);
        return state.toResult();
    }

    private void fillMissingWithLocalTools(AgentState state) {
        if (state.budgetLevel == null || state.budgetLevel.isBlank()) {
            state.budgetLevel = normalizeBudgetLevel(state.rawBudgetLevel());
        }
        if (state.interests == null || state.interests.isEmpty()) {
            state.interests = normalizeInterests(state.rawInterests(), state.destination().getTags());
        }
        if (state.estimatedBudget == null) {
            state.estimatedBudget = estimateBudget(state.destination(), state.days(), state.budgetLevel);
        }
        if (state.itinerary == null || state.itinerary.isEmpty()) {
            state.itinerary = buildItinerary(state.destination(), state.days(), state.interests);
        }
    }

    private String buildUserPrompt(AgentState state) throws JsonProcessingException {
        Map<String, Object> destination = new LinkedHashMap<>();
        destination.put("cityCode", state.destination().getCityCode());
        destination.put("cityName", state.destination().getCityName());
        destination.put("country", state.destination().getCountry());
        destination.put("bestSeason", state.destination().getBestSeason());
        destination.put("tags", splitTags(state.destination().getTags()));
        destination.put("baseDailyBudget", state.destination().getBaseDailyBudget());

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("task", "create_travel_plan");
        payload.put("destination", destination);
        payload.put("days", state.days());
        payload.put("budgetLevel", state.rawBudgetLevel());
        payload.put("interests", state.rawInterests());
        return writeJson(payload);
    }

    private List<Map<String, Object>> toolDefinitions() {
        return List.of(
                normalizeBudgetTool(),
                normalizeInterestsTool(),
                estimateBudgetTool(),
                buildItineraryTool()
        );
    }

    private Map<String, Object> normalizeBudgetTool() {
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("budgetLevel", Map.of(
                "type", "string",
                "description", "Raw user budget level, for example budget, standard, luxury, or uppercase values."
        ));
        return functionTool(
                NORMALIZE_BUDGET_TOOL,
                "Normalize the user's budget level to BUDGET, STANDARD, or LUXURY.",
                objectSchema(properties, List.of("budgetLevel"))
        );
    }

    private Map<String, Object> normalizeInterestsTool() {
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("interests", arrayOfStrings("Raw user interests. Pass an empty array when the user supplied none."));
        properties.put("destinationTags", Map.of(
                "type", "string",
                "description", "Comma-separated tags stored on the destination."
        ));
        return functionTool(
                NORMALIZE_INTERESTS_TOOL,
                "Clean user interests and fall back to destination tags when needed.",
                objectSchema(properties, List.of("interests", "destinationTags"))
        );
    }

    private Map<String, Object> estimateBudgetTool() {
        Map<String, Object> budgetLevelSchema = new LinkedHashMap<>();
        budgetLevelSchema.put("type", "string");
        budgetLevelSchema.put("enum", List.of("BUDGET", "STANDARD", "LUXURY"));
        budgetLevelSchema.put("description", "Normalized budget level.");

        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("baseDailyBudget", Map.of(
                "type", "number",
                "description", "Destination base daily budget from the database."
        ));
        properties.put("days", Map.of(
                "type", "integer",
                "description", "Trip duration in days."
        ));
        properties.put("budgetLevel", budgetLevelSchema);
        return functionTool(
                ESTIMATE_BUDGET_TOOL,
                "Estimate total travel budget using the destination base budget and normalized budget level.",
                objectSchema(properties, List.of("baseDailyBudget", "days", "budgetLevel"))
        );
    }

    private Map<String, Object> buildItineraryTool() {
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("cityName", Map.of("type", "string", "description", "Destination city name."));
        properties.put("country", Map.of("type", "string", "description", "Destination country."));
        properties.put("bestSeason", Map.of("type", "string", "description", "Destination best season."));
        properties.put("destinationTags", arrayOfStrings("Destination tags from the database."));
        properties.put("days", Map.of("type", "integer", "description", "Trip duration in days."));
        properties.put("interests", arrayOfStrings("Normalized interests to weave into the itinerary."));
        return functionTool(
                BUILD_ITINERARY_TOOL,
                "Build a day-by-day itinerary for the destination using normalized interests.",
                objectSchema(properties, List.of("cityName", "country", "bestSeason", "destinationTags", "days", "interests"))
        );
    }

    private Map<String, Object> functionTool(String name, String description, Map<String, Object> parameters) {
        Map<String, Object> function = new LinkedHashMap<>();
        function.put("name", name);
        function.put("description", description);
        function.put("parameters", parameters);

        Map<String, Object> tool = new LinkedHashMap<>();
        tool.put("type", "function");
        tool.put("function", function);
        return tool;
    }

    private Map<String, Object> objectSchema(Map<String, Object> properties, List<String> required) {
        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("type", "object");
        schema.put("properties", properties);
        schema.put("required", required);
        schema.put("additionalProperties", false);
        return schema;
    }

    private Map<String, Object> arrayOfStrings(String description) {
        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("type", "array");
        schema.put("description", description);
        schema.put("items", Map.of("type", "string"));
        return schema;
    }

    private List<ItineraryDayResponse> buildItinerary(Destination destination, int days, List<String> interests) {
        List<String> destinationTags = splitTags(destination.getTags());
        List<ItineraryDayResponse> itinerary = new ArrayList<>();
        for (int day = 1; day <= days; day++) {
            String interest = interests.get((day - 1) % interests.size());
            String cityTag = destinationTags.get((day - 1) % destinationTags.size());
            List<String> activities = List.of(
                    "Morning: explore " + destination.getCityName() + " through " + cityTag,
                    "Afternoon: personalized " + interest + " route",
                    "Evening: local food and relaxed city walk"
            );
            itinerary.add(new ItineraryDayResponse(day, "Day " + day + " - " + interest, activities));
        }
        return itinerary;
    }

    private BigDecimal estimateBudget(Destination destination, int days, String budgetLevel) {
        BigDecimal multiplier = switch (budgetLevel) {
            case "BUDGET" -> new BigDecimal("0.75");
            case "LUXURY" -> new BigDecimal("1.80");
            default -> BigDecimal.ONE;
        };
        return destination.getBaseDailyBudget()
                .multiply(BigDecimal.valueOf(days))
                .multiply(multiplier)
                .setScale(2, RoundingMode.HALF_UP);
    }

    private String normalizeBudgetLevel(String budgetLevel) {
        String normalized = budgetLevel == null ? "" : budgetLevel.trim().toUpperCase(Locale.ROOT);
        if (!List.of("BUDGET", "STANDARD", "LUXURY").contains(normalized)) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "budgetLevel must be BUDGET, STANDARD, or LUXURY");
        }
        return normalized;
    }

    private List<String> normalizeInterests(List<String> interests, String destinationTags) {
        if (interests != null && !interests.isEmpty()) {
            List<String> cleaned = interests.stream()
                    .map(String::trim)
                    .filter(interest -> !interest.isBlank())
                    .collect(Collectors.toList());
            if (!cleaned.isEmpty()) {
                return cleaned;
            }
        }
        return splitTags(destinationTags);
    }

    private List<String> splitTags(String destinationTags) {
        List<String> tags = Arrays.stream((destinationTags == null ? "" : destinationTags).split(","))
                .map(String::trim)
                .filter(tag -> !tag.isBlank())
                .collect(Collectors.toList());
        if (tags.isEmpty()) {
            return List.of("citywalk");
        }
        return tags;
    }

    private Map<String, Object> message(String role, String content) {
        Map<String, Object> message = new LinkedHashMap<>();
        message.put("role", role);
        message.put("content", content);
        return message;
    }

    private Map<String, Object> toAssistantMessage(JsonNode assistant) {
        Map<String, Object> message = new LinkedHashMap<>();
        message.put("role", "assistant");
        if (assistant.has("content") && !assistant.path("content").isNull()) {
            message.put("content", assistant.path("content").asText());
        } else {
            message.put("content", "");
        }
        if (assistant.has("reasoning_content") && !assistant.path("reasoning_content").isNull()) {
            message.put("reasoning_content", assistant.path("reasoning_content").asText());
        }
        JsonNode toolCalls = assistant.path("tool_calls");
        if (toolCalls.isArray() && toolCalls.size() > 0) {
            message.put("tool_calls", objectMapper.convertValue(toolCalls, new TypeReference<List<Map<String, Object>>>() {
            }));
        }
        return message;
    }

    private Map<String, Object> toolMessage(String toolCallId, String content) {
        Map<String, Object> message = new LinkedHashMap<>();
        message.put("role", "tool");
        message.put("tool_call_id", toolCallId);
        message.put("content", content);
        return message;
    }

    private JsonNode parseArguments(String arguments) throws JsonProcessingException {
        if (arguments == null || arguments.isBlank()) {
            return objectMapper.createObjectNode();
        }
        return objectMapper.readTree(arguments);
    }

    private String textValue(JsonNode node, String fieldName, String fallback) {
        if (node == null || node.path(fieldName).isMissingNode() || node.path(fieldName).isNull()) {
            return fallback;
        }
        return node.path(fieldName).asText(fallback);
    }

    private int intValue(JsonNode node, String fieldName, int fallback) {
        if (node == null || node.path(fieldName).isMissingNode() || node.path(fieldName).isNull()) {
            return fallback;
        }
        return node.path(fieldName).asInt(fallback);
    }

    private BigDecimal decimalValue(JsonNode node, String fieldName, BigDecimal fallback) {
        if (node == null || node.path(fieldName).isMissingNode() || node.path(fieldName).isNull()) {
            return fallback;
        }
        String rawValue = node.path(fieldName).asText();
        if (rawValue == null || rawValue.isBlank()) {
            return fallback;
        }
        return new BigDecimal(rawValue);
    }

    private List<String> stringList(JsonNode node, List<String> fallback) {
        if (node == null || !node.isArray()) {
            return fallback;
        }
        List<String> values = new ArrayList<>();
        for (JsonNode item : node) {
            String value = item.asText("");
            if (!value.isBlank()) {
                values.add(value);
            }
        }
        return values;
    }

    private List<ItineraryDayResponse> itineraryValue(JsonNode node, int days) {
        if (node == null || !node.isArray() || node.size() != days) {
            return null;
        }
        try {
            List<ItineraryDayResponse> itinerary = objectMapper.convertValue(
                    node,
                    new TypeReference<List<ItineraryDayResponse>>() {
                    }
            );
            boolean valid = itinerary.stream().allMatch(day ->
                    day.day() != null
                            && day.theme() != null
                            && !day.theme().isBlank()
                            && day.activities() != null
                            && !day.activities().isEmpty()
            );
            return valid ? itinerary : null;
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private String extractJsonObject(String content) {
        int start = content.indexOf('{');
        int end = content.lastIndexOf('}');
        if (start < 0 || end <= start) {
            throw new IllegalArgumentException("No JSON object found in DeepSeek final answer");
        }
        return content.substring(start, end + 1);
    }

    private String writeJson(Object value) throws JsonProcessingException {
        return objectMapper.writeValueAsString(value);
    }

    private String trimTrailingSlash(String value) {
        if (value == null || value.isBlank()) {
            return "https://api.deepseek.com";
        }
        String trimmed = value.trim();
        while (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        return trimmed;
    }

    private String summarizeDeepSeekError(String responseBody) {
        if (responseBody == null || responseBody.isBlank()) {
            return "empty response body";
        }
        try {
            JsonNode body = objectMapper.readTree(responseBody);
            String message = body.path("error").path("message").asText("");
            if (!message.isBlank()) {
                return message;
            }
        } catch (JsonProcessingException ignored) {
        }
        return responseBody.length() > 200 ? responseBody.substring(0, 200) : responseBody;
    }

    private record ToolExecution(String toolCallId, String content) {
    }

    private static class AgentState {
        private final Destination destination;
        private final int days;
        private final String rawBudgetLevel;
        private final List<String> rawInterests;
        private String budgetLevel;
        private List<String> interests;
        private BigDecimal estimatedBudget;
        private List<ItineraryDayResponse> itinerary;

        private AgentState(Destination destination, int days, String rawBudgetLevel, List<String> rawInterests) {
            this.destination = destination;
            this.days = days;
            this.rawBudgetLevel = rawBudgetLevel;
            this.rawInterests = rawInterests == null ? List.of() : List.copyOf(rawInterests);
        }

        private Destination destination() {
            return destination;
        }

        private int days() {
            return days;
        }

        private String rawBudgetLevel() {
            return rawBudgetLevel;
        }

        private List<String> rawInterests() {
            return rawInterests;
        }

        private boolean isComplete() {
            return budgetLevel != null
                    && interests != null
                    && !interests.isEmpty()
                    && estimatedBudget != null
                    && itinerary != null
                    && !itinerary.isEmpty();
        }

        private TravelPlanAgentResult toResult() {
            return new TravelPlanAgentResult(budgetLevel, interests, estimatedBudget, itinerary);
        }
    }
}
