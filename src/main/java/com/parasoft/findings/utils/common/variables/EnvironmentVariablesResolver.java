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
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Resolves Parasoft environment variable expressions such as
 * <code>${env_var:PARASOFT_DIR}</code>.
 *
 * <p>The expression format follows the environment variable resolver used by
 * the xtest common implementation. The environment is supplied by the caller
 * so that applications and CI plugins can control which environment is used.</p>
 */
public final class EnvironmentVariablesResolver {
    private static final Pattern ENVIRONMENT_VARIABLE_PATTERN = Pattern.compile("\\$\\{env_var:([^}]+)}");

    private EnvironmentVariablesResolver() {
    }

    /**
     * Resolves all environment variable expressions in the supplied text.
     *
     * @param expression text that may contain environment variable expressions
     * @param environmentVariables environment variable names and values
     * @return the resolved text, the original text when the environment map is null,
     *         or null when an expression refers to an undefined variable
     */
    public static String resolve(String expression, Map<String, String> environmentVariables) {
        if (expression == null || environmentVariables == null) {
            return expression;
        }

        Matcher matcher = ENVIRONMENT_VARIABLE_PATTERN.matcher(expression);
        StringBuffer resolvedExpression = new StringBuffer();
        while (matcher.find()) {
            String value = environmentVariables.get(matcher.group(1));
            if (value == null) {
                return null;
            }
            matcher.appendReplacement(resolvedExpression, Matcher.quoteReplacement(value));
        }
        matcher.appendTail(resolvedExpression);
        return resolvedExpression.toString();
    }
}
