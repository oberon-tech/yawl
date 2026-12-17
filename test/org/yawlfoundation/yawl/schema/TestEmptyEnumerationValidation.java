package org.yawlfoundation.yawl.schema;

import junit.framework.TestCase;
import org.jdom2.Element;
import org.yawlfoundation.yawl.elements.data.YVariable;
import org.yawlfoundation.yawl.exceptions.YDataValidationException;
import org.yawlfoundation.yawl.schema.internal.YInternalTypeUtil;
import org.yawlfoundation.yawl.util.JDOMUtil;

import java.util.Arrays;
import java.util.List;

/**
 * Regression tests for data validation of an enumeration that allows an empty
 * value, in a task that also has a YAWL internal type variable.
 *
 * Internal type injection round-trips the schema through XNodeParser, which
 * dropped the trailing empty attribute in <xs:enumeration value=""/>. Xerces then
 * stored a null enumeration value and validation failed with a
 * NullPointerException in XSSimpleTypeDecl.checkFacets.
 */
public class TestEmptyEnumerationValidation extends TestCase {

    private static final String YAWL_NS = "http://www.yawlfoundation.org/yawlschema";

    private static final String SCHEMA =
            "<xs:schema xmlns:xs=\"http://www.w3.org/2001/XMLSchema\">\n" +
            "  <xs:simpleType name=\"Choice\">\n" +
            "    <xs:restriction base=\"xs:string\">\n" +
            "      <xs:enumeration value=\"\"/>\n" +
            "      <xs:enumeration value=\"yes\"/>\n" +
            "      <xs:enumeration value=\"no\"/>\n" +
            "    </xs:restriction>\n" +
            "  </xs:simpleType>\n" +
            "</xs:schema>";

    private static final String TIMER =
            "<LaunchTimer><trigger>OnEnabled</trigger><expiry>PT1M</expiry>" +
            "<workdays>false</workdays></LaunchTimer>";


    private List<YVariable> variables() {
        YVariable timer = new YVariable(null);
        timer.setDataTypeAndName("YTimerType", "LaunchTimer", YAWL_NS);
        timer.setOrdering(0);
        YVariable choice = new YVariable(null);
        choice.setDataTypeAndName("Choice", "answer", null);
        choice.setOrdering(1);
        return Arrays.asList(timer, choice);
    }


    private void validate(String answer) throws Exception {
        YDataValidator validator = new YDataValidator(SCHEMA);
        assertTrue(validator.validateSchema());
        Element data = JDOMUtil.stringToElement(
                "<task>" + TIMER + "<answer>" + answer + "</answer></task>");
        validator.validate(variables(), data, "task");
    }


    public void testInjectionKeepsEmptyEnumerationValue() {
        String schema = SCHEMA.replace("</xs:schema>",
                "<xs:element name=\"t\" type=\"yawl:YTimerType\"/>\n</xs:schema>");
        String injected = YInternalTypeUtil.injectSchema(schema, true);
        assertTrue("empty enumeration value lost: " + injected,
                injected.contains("<xs:enumeration value=\"\"/>"));
    }


    public void testEmptyValueIsValid() throws Exception {
        validate("");
    }


    public void testNonEmptyValueIsValid() throws Exception {
        validate("yes");
    }


    public void testValueNotInEnumerationIsInvalid() throws Exception {
        try {
            validate("maybe");
            fail("value not in the enumeration should not validate");
        }
        catch (YDataValidationException e) {
            assertTrue(e.getMessage(), e.getMessage().contains("cvc-enumeration-valid"));
        }
    }

}
