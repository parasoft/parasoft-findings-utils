package com.parasoft.findings.utils.doc.remote;

import com.parasoft.findings.utils.doc.RuleDocumentationProvider;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Properties;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DtpRuleDownloadTest {
    private static final String RULE = "APSC_DV.000160.SRD";
    private static final String ANALYZER = "analyzer";
    private static final String DOC_DIR = "/testing/grs/dtp/rulesdoc/";
    private static final String HTML = "<html><body>Documentation for " + RULE + "</body></html>";

    private HttpServer server;
    private Properties settings;
    private String downloadLocation;

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        String origin = "http://127.0.0.1:" + server.getAddress().getPort();
        settings = new Properties();
        settings.setProperty("dtp.url", origin + "/testing");
        downloadLocation = origin + DOC_DIR + "rule.html";
        server.createContext("/testing/grs/api/v1.6/rules/doc", exchange -> {
            if (exchange.getRequestURI().getRawQuery().contains("requestToCheckDTPServerAvailable")) {
                respond(exchange, 404, "application/json", "{\"status\":404,"
                        + "\"message\":\"requestToCheckDTPServerAvailable\",\"moreInfoUrl\":\"\"}");
            } else {
                respond(exchange, 200, "application/json", "{\"ruleId\":\"" + RULE + "\",\"analyzerId\":\""
                        + ANALYZER + "\",\"analyzerVersion\":\"10.7.4\",\"docsUrl\":\"" + downloadLocation + "\"}");
            }
        });
        server.start();
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    @Test
    void validatesEffectivePortAndDirectory() {
        URI base = URI.create("https://dtp.example:443/testing/");
        assertTrue(RulesRestClient.isDownloadUriAllowed(base,
                URI.create("https://DTP.example/testing/grs/dtp/rulesdoc/analyzer/10.7.3/zh_CN/rule.html")));
        assertFalse(RulesRestClient.isDownloadUriAllowed(base,
                URI.create("https://dtp.example:8443/testing/grs/dtp/rulesdoc/rule.html")));
        assertFalse(RulesRestClient.isDownloadUriAllowed(base,
                URI.create("http://dtp.example/testing/grs/dtp/rulesdoc/rule.html")));
        assertFalse(RulesRestClient.isDownloadUriAllowed(base,
                URI.create("https://other.example/testing/grs/dtp/rulesdoc/rule.html")));
        assertFalse(RulesRestClient.isDownloadUriAllowed(base,
                URI.create("https://dtp.example/testing/grs/dtp/rulesdoc-archive/rule.html")));
    }

    @Test
    void requiresRequestedRuleIdForDownloadsAndPreservesLocationLookup() {
        String unrelatedPage = "<html><body>Documentation for a different rule</body></html>";
        server.createContext(DOC_DIR + "rule.html", exchange -> respond(exchange, 200, "text/html", unrelatedPage));
        RuleDocumentationProvider provider = new RuleDocumentationProvider(settings);

        assertEquals(downloadLocation, provider.getRuleDocLocation(ANALYZER, RULE));
        assertEquals(unrelatedPage, provider.getRuleDocContent(downloadLocation));
        assertEquals("", provider.getRuleDocContent(ANALYZER, RULE));
    }

    @Test
    void skipsAnEmptyDocument() {
        server.createContext(DOC_DIR + "rule.html", exchange -> respond(exchange, 200, "text/html", ""));

        assertEquals("", new RuleDocumentationProvider(settings).getRuleDocContent(ANALYZER, RULE));
    }

    @Test
    void followsRedirectWithinTheDocumentationDirectory() {
        server.createContext(DOC_DIR + "rule.html", exchange -> redirect(exchange, "10.7.4/current.html"));
        server.createContext(DOC_DIR + "10.7.4/current.html", exchange -> respond(exchange, 200, "text/html", HTML));

        assertEquals(HTML, new RuleDocumentationProvider(settings).getRuleDocContent(ANALYZER, RULE));
    }

    @Test
    void skipsRedirectOutsideTheDocumentationDirectory() {
        AtomicInteger requests = new AtomicInteger();
        server.createContext(DOC_DIR + "rule.html", exchange -> redirect(exchange, "/testing/other.html"));
        server.createContext("/testing/other.html", exchange -> {
            requests.incrementAndGet();
            respond(exchange, 200, "text/html", HTML);
        });

        assertEquals("", new RuleDocumentationProvider(settings).getRuleDocContent(ANALYZER, RULE));
        assertEquals(0, requests.get());
    }

    private static void redirect(HttpExchange exchange, String location) throws IOException {
        try {
            exchange.getResponseHeaders().set("Location", location);
            exchange.sendResponseHeaders(302, -1);
        } finally {
            exchange.close();
        }
    }

    private static void respond(HttpExchange exchange, int status, String contentType, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        try {
            exchange.getResponseHeaders().set("Content-Type", contentType + "; charset=utf-8");
            exchange.sendResponseHeaders(status, bytes.length);
            exchange.getResponseBody().write(bytes);
        } finally {
            exchange.close();
        }
    }
}
