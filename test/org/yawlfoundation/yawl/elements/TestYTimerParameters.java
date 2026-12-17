package org.yawlfoundation.yawl.elements;

import junit.framework.TestCase;
import org.jdom2.Element;
import org.yawlfoundation.yawl.engine.time.TimerDefaults;
import org.yawlfoundation.yawl.util.JDOMUtil;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Date;

/**
 * Tests the parsing of YTimerType values (trigger + expiry) into timer parameters,
 * for both the stateful and stateless engine implementations of YTimerParameters.
 *
 * Regression: since b2518a217 (v6.0) an xsd:dateTime expiry without a timezone,
 * an xsd:date expiry or a long (ms) expiry failed to parse, so the timer was never
 * started and timer-only automated tasks completed immediately.
 */
public class TestYTimerParameters extends TestCase {

    private static final String TRIGGER = "OnEnabled";


    @Override
    protected void setUp() { TimerDefaults.reset(); }

    @Override
    protected void tearDown() { TimerDefaults.reset(); }


    private Element timerValue(String expiry) {
        return JDOMUtil.stringToElement("<LaunchTimer>" +
                "<trigger>" + TRIGGER + "</trigger>" +
                "<expiry>" + expiry + "</expiry>" +
                "</LaunchTimer>");
    }


    // parses the expiry with both implementations and checks both resolve to an
    // Expiry timer with the expected date
    private void assertExpiry(String expiry, Date expected) {
        YTimerParameters params = new YTimerParameters();
        assertTrue(params.parseYTimerType(timerValue(expiry)));
        assertEquals(expiry, YTimerParameters.TimerType.Expiry, params.getTimerType());
        assertEquals(expiry, expected, params.getDate());
        assertEquals(TRIGGER, params.getTrigger().name());

        org.yawlfoundation.yawl.stateless.elements.YTimerParameters slParams =
                new org.yawlfoundation.yawl.stateless.elements.YTimerParameters();
        assertTrue(slParams.parseYTimerType(timerValue(expiry)));
        assertEquals(expiry,
                org.yawlfoundation.yawl.stateless.elements.YTimerParameters.TimerType.Expiry,
                slParams.getTimerType());
        assertEquals(expiry, expected, slParams.getDate());
    }


    // checks both implementations reject the expiry with an IllegalArgumentException
    private void assertMalformed(String expiry) {
        try {
            new YTimerParameters().parseYTimerType(timerValue(expiry));
            fail("expected IllegalArgumentException for expiry: " + expiry);
        }
        catch (IllegalArgumentException expected) { /* pass */ }

        try {
            new org.yawlfoundation.yawl.stateless.elements.YTimerParameters()
                    .parseYTimerType(timerValue(expiry));
            fail("expected IllegalArgumentException (stateless) for expiry: " + expiry);
        }
        catch (IllegalArgumentException expected) { /* pass */ }
    }


    private Date localDate(LocalDateTime ldt) {
        return Date.from(ldt.atZone(ZoneId.systemDefault()).toInstant());
    }


    public void testDateTimeWithoutTimezoneIsLocalTime() {
        assertExpiry("2026-12-20T10:00:00",
                localDate(LocalDateTime.of(2026, 12, 20, 10, 0, 0)));
    }


    public void testDateTimeWithFractionalSeconds() {
        assertExpiry("2026-12-20T10:00:00.250",
                localDate(LocalDateTime.of(2026, 12, 20, 10, 0, 0, 250_000_000)));
    }


    public void testDateTimeWithOffset() {
        String expiry = "2026-12-20T10:00:00+10:00";
        assertExpiry(expiry, Date.from(OffsetDateTime.parse(expiry).toInstant()));
    }


    public void testDateTimeUtc() {
        String expiry = "2026-12-20T10:00:00Z";
        assertExpiry(expiry, Date.from(OffsetDateTime.parse(expiry).toInstant()));
    }


    public void testDateOnlyIsLocalMidnight() {
        assertExpiry("2026-12-20",
                localDate(LocalDate.of(2026, 12, 20).atStartOfDay()));
    }


    public void testDateTimeWithSurroundingWhitespace() {
        assertExpiry(" 2026-12-20T10:00:00 ",
                localDate(LocalDateTime.of(2026, 12, 20, 10, 0, 0)));
    }


    public void testLongMillis() {
        long ms = 1797724800000L;
        assertExpiry(String.valueOf(ms), new Date(ms));
    }


    public void testDuration() {
        YTimerParameters params = new YTimerParameters();
        assertTrue(params.parseYTimerType(timerValue("PT10M")));
        assertEquals(YTimerParameters.TimerType.Duration, params.getTimerType());
        assertEquals("PT10M", params.getDuration().toString());
    }


    public void testMalformedExpiry() {
        assertMalformed("not a date");
        assertMalformed("10:00:00");             // xsd:time - not supported
        assertMalformed("2026-13-45T10:00:00");  // out of range
        assertMalformed("-5");
    }


    public void testMissingExpiry() {
        Element value = JDOMUtil.stringToElement(
                "<LaunchTimer><trigger>OnEnabled</trigger></LaunchTimer>");
        try {
            new YTimerParameters().parseYTimerType(value);
            fail("expected IllegalArgumentException for missing expiry");
        }
        catch (IllegalArgumentException expected) { /* pass */ }
    }


    // ---- engine-wide defaults for date-only and timezone-less expiry values ----

    public void testConfiguredDefaultsApplyToDate() {
        TimerDefaults.setTimeOfDay("08:00");
        TimerDefaults.setZone("Australia/Brisbane");
        assertExpiry("2026-12-20", Date.from(Instant.parse("2026-12-19T22:00:00Z")));
    }


    public void testConfiguredZoneAppliesToDateTimeWithoutZone() {
        TimerDefaults.setTimeOfDay("08:00");
        TimerDefaults.setZone("Australia/Brisbane");
        assertExpiry("2026-12-20T10:00:00", Date.from(Instant.parse("2026-12-20T00:00:00Z")));
    }


    public void testConfiguredDefaultsDontOverrideGivenZone() {
        TimerDefaults.setTimeOfDay("08:00");
        TimerDefaults.setZone("Australia/Brisbane");
        assertExpiry("2026-12-20T10:00:00Z", Date.from(Instant.parse("2026-12-20T10:00:00Z")));
        assertExpiry("2026-12-20Z", Date.from(Instant.parse("2026-12-20T08:00:00Z")));
    }


    public void testConfiguredDefaultsDontAffectDurationOrMillis() {
        TimerDefaults.setTimeOfDay("08:00");
        TimerDefaults.setZone("Australia/Brisbane");
        long ms = 1797724800000L;
        assertExpiry(String.valueOf(ms), new Date(ms));

        YTimerParameters params = new YTimerParameters();
        params.parseYTimerType(timerValue("PT10M"));
        assertEquals(YTimerParameters.TimerType.Duration, params.getTimerType());
        assertEquals("PT10M", params.getDuration().toString());
    }


    // ---- workdays: an xs:boolean, previously treated as true whenever present ----

    private Element timerValueWithWorkDays(String workdaysElement) {
        return JDOMUtil.stringToElement("<LaunchTimer>" +
                "<trigger>" + TRIGGER + "</trigger>" +
                "<expiry>PT10M</expiry>" +
                workdaysElement +
                "</LaunchTimer>");
    }


    private void assertWorkDays(String workdaysElement, boolean expected) {
        YTimerParameters params = new YTimerParameters();
        params.parseYTimerType(timerValueWithWorkDays(workdaysElement));
        assertEquals(workdaysElement, expected, params.isWorkDaysOnly());

        org.yawlfoundation.yawl.stateless.elements.YTimerParameters slParams =
                new org.yawlfoundation.yawl.stateless.elements.YTimerParameters();
        slParams.parseYTimerType(timerValueWithWorkDays(workdaysElement));
        assertEquals("stateless: " + workdaysElement, expected, slParams.isWorkDaysOnly());
    }


    public void testWorkDaysFalse() {
        assertWorkDays("<workdays>false</workdays>", false);
        assertWorkDays("<workdays>0</workdays>", false);
    }


    public void testWorkDaysTrue() {
        assertWorkDays("<workdays>true</workdays>", true);
        assertWorkDays("<workdays>1</workdays>", true);
        assertWorkDays("<workdays> true </workdays>", true);
    }


    public void testWorkDaysAbsent() {
        assertWorkDays("", false);
    }


    public void testParseWorkDays() {
        assertFalse(YTimerParameters.parseWorkDays(null));
        assertFalse(YTimerParameters.parseWorkDays(""));
        assertFalse(YTimerParameters.parseWorkDays("false"));
        assertFalse(YTimerParameters.parseWorkDays("0"));
        assertFalse(YTimerParameters.parseWorkDays("TRUE"));    // xs:boolean is case-sensitive
        assertTrue(YTimerParameters.parseWorkDays("true"));
        assertTrue(YTimerParameters.parseWorkDays("1"));
        assertTrue(YTimerParameters.parseWorkDays(" 1 "));
    }


    // the stateless timer is persisted with toXML and restored with fromXNode
    public void testStatelessWorkDaysRoundTrip() {
        for (boolean workdays : new boolean[] {true, false}) {
            org.yawlfoundation.yawl.stateless.elements.YTimerParameters params =
                    new org.yawlfoundation.yawl.stateless.elements.YTimerParameters();
            params.parseYTimerType(timerValueWithWorkDays(
                    "<workdays>" + workdays + "</workdays>"));
            String xml = params.toXML();

            org.yawlfoundation.yawl.stateless.elements.YTimerParameters restored =
                    new org.yawlfoundation.yawl.stateless.elements.YTimerParameters();
            // fromXNode expects the <timer> element's parent
            restored.fromXNode(new org.yawlfoundation.yawl.util.XNodeParser()
                    .parse("<task>" + xml + "</task>"));
            assertEquals(xml, workdays, restored.isWorkDaysOnly());
        }
    }

}
