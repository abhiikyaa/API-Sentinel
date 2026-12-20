package com.apisentinel.api_sentinel.monitoring;

import com.apisentinel.api_sentinel.exception.BadRequestException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ExpectedStatusPolicyTest {

    @Test
    void matchesRangesAndLists() {
        ExpectedStatusPolicy policy = ExpectedStatusPolicy.parse("200-204, 304");
        assertThat(policy.matches(200)).isTrue();
        assertThat(policy.matches(204)).isTrue();
        assertThat(policy.matches(304)).isTrue();
        assertThat(policy.matches(205)).isFalse();
        assertThat(policy.matches(500)).isFalse();
    }

    @Test
    void defaultsTo2xxWhenBlank() {
        ExpectedStatusPolicy policy = ExpectedStatusPolicy.parse("  ");
        assertThat(policy.matches(200)).isTrue();
        assertThat(policy.matches(299)).isTrue();
        assertThat(policy.matches(300)).isFalse();
    }

    @Test
    void rejectsMalformedExpressions() {
        assertThatThrownBy(() -> ExpectedStatusPolicy.parse("300-200")).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> ExpectedStatusPolicy.parse("99")).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> ExpectedStatusPolicy.parse("abc")).isInstanceOf(BadRequestException.class);
    }
}
