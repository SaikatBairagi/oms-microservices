package com.oms.pricefeed.pricefeedservice.util;

import org.w3c.dom.Attr;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerException;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.List;

/**
 * Splits a {@code <PricelistLineList>} XML payload into several smaller payloads,
 * each capped at a maximum number of {@code <PricelistLine>} elements.
 *
 * <p>The root element and all of its attributes (e.g. {@code OrganizationCode}) are
 * repeated on every chunk so each chunk is a valid, self-contained message of the
 * same shape as the original.
 */
public final class PricelistXmlSplitter {

    public static final String DEFAULT_LINE_ELEMENT = "PricelistLine";


    private PricelistXmlSplitter() {
    }

    /**
     * Splits the given XML using the default line element name {@value #DEFAULT_LINE_ELEMENT}.
     *
     * @param xml               the source XML document as a string
     * @param maxLinesPerChunk  maximum number of line elements allowed per chunk (must be > 0)
     * @return the chunks, in original order, each a complete XML document string
     */
    public static List<String> split(String xml, int maxLinesPerChunk) {
        return split(xml, DEFAULT_LINE_ELEMENT, maxLinesPerChunk);
    }

    /**
     * Splits the given XML into chunks of at most {@code maxLinesPerChunk} direct child
     * elements named {@code lineElementName} under the document root. Every other
     * attribute/structure of the root is preserved identically on each chunk.
     *
     * @param xml               the source XML document as a string
     * @param lineElementName   the repeating child element to chunk on (e.g. "PricelistLine")
     * @param maxLinesPerChunk  maximum number of line elements allowed per chunk (must be > 0)
     * @return the chunks, in original order, each a complete XML document string.
     *         If the document has no matching line elements, a single-element list
     *         containing the original xml is returned.
     */
    public static List<String> split(String xml, String lineElementName, int maxLinesPerChunk) {
        if (xml == null || xml.isBlank()) {
            throw new IllegalArgumentException("xml must not be null or blank");
        }
        if (lineElementName == null || lineElementName.isBlank()) {
            throw new IllegalArgumentException("lineElementName must not be null or blank");
        }
        if (maxLinesPerChunk <= 0) {
            throw new IllegalArgumentException("maxLinesPerChunk must be > 0");
        }

        Document sourceDoc = parse(xml);
        Element root = sourceDoc.getDocumentElement();

        List<Element> lines = directChildElements(root, lineElementName);
        if (lines.isEmpty()) {
            return List.of(xml);
        }

        List<String> chunks = new ArrayList<>();
        for (int start = 0; start < lines.size(); start += maxLinesPerChunk) {
            int end = Math.min(start + maxLinesPerChunk, lines.size());
            chunks.add(buildChunk(root, lines.subList(start, end)));
        }
        return chunks;
    }

    private static List<Element> directChildElements(Element parent, String tagName) {
        List<Element> result = new ArrayList<>();
        NodeList children = parent.getChildNodes();
        for (int i = 0; i < children.getLength(); i++) {
            Node node = children.item(i);
            if (node.getNodeType() == Node.ELEMENT_NODE && tagName.equals(node.getNodeName())) {
                result.add((Element) node);
            }
        }
        return result;
    }

    private static String buildChunk(Element sourceRoot, List<Element> lineElements) {
        Document chunkDoc = newDocument();

        Element chunkRoot = chunkDoc.createElement(sourceRoot.getTagName());
        copyAttributes(sourceRoot, chunkRoot);
        chunkDoc.appendChild(chunkRoot);

        for (Element line : lineElements) {
            Node imported = chunkDoc.importNode(line, true);
            chunkRoot.appendChild(imported);
        }

        return toXmlString(chunkDoc);
    }

    private static void copyAttributes(Element source, Element target) {
        NamedNodeMap attrs = source.getAttributes();
        for (int i = 0; i < attrs.getLength(); i++) {
            Attr attr = (Attr) attrs.item(i);
            target.setAttribute(attr.getName(), attr.getValue());
        }
    }

    private static Document parse(String xml) {
        try {
            DocumentBuilder builder = newSecureBuilderFactory().newDocumentBuilder();
            return builder.parse(new InputSource(new StringReader(xml)));
        } catch (ParserConfigurationException | IOException | org.xml.sax.SAXException e) {
            throw new IllegalArgumentException("Failed to parse pricelist XML message", e);
        }
    }

    private static Document newDocument() {
        try {
            return newSecureBuilderFactory().newDocumentBuilder().newDocument();
        } catch (ParserConfigurationException e) {
            throw new IllegalStateException("Failed to create XML document builder", e);
        }
    }

    private static DocumentBuilderFactory newSecureBuilderFactory() {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(false);
        factory.setXIncludeAware(false);
        factory.setExpandEntityReferences(false);
        try {
            // Harden against XXE / entity-expansion attacks.
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
        } catch (ParserConfigurationException e) {
            throw new IllegalStateException("XML parser does not support required security features", e);
        }
        return factory;
    }

    private static String toXmlString(Document doc) {
        try {
            Transformer transformer = TransformerFactory.newInstance().newTransformer();
            transformer.setOutputProperty(OutputKeys.OMIT_XML_DECLARATION, "yes");
            transformer.setOutputProperty(OutputKeys.INDENT, "yes");
            transformer.setOutputProperty("{http://xml.apache.org/xslt}indent-amount", "2");
            StringWriter writer = new StringWriter();
            transformer.transform(new DOMSource(doc), new StreamResult(writer));
            return writer.toString();
        } catch (TransformerException e) {
            throw new IllegalStateException("Failed to serialize split pricelist chunk", e);
        }
    }
}
