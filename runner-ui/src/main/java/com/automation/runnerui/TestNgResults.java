package com.automation.runnerui;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;

/** Reads {@code target/surefire-reports/testng-results.xml} into a small summary for the dashboard. */
public final class TestNgResults {

    static final int MAX_MESSAGE_LENGTH = 500;

    private TestNgResults() {
    }

    public static Optional<Summary> read(Path file) {
        if (!Files.isRegularFile(file)) {
            return Optional.empty();
        }
        try (InputStream in = Files.newInputStream(file)) {
            return Optional.of(parse(newSafeBuilder().parse(in)));
        } catch (IOException | SAXException | ParserConfigurationException e) {
            return Optional.empty();
        }
    }

    private static Summary parse(Document doc) {
        Element root = doc.getDocumentElement();
        int passed = intAttr(root, "passed");
        int failed = intAttr(root, "failed");
        int skipped = intAttr(root, "skipped");

        // A retried test shows up once per attempt: keep the last result of each test + parameters
        Map<String, FailedTest> failures = new LinkedHashMap<>();
        NodeList methods = doc.getElementsByTagName("test-method");
        for (int i = 0; i < methods.getLength(); i++) {
            Element method = (Element) methods.item(i);
            String key = className(method) + "#" + method.getAttribute("name") + parameters(method);
            if ("FAIL".equals(method.getAttribute("status"))) {
                failures.put(key, new FailedTest(className(method), method.getAttribute("name"),
                        "true".equals(method.getAttribute("is-config")), message(method)));
            } else if (!"true".equals(method.getAttribute("is-config"))) {
                failures.remove(key);
            }
        }
        // "total" in the file also counts tests ignored by the site filter: add up the real outcomes
        return new Summary(passed + failed + skipped, passed, failed, skipped, new ArrayList<>(failures.values()));
    }

    private static String className(Element method) {
        Node parent = method.getParentNode();
        return parent instanceof Element element ? element.getAttribute("name") : "";
    }

    private static String parameters(Element method) {
        NodeList values = method.getElementsByTagName("value");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < values.getLength(); i++) {
            sb.append('|').append(values.item(i).getTextContent().trim());
        }
        return sb.toString();
    }

    private static String message(Element method) {
        NodeList messages = method.getElementsByTagName("message");
        String text = messages.getLength() > 0 ? messages.item(0).getTextContent().trim() : "";
        if (text.isEmpty()) {
            NodeList exceptions = method.getElementsByTagName("exception");
            text = exceptions.getLength() > 0 ? ((Element) exceptions.item(0)).getAttribute("class") : "";
        }
        return text.length() > MAX_MESSAGE_LENGTH ? text.substring(0, MAX_MESSAGE_LENGTH) + "…" : text;
    }

    private static int intAttr(Element element, String name) {
        try {
            return Integer.parseInt(element.getAttribute(name));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** No DTDs or external entities: the file is ours, but parsing it safely costs nothing. */
    private static DocumentBuilder newSafeBuilder() throws ParserConfigurationException {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
        factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
        factory.setXIncludeAware(false);
        factory.setExpandEntityReferences(false);
        return factory.newDocumentBuilder();
    }

    public record Summary(int total, int passed, int failed, int skipped, List<FailedTest> failedTests) {
    }

    public record FailedTest(String className, String method, boolean config, String message) {
    }
}
