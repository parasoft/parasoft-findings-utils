/*
 * Copyright 2023 Parasoft Corporation
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.parasoft.findings.utils.common.variables;

import java.util.Map;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class EnvironmentVariablesResolver {
    private static final Pattern ENVIRONMENT_VARIABLE_PATTERN = Pattern.compile("\\$\\{env_var:([^}]+)}");

    private EnvironmentVariablesResolver() {
    }

    /**
     * Replaces environment variable references, leaving unresolved references unchanged.
     * Values in {@code overriddenVariables} take precedence over the system environment.
     */
    public static String resolve(String expression, Map<String, String> overriddenVariables) {
        if (expression == null) {
            return expression;
        }

        Matcher matcher = ENVIRONMENT_VARIABLE_PATTERN.matcher(expression);
        StringBuffer resolvedExpression = new StringBuffer();
        while (matcher.find()) {
            String variableName = matcher.group(1);
            String value = overriddenVariables == null ? null : overriddenVariables.get(variableName);
            if (value == null) {
                value = System.getenv(variableName);
            }
            if (value == null) {
                value = matcher.group();
            }
            matcher.appendReplacement(resolvedExpression, Matcher.quoteReplacement(value));
        }
        matcher.appendTail(resolvedExpression);
        return resolvedExpression.toString();
    }

    public static Properties resolve(Properties rawProperties, Map<String, String> overriddenVariables) {
        Properties resolvedProperties = new Properties();
        if (rawProperties == null) {
            return resolvedProperties;
        }
        resolvedProperties.putAll(rawProperties);
        for (String propertyName : rawProperties.stringPropertyNames()) {
            String rawValue = rawProperties.getProperty(propertyName);
            resolvedProperties.setProperty(propertyName, resolve(rawValue, overriddenVariables));
        }
        return resolvedProperties;
    }
}
