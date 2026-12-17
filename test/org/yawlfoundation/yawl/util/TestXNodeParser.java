package org.yawlfoundation.yawl.util;

import junit.framework.TestCase;

/**
 * Tests attribute parsing in XNodeParser, in particular empty attribute values.
 *
 * Regression: an empty value on the last attribute of a tag (e.g. value="") was
 * dropped, because String.split discards trailing empty strings.
 */
public class TestXNodeParser extends TestCase {

    private XNode parse(String xml) {
        XNode node = new XNodeParser().parse(xml);
        assertNotNull("failed to parse: " + xml, node);
        return node;
    }


    public void testEmptyLastAttributeIsKept() {
        XNode node = parse("<x a=\"\"/>");
        assertTrue(node.hasAttribute("a"));
        assertEquals("", node.getAttributeValue("a"));
    }


    public void testEmptyLastAttributeAfterOthers() {
        XNode node = parse("<x b=\"1\" a=\"\"/>");
        assertEquals("1", node.getAttributeValue("b"));
        assertTrue(node.hasAttribute("a"));
        assertEquals("", node.getAttributeValue("a"));
    }


    public void testEmptyAttributeNotLast() {
        XNode node = parse("<x a=\"\" b=\"1\"/>");
        assertEquals("", node.getAttributeValue("a"));
        assertEquals("1", node.getAttributeValue("b"));
    }


    public void testEmptyLastAttributeOnElementWithContent() {
        XNode node = parse("<x a=\"\">text</x>");
        assertEquals("", node.getAttributeValue("a"));
        assertEquals("text", node.getText());
    }


    public void testMultipleAttributes() {
        XNode node = parse("<x a=\"1\" b = \"2\"  c=\"3\"/>");
        assertEquals(3, node.getAttributeCount());
        assertEquals("1", node.getAttributeValue("a"));
        assertEquals("2", node.getAttributeValue("b"));
        assertEquals("3", node.getAttributeValue("c"));
    }


    public void testNoAttributes() {
        XNode node = parse("<x/>");
        assertEquals(0, node.getAttributeCount());
    }


    public void testEmptyAttributeRoundTrip() {
        String xml = "<xs:enumeration value=\"\"/>";
        XNode node = parse(xml);
        XNode reparsed = parse(node.toString());
        assertTrue("empty attribute lost on round trip: " + node,
                reparsed.hasAttribute("value"));
        assertEquals("", reparsed.getAttributeValue("value"));
    }

}
