package com.apisentinel.api_sentinel.monitoring;

import com.apisentinel.api_sentinel.exception.BadRequestException;

import java.util.ArrayList;
import java.util.List;

/**
 * Parses and evaluates expected HTTP status code expressions such as "200", "200,204", or "200-299".
 */
public final class ExpectedStatusPolicy {

    private final List<Range> ranges;

    private ExpectedStatusPolicy(List<Range> ranges) {
        this.ranges = ranges;
    }

    public static ExpectedStatusPolicy parse(String expression) {
        if (expression == null || expression.isBlank()) {
            return new ExpectedStatusPolicy(List.of(new Range(200, 299)));
        }
        String[] parts = expression.split(",");
        List<Range> ranges = new ArrayList<>();
        for (String raw : parts) {
            String token = raw.trim();
            if (token.isEmpty()) {
                continue;
            }
            if (token.contains("-")) {
                String[] bounds = token.split("-", -1);
                if (bounds.length != 2) {
                    throw new BadRequestException("Invalid status code range: " + token);
                }
                int min = parseCode(bounds[0].trim());
                int max = parseCode(bounds[1].trim());
                if (min > max) {
                    throw new BadRequestException("Status code range min exceeds max: " + token);
                }
                ranges.add(new Range(min, max));
            } else {
                int code = parseCode(token);
                ranges.add(new Range(code, code));
            }
        }
        if (ranges.isEmpty()) {
            throw new BadRequestException("Expected status code policy cannot be empty");
        }
        return new ExpectedStatusPolicy(List.copyOf(ranges));
    }

    public boolean matches(int statusCode) {
        for (Range range : ranges) {
            if (statusCode >= range.min && statusCode <= range.max) {
                return true;
            }
        }
        return false;
    }

    private static int parseCode(String value) {
        try {
            int code = Integer.parseInt(value);
            if (code < 100 || code > 599) {
                throw new BadRequestException("HTTP status code must be between 100 and 599");
            }
            return code;
        } catch (NumberFormatException ex) {
            throw new BadRequestException("Invalid HTTP status code: " + value);
        }
    }

    private record Range(int min, int max) {
    }
}
