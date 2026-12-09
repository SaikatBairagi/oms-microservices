package com.oms.pricefeed.pricefeedservice.util;

import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.StringReader;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PricelistXmlSplitterTest {

    private static final String SAMPLE_3_LINES = """
            <PricelistLineList OrganizationCode="VSI-Cat">
                <PricelistLine AbsoluteAdjustment="0" ItemID="2161248" ListPrice="19.99"
                               Operation="Manage" PricingStatus="ACTIVE" UnitOfMeasure="EACH">
                    <PricelistHeader PricelistName="MASTER_PRICELIST"/>
                </PricelistLine>
                <PricelistLine AbsoluteAdjustment="2.00" ItemID="2161249" ListPrice="29.99"
                               Operation="Manage" PricingStatus="ACTIVE" UnitOfMeasure="EACH">
                    <PricelistHeader PricelistName="MASTER_PRICELIST"/>
                </PricelistLine>
                <PricelistLine AbsoluteAdjustment="0" ItemID="2161250" ListPrice="39.99"
                               Operation="Manage" PricingStatus="ACTIVE" UnitOfMeasure="EACH">
                    <PricelistHeader PricelistName="MASTER_PRICELIST"/>
                </PricelistLine>
            </PricelistLineList>
            """;

    @Test
    void doesNotSplitWhenUnderTheLimit() {
        List<String> chunks = PricelistXmlSplitter.split(SAMPLE_3_LINES, 5);

        assertEquals(1, chunks.size());
        assertEquals(3, countLines(chunks.get(0)));
        assertEquals("VSI-Cat", organizationCode(chunks.get(0)));
    }

    @Test
    void splitsIntoChunksOfMaxFiveAndPreservesRootAttributes() {
        String xml = buildMessageWithLines(12);

        List<String> chunks = PricelistXmlSplitter.split(xml, 5);

        assertEquals(3, chunks.size());
        assertEquals(5, countLines(chunks.get(0)));
        assertEquals(5, countLines(chunks.get(1)));
        assertEquals(2, countLines(chunks.get(2)));

        for (String chunk : chunks) {
            assertEquals("VSI-Cat", organizationCode(chunk));
        }

        // total line count is preserved across all chunks, in original order
        List<String> allItemIds = chunks.stream()
                .flatMap(chunk -> itemIds(chunk).stream())
                .toList();
        assertEquals(12, allItemIds.size());
        assertEquals("1", allItemIds.get(0));
        assertEquals("12", allItemIds.get(11));
    }

    @Test
    void preservesNestedChildrenOfEachLine() {
        List<String> chunks = PricelistXmlSplitter.split(SAMPLE_3_LINES, 5);
        assertTrue(chunks.get(0).contains("PricelistHeader"));
        assertTrue(chunks.get(0).contains("MASTER_PRICELIST"));
    }

    @Test
    void returnsOriginalWhenNoMatchingLineElements() {
        String xml = "<PricelistLineList OrganizationCode=\"VSI-Cat\"/>";
        List<String> chunks = PricelistXmlSplitter.split(xml, 5);
        assertEquals(1, chunks.size());
        assertEquals(xml, chunks.get(0));
    }

    private static String buildMessageWithLines(int count) {
        StringBuilder sb = new StringBuilder("<PricelistLineList OrganizationCode=\"VSI-Cat\">");
        for (int i = 1; i <= count; i++) {
            sb.append("<PricelistLine AbsoluteAdjustment=\"0\" ItemID=\"").append(i)
                    .append("\" ListPrice=\"19.99\" Operation=\"Manage\" PricingStatus=\"ACTIVE\" UnitOfMeasure=\"EACH\">")
                    .append("<PricelistHeader PricelistName=\"MASTER_PRICELIST\"/>")
                    .append("</PricelistLine>");
        }
        sb.append("</PricelistLineList>");
        return sb.toString();
    }

    private static int countLines(String xml) {
        return parse(xml).getElementsByTagName("PricelistLine").getLength();
    }

    private static String organizationCode(String xml) {
        return parse(xml).getDocumentElement().getAttribute("OrganizationCode");
    }

    private static List<String> itemIds(String xml) {
        NodeList lines = parse(xml).getElementsByTagName("PricelistLine");
        return java.util.stream.IntStream.range(0, lines.getLength())
                .mapToObj(i -> ((Element) lines.item(i)).getAttribute("ItemID"))
                .toList();
    }

    private static Document parse(String xml) {
        try {
            return DocumentBuilderFactory.newInstance().newDocumentBuilder()
                    .parse(new InputSource(new StringReader(xml)));
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
