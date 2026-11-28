package com.garagedesk.support;

import org.junit.jupiter.api.extension.ConditionEvaluationResult;
import org.junit.jupiter.api.extension.ExecutionCondition;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.testcontainers.DockerClientFactory;

/**
 * Skips Testcontainers-based tests on a developer machine without a running Docker daemon, so
 * {@code ./mvnw verify} still runs every unit test there. On CI ({@code CI=true}, set by GitHub
 * Actions) the tests are never skipped: a missing Docker must fail the build, not hide the tests.
 */
public class DockerAvailableCondition implements ExecutionCondition {

    @Override
    public ConditionEvaluationResult evaluateExecutionCondition(ExtensionContext context) {
        if ("true".equalsIgnoreCase(System.getenv("CI"))) {
            return ConditionEvaluationResult.enabled("CI run: integration tests are mandatory");
        }
        if (DockerClientFactory.instance().isDockerAvailable()) {
            return ConditionEvaluationResult.enabled("Docker is available");
        }
        return ConditionEvaluationResult.disabled(
                "Docker is not available: skipping Testcontainers integration tests (they run in CI)");
    }
}
