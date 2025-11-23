

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public class Request {
    private final String path;
    private final Map<String, String> queryParams;

    public Request(String requestLine) {
        String[] parts = requestLine.split(" ", 3);
        if (parts.length < 2) {
            throw new IllegalArgumentException("Invalid request line");
        }

        String fullPath = parts[1];
        String[] pathAndQuery = fullPath.split("\\?", 2);

        this.path = pathAndQuery[0];
        this.queryParams = new HashMap<>();

        if (pathAndQuery.length == 2) {
            parseQueryParams(pathAndQuery[1]);
        }
    }

    private void parseQueryParams(String query) {
        if (query == null || query.isEmpty()) return;

        Arrays.stream(query.split("&"))
                .filter(pair -> !pair.isEmpty())
                .forEach(pair -> {
                    String[] keyValue = pair.split("=", 2);
                    String key = decode(keyValue[0]);
                    String value = keyValue.length > 1 ? decode(keyValue[1]) : "";
                    queryParams.put(key, value);
                });
    }


    private static final Pattern HEX_PATTERN = Pattern.compile("%([0-9A-Fa-f]{2})");

    private String decode(String s) {
        if (s == null) return null;

        String decoded = s.replace('+', ' ');

        Matcher matcher = HEX_PATTERN.matcher(decoded);
        StringBuffer result = new StringBuffer();

        while (matcher.find()) {
            String hex = matcher.group(1);
            try {
                char ch = (char) Integer.parseInt(hex, 16);
                matcher.appendReplacement(result, String.valueOf(ch));
            } catch (NumberFormatException e) {

                matcher.appendReplacement(result, "%" + hex);
            }
        }
        matcher.appendTail(result);
        return result.toString();
    }

    public String getPath() {
        return path;
    }

    public Map<String, String> getQueryParams() {
        return new HashMap<>(queryParams); // defensive copy
    }

    public String getQueryParam(String name) {
        return queryParams.get(name);
    }
}