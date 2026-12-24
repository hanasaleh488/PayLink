package com.paylink.integration.aquaco;

import java.io.IOException;
import java.io.StringReader;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;

import org.w3c.dom.Document;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;

import com.paylink.integration.BillerCallException;

/** Small helper that builds and reads AquaCo's XML messages. */
final class SoapXml {

    private static final String AQUACO_NAMESPACE = "http://aquaco.example/billing";

    private SoapXml() {
    }

    static String envelope(String operation, String content) {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                + "<soap:Envelope xmlns:soap=\"http://schemas.xmlsoap.org/soap/envelope/\"><soap:Body>"
                + "<" + operation + " xmlns=\"" + AQUACO_NAMESPACE + "\">" + content + "</" + operation + ">"
                + "</soap:Body></soap:Envelope>";
    }

    static String element(String name, String value) {
        String escaped = value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
        return "<" + name + ">" + escaped + "</" + name + ">";
    }

    static Document parse(String xml) {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            // No DTDs and no external entities, so a hostile answer cannot read our files (XXE).
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            return factory.newDocumentBuilder().parse(new InputSource(new StringReader(xml)));
        } catch (ParserConfigurationException | SAXException | IOException ex) {
            throw new BillerCallException("AquaCo sent XML that cannot be read", ex);
        }
    }

    static String text(Document document, String elementName) {
        NodeList nodes = document.getElementsByTagNameNS("*", elementName);
        if (nodes.getLength() == 0) {
            throw new BillerCallException("AquaCo's answer has no element " + elementName);
        }
        return nodes.item(0).getTextContent().trim();
    }
}
