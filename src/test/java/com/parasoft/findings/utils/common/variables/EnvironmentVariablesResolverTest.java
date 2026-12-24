package com.parasoft.findings.utils.common.variables;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.Properties;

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
        assertEquals(System.getenv("PATH"),
                EnvironmentVariablesResolver.resolve("${env_var:PATH}", null));
        assertNull(EnvironmentVariablesResolver.resolve("${env_var:PARASOFT_DIR_UNDEFINED_FOR_TEST}", null));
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
    public void testResolve_propertiesRemovesUndefinedVariable() {
        Properties rawProperties = new Properties();
        rawProperties.setProperty("report.rules", "file:///${env_var:PARASOFT_DIR_UNDEFINED_FOR_TEST}/rules/docs/");

        Properties resolvedProperties = EnvironmentVariablesResolver.resolve(rawProperties, new HashMap<>());

        assertNull(resolvedProperties.getProperty("report.rules"));
    }
}
