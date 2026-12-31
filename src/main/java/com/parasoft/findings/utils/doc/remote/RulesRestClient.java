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

package com.parasoft.findings.utils.doc.remote;

import com.parasoft.findings.utils.common.IStringConstants;
import com.parasoft.findings.utils.common.util.StringUtil;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.Arrays;
import java.util.Locale;
import java.util.Properties;


/**
 * Client for DTP rules service.
 */
public final class RulesRestClient
        extends RestClient {
    public static final String DTP_URL = "dtp.url";
    private final URI dtpUri;


    /**
     * Private constructor.
     *
     * @param dtpUri the DTP base URI, ending in a slash
     */
    private RulesRestClient(URI dtpUri) {
        super(dtpUri.resolve("grs/api/v1.6/rules")); //$NON-NLS-1$
        this.dtpUri = dtpUri;
    }

    /**
     * @return rest client
     * @exception DtpUrlException null or empty dtp.url value is specified.
     * @exception NotSupportedDtpVersionException if DTP version is not supported
     * @exception DtpException if DTP doc service is not available
     */
    public static RulesRestClient create(Properties settings) throws DtpException {
        String dtpUrl = settings.getProperty(DTP_URL);
        if (dtpUrl == null || dtpUrl.trim().length() == 0) {
            throw new DtpUrlException("Null or empty dtp.url value is specified."); //$NON-NLS-1$
        }
        dtpUrl = dtpUrl.trim();
        dtpUrl = dtpUrl.endsWith("/") ? dtpUrl : dtpUrl + "/";
        RulesRestClient client = new RulesRestClient(URI.create(dtpUrl));
        client.validateDtpDocService();
        return client;
    }

    /**
     * @exception NotSupportedDtpVersionException if DTP version is not supported
     * @exception DtpException if DTP doc service is not available
     * */
    private void validateDtpDocService() throws DtpException {
        URIBuilder builder = getEndpointBuilder(DOC_PATH);
        // Try to get rule info with a not existing ruleId and analyzerId pair, the expected response is 404 if DTP doc service is available
        String ruleId = "requestToCheckDTPServerAvailable"; //$NON-NLS-1$
        builder.addParameter("rule", ruleId); //$NON-NLS-1$ //$NON-NLS-2$
        builder.addParameter("analyzerId", "notExistingAnalyzerId"); //$NON-NLS-1$ //$NON-NLS-2$

        try {
            URI uri = builder.build();
            getString(uri);
        } catch (ResponseWithContentException e) {
            int statusCode = e.getCode();
            if ((statusCode == NOT_AUTHORIZED_1) || (statusCode == NOT_AUTHORIZED_2)) {
                throw new NotSupportedDtpVersionException(e);
            }
            if (statusCode == RULE_NOT_FOUND_2) {
                ResponseContent content = e.getResponseContent();
                String contentString = content.toString();
                if (!ResponseContent.NO_CONTENT.equals(content)
                        && contentString.contains("\"status\":404") //$NON-NLS-1$
                        && contentString.contains("\"message\"") //$NON-NLS-1$
                        && contentString.contains(ruleId)
                        && contentString.contains("\"moreInfoUrl\"") //$NON-NLS-1$
                ) {
                    return;  // DTP doc service available
                }
            }
            throw new DtpException(e);
        } catch (Exception e) { // parasoft-suppress OWASP2021.A5.NCE "This is intentionally designed to wrap exceptions with customized exception: DtpException."
            Logger.getLogger().warn("Failed to validate DTP doc service: " + e.getMessage()); //$NON-NLS-1$
            throw new DtpException(e);
        }
    }

    /**
     * @param sRuleId
     * @param sAnalyzerId
     * @return info for any available version, null if exception happens
     */
    public synchronized RuleInfo getRuleInfo(String sRuleId, String sAnalyzerId) {
        return getRuleInfo(sRuleId, sAnalyzerId, null);
    }

    /**
     * @param sRuleId
     * @param sAnalyzerId
     * @param sAnalyzerVersion
     * @return info about given url, null if exception happens
     */
    public synchronized RuleInfo getRuleInfo(String sRuleId, String sAnalyzerId, String sAnalyzerVersion) {
        URIBuilder builder = getEndpointBuilder(DOC_PATH);
        builder.addParameter(RULE_ATTR, sRuleId);
        builder.addParameter(ANALYZER_ID_ATTR, sAnalyzerId);
        if (sAnalyzerVersion != null) {
            builder.addParameter(ANALYZER_VERSION_ATTR, sAnalyzerVersion);
        }
        try {
            Logger.getLogger().info("Loading info for rule " + sRuleId + " from DTP..."); //$NON-NLS-1$ //$NON-NLS-2$
            URI uri = builder.build();
            String text = getString(uri);
            JacksonObjectImpl result = new JacksonObjectImpl(text);
            return new RuleInfo(result.getString(RULE_ID_ATTR), result.getString(ANALYZER_ID_ATTR), result.getString(ANALYZER_VERSION_ATTR),
                    result.getString(DOCS_URL_ATTR));
        } catch (Exception e) { // parasoft-suppress OWASP2021.A5.NCE "This is intentionally designed to ensure exceptions during rule information fetching don't cause the process to fail."
            Logger.getLogger().warn("Failed to load rule info from DTP: " + e.getMessage()); //$NON-NLS-1$
            return null;
        }
    }

    /**
     * @param docUrl the value should be get from {@link #getRuleInfo(String, String)}
     * @return content of given url, empty String if exception happens
     */
    public synchronized String getRuleContent(String docUrl) {
        return downloadRuleContent(docUrl, null);
    }

    /** Downloads rule documentation and checks that it contains the ID requested by the caller. */
    public synchronized String getRuleContent(String docUrl, String ruleId) {
        if (StringUtil.isEmptyTrimmed(ruleId)) {
            return IStringConstants.EMPTY;
        }
        return downloadRuleContent(docUrl, ruleId);
    }

    private String downloadRuleContent(String docUrl, String ruleId) {
        if (docUrl == null) {
            return IStringConstants.EMPTY;
        }
        try {
            String contents = getStringWithValidatedRedirects(new URI(docUrl), target -> validateDownloadUri(dtpUri, target));
            if (ruleId == null || contents.contains(ruleId)) {
                return contents;
            }
            Logger.getLogger().warn("DTP rule documentation does not contain the requested rule ID: " + ruleId); //$NON-NLS-1$
        } catch (URISyntaxException e) {
            Logger.getLogger().warn("DTP returned an invalid rule documentation URL."); //$NON-NLS-1$
        } catch (IOException | RuntimeException e) { // parasoft-suppress OWASP2021.A5.NCE "Rule documentation is optional. Download failures are logged and treated as unavailable documentation."
            Logger.getLogger().warn("Failed to load rule documentation from DTP: " + e.getMessage()); //$NON-NLS-1$
        }
        return IStringConstants.EMPTY;
    }

    static void validateDownloadUri(URI base, URI target) {
        String scheme = target.getScheme();
        if ((!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme)) //$NON-NLS-1$ //$NON-NLS-2$
                || !scheme.equalsIgnoreCase(base.getScheme())) {
            throw new IllegalArgumentException("The documentation URL must use the same HTTP or HTTPS scheme as the configured DTP URL"); //$NON-NLS-1$
        }
        if (target.getHost() == null || !target.getHost().equalsIgnoreCase(base.getHost())) {
            throw new IllegalArgumentException("The documentation URL hostname does not match the configured DTP hostname"); //$NON-NLS-1$
        }
        if (target.getUserInfo() != null) {
            throw new IllegalArgumentException("The documentation URL contains user information"); //$NON-NLS-1$
        }
        if (effectivePort(target) != effectivePort(base)) {
            throw new IllegalArgumentException("The documentation URL port does not match the configured DTP port"); //$NON-NLS-1$
        }

        String directory = base.resolve("grs/dtp/rulesdoc/").normalize().getPath(); //$NON-NLS-1$
        String path = target.getPath();
        // Keep the path comparison unambiguous when the HTTP client or server normalizes it.
        if (!path.startsWith(directory) || path.length() == directory.length()
                || path.indexOf('\\') >= 0 || path.indexOf(';') >= 0 || path.indexOf('%') >= 0
                || target.getRawPath().toLowerCase(Locale.ROOT).contains("%2f") //$NON-NLS-1$
                || Arrays.stream(path.split("/")).anyMatch(part -> part.equals(".") || part.equals(".."))) { //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            throw new IllegalArgumentException("The documentation URL path is invalid or outside the configured DTP documentation directory"); //$NON-NLS-1$
        }
    }

    private static int effectivePort(URI uri) {
        if (uri.getPort() >= 0) {
            return uri.getPort();
        }
        // DTP may omit the default port even when dtp.url includes it explicitly.
        return "https".equalsIgnoreCase(uri.getScheme()) ? 443 : 80; //$NON-NLS-1$
    }

    public static class RuleInfo {
        public final String _sId;
        public final String _sAnalyzerId;
        public final String _sAnalyzerVersion;
        public final String _sDocUrl;

        public RuleInfo(String sId, String sAnalyzerId, String sAnalyzerVersion, String sDocUrl) {
            _sId = sId;
            _sAnalyzerId = sAnalyzerId;
            _sAnalyzerVersion = sAnalyzerVersion;
            _sDocUrl = sDocUrl;
        }
    }

    private static final String DOC_PATH = "doc"; //$NON-NLS-1$

    private static final int RULE_NOT_FOUND_2 = 404;

    private static final int NOT_AUTHORIZED_1 = 401;

    private static final int NOT_AUTHORIZED_2 = 403;

    private static final String RULE_ATTR = "rule"; //$NON-NLS-1$

    private static final String RULE_ID_ATTR = "ruleId"; //$NON-NLS-1$

    private static final String ANALYZER_ID_ATTR = "analyzerId"; //$NON-NLS-1$

    private static final String ANALYZER_VERSION_ATTR = "analyzerVersion"; //$NON-NLS-1$

    private static final String DOCS_URL_ATTR = "docsUrl"; //$NON-NLS-1$
}
