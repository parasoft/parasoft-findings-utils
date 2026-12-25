package com.parasoft.findings.utils.common.variables;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.HashMap;
import java.util.Map;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class EnvironmentVariablesResolverTest {
    private static final String UNDEFINED_REFERENCE = "${env_var:PARASOFT_DIR_UNDEFINED_FOR_TEST}";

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
        String expression = UNDEFINED_REFERENCE + "\\rules";

        assertEquals(expression, EnvironmentVariablesResolver.resolve(expression, new HashMap<>()));
    }

    @Test
    public void testResolve_definedAndUndefinedVariables() {
        Map<String, String> environmentVariables = new HashMap<>();
        environmentVariables.put("ROOT", "C:\\system");

        assertEquals("C:\\system\\" + UNDEFINED_REFERENCE,
                EnvironmentVariablesResolver.resolve("${env_var:ROOT}\\" + UNDEFINED_REFERENCE, environmentVariables));
        assertEquals(UNDEFINED_REFERENCE + "\\C:\\system",
                EnvironmentVariablesResolver.resolve(UNDEFINED_REFERENCE + "\\${env_var:ROOT}", environmentVariables));
    }

    @Test
    public void testResolve_withoutExpression() {
        Map<String, String> environmentVariables = new HashMap<>();

        assertEquals("rules/docs/", EnvironmentVariablesResolver.resolve("rules/docs/", environmentVariables));
    }

    @ParameterizedTest
    @ValueSource(strings = {"${ROOT}", "${ENV_VAR:ROOT}", "${env_var:}", "${env_var:ROOT"})
    public void testResolve_ignoresNonMatchingReferences(String reference) {
        Map<String, String> environmentVariables = new HashMap<>();
        environmentVariables.put("ROOT", "C:\\system");
        environmentVariables.put("", "empty-name-value");

        assertEquals(reference, EnvironmentVariablesResolver.resolve(reference, environmentVariables));
        assertEquals("C:\\system\\" + reference,
                EnvironmentVariablesResolver.resolve("${env_var:ROOT}\\" + reference, environmentVariables));
    }

    @Test
    public void testResolve_nullEnvironment() {
        String path = System.getenv("PATH");
        assertEquals(path == null ? "${env_var:PATH}" : path,
                EnvironmentVariablesResolver.resolve("${env_var:PATH}", null));
        assertEquals(UNDEFINED_REFERENCE, EnvironmentVariablesResolver.resolve(UNDEFINED_REFERENCE, null));
    }

    @Test
    public void testResolve_propertiesAndOverriddenVariables() {
        Properties rawProperties = new Properties();
        rawProperties.setProperty("report.rules", "file:///${env_var:PARASOFT_DIR}/rules/docs/");
        rawProperties.setProperty("dtp.url", "https://${env_var:DTP_HOST}/dtp");
        Map<String, String> overriddenVariables = new HashMap<>();
        overriddenVariables.put("PARASOFT_DIR", "C:/parasoft1");
        overriddenVariables.put("DTP_HOST", "jenkins-host");

        Properties resolvedProperties = EnvironmentVariablesResolver.resolve(rawProperties, overriddenVariables);

        assertEquals("file:///C:/parasoft1/rules/docs/", resolvedProperties.getProperty("report.rules"));
        assertEquals("https://jenkins-host/dtp", resolvedProperties.getProperty("dtp.url"));
    }

    @Test
    public void testResolve_propertiesKeepsUndefinedVariable() {
        Properties rawProperties = new Properties();
        String rawValue = "file:///" + UNDEFINED_REFERENCE + "/rules/docs/";
        rawProperties.setProperty("report.rules", rawValue);
        rawProperties.setProperty("mixed.rules", "${env_var:ROOT}\\" + UNDEFINED_REFERENCE);
        Map<String, String> overriddenVariables = new HashMap<>();
        overriddenVariables.put("ROOT", "C:\\system");

        Properties resolvedProperties = EnvironmentVariablesResolver.resolve(rawProperties, overriddenVariables);

        assertEquals(rawValue, resolvedProperties.getProperty("report.rules"));
        assertEquals("C:\\system\\" + UNDEFINED_REFERENCE, resolvedProperties.getProperty("mixed.rules"));
    }
}
