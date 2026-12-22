package com.parasoft.findings.utils.common.variables;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

public class EnvironmentVariablesResolverTest {
    @Test
    public void testResolve() {
        Map<String, String> environmentVariables = new HashMap<>();
        environmentVariables.put("PARASOFT_DIR", "Parasoft $5 50% installation");
        environmentVariables.put("DOCS_DIR", "docs");

        assertEquals("Parasoft $5 50% installation/rules/docs/",
                EnvironmentVariablesResolver.resolve(
                        "${env_var:PARASOFT_DIR}/rules/${env_var:DOCS_DIR}/", environmentVariables));
    }

    @Test
    public void testResolve_undefinedVariable() {
        Map<String, String> environmentVariables = new HashMap<>();

        assertNull(EnvironmentVariablesResolver.resolve("${env_var:PARASOFT_DIR}/rules/", environmentVariables));
    }

    @Test
    public void testResolve_withoutExpression() {
        Map<String, String> environmentVariables = new HashMap<>();

        assertEquals("rules/docs/", EnvironmentVariablesResolver.resolve("rules/docs/", environmentVariables));
    }

    @Test
    public void testResolve_nullEnvironment() {
        assertEquals("${env_var:PARASOFT_DIR}",
                EnvironmentVariablesResolver.resolve("${env_var:PARASOFT_DIR}", null));
    }
}
