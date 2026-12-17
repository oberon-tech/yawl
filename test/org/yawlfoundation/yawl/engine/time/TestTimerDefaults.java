package org.yawlfoundation.yawl.engine.time;

import junit.framework.TestCase;

import javax.xml.datatype.DatatypeFactory;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Date;
import java.util.TimeZone;

/**
 * Tests the engine-wide defaults for timer expiry dates: the time of day applied
 * to an xsd:date, and the timezone applied to a date or dateTime without one.
 */
public class TestTimerDefaults extends TestCase {

    private TimeZone _jvmDefault;

    @Override
    protected void setUp() {
        _jvmDefault = TimeZone.getDefault();
        TimerDefaults.reset();
    }

    @Override
    protected void tearDown() {
        TimerDefaults.reset();
        TimeZone.setDefault(_jvmDefault);
    }


    private Date resolve(String xsdValue) throws Exception {
        return TimerDefaults.resolve(
                DatatypeFactory.newInstance().newXMLGregorianCalendar(xsdValue));
    }

    private void assertInstant(String expected, String xsdValue) throws Exception {
        assertEquals(xsdValue, Instant.parse(expected), resolve(xsdValue).toInstant());
    }


    // ---- settings ----

    public void testUnsetDefaults() {
        assertEquals(LocalTime.MIDNIGHT, TimerDefaults.getTimeOfDay());
        assertEquals(ZoneId.systemDefault(), TimerDefaults.getZone());
    }


    public void testUnsetZoneFollowsJvmDefault() {
        TimeZone.setDefault(TimeZone.getTimeZone("America/New_York"));
        assertEquals(ZoneId.of("America/New_York"), TimerDefaults.getZone());
    }


    public void testSetFromStrings() {
        TimerDefaults.setTimeOfDay("08:00");
        TimerDefaults.setZone("Australia/Brisbane");
        assertEquals(LocalTime.of(8, 0), TimerDefaults.getTimeOfDay());
        assertEquals(ZoneId.of("Australia/Brisbane"), TimerDefaults.getZone());

        TimerDefaults.setTimeOfDay(" 17:30:15 ");
        TimerDefaults.setZone(" +10:00 ");
        assertEquals(LocalTime.of(17, 30, 15), TimerDefaults.getTimeOfDay());
        assertEquals(ZoneId.of("+10:00"), TimerDefaults.getZone());

        TimerDefaults.setZone("UTC");
        assertEquals(ZoneId.of("UTC"), TimerDefaults.getZone());
    }


    public void testBlankResets() {
        TimerDefaults.setTimeOfDay("08:00");
        TimerDefaults.setZone("Australia/Brisbane");
        TimerDefaults.setTimeOfDay("");
        TimerDefaults.setZone("  ");
        assertEquals(LocalTime.MIDNIGHT, TimerDefaults.getTimeOfDay());
        assertEquals(ZoneId.systemDefault(), TimerDefaults.getZone());

        TimerDefaults.setTimeOfDay("08:00");
        TimerDefaults.setZone("Australia/Brisbane");
        TimerDefaults.setTimeOfDay((String) null);
        TimerDefaults.setZone((String) null);
        assertEquals(LocalTime.MIDNIGHT, TimerDefaults.getTimeOfDay());
        assertEquals(ZoneId.systemDefault(), TimerDefaults.getZone());
    }


    public void testInvalidValuesRejected() {
        for (String time : new String[] {"8am", "25:00", "08-00", "8:00"}) {
            try {
                TimerDefaults.setTimeOfDay(time);
                fail("expected IllegalArgumentException for time of day: " + time);
            }
            catch (IllegalArgumentException expected) { /* pass */ }
        }
        for (String zone : new String[] {"Brisbane", "Australia/Nowhere", "+25:00"}) {
            try {
                TimerDefaults.setZone(zone);
                fail("expected IllegalArgumentException for timezone: " + zone);
            }
            catch (IllegalArgumentException expected) { /* pass */ }
        }
    }


    public void testInvalidValueLeavesPreviousSetting() {
        TimerDefaults.setTimeOfDay("08:00");
        TimerDefaults.setZone("Australia/Brisbane");
        try { TimerDefaults.setTimeOfDay("bad"); } catch (IllegalArgumentException e) { }
        try { TimerDefaults.setZone("bad"); } catch (IllegalArgumentException e) { }
        assertEquals(LocalTime.of(8, 0), TimerDefaults.getTimeOfDay());
        assertEquals(ZoneId.of("Australia/Brisbane"), TimerDefaults.getZone());
    }


    // ---- resolving dates ----

    public void testDateUsesDefaultTimeAndZone() throws Exception {
        TimerDefaults.setTimeOfDay("08:00");
        TimerDefaults.setZone("Australia/Brisbane");                    // UTC+10, no DST
        assertInstant("2026-12-19T22:00:00Z", "2026-12-20");
    }


    public void testDateWithZoneUsesDefaultTimeOnly() throws Exception {
        TimerDefaults.setTimeOfDay("08:00");
        TimerDefaults.setZone("Australia/Brisbane");
        assertInstant("2026-12-20T08:00:00Z", "2026-12-20Z");
        assertInstant("2026-12-20T13:00:00Z", "2026-12-20-05:00");
    }


    public void testUnsetDefaultsGiveMidnightInJvmZone() throws Exception {
        TimeZone.setDefault(TimeZone.getTimeZone("America/New_York"));   // UTC-5 in Dec
        assertInstant("2026-12-20T05:00:00Z", "2026-12-20");
        assertInstant("2026-12-20T15:00:00Z", "2026-12-20T10:00:00");
    }


    public void testDateTimeWithoutZoneUsesDefaultZoneOnly() throws Exception {
        TimerDefaults.setTimeOfDay("08:00");                            // not applied
        TimerDefaults.setZone("Australia/Brisbane");
        assertInstant("2026-12-20T00:00:00Z", "2026-12-20T10:00:00");
    }


    public void testDateTimeWithZoneIgnoresDefaults() throws Exception {
        TimerDefaults.setTimeOfDay("08:00");
        TimerDefaults.setZone("Australia/Brisbane");
        assertInstant("2026-12-20T10:00:00Z", "2026-12-20T10:00:00Z");
        assertInstant("2026-12-20T15:00:00Z", "2026-12-20T10:00:00-05:00");
    }


    public void testRegionZoneFollowsDaylightSaving() throws Exception {
        TimerDefaults.setTimeOfDay("08:00");
        TimerDefaults.setZone("America/New_York");
        assertInstant("2026-12-20T13:00:00Z", "2026-12-20");             // EST, UTC-5
        assertInstant("2026-07-01T12:00:00Z", "2026-07-01");             // EDT, UTC-4
    }


    public void testFixedOffsetZone() throws Exception {
        TimerDefaults.setZone("+10:00");
        assertInstant("2026-07-01T00:00:00Z", "2026-07-01T10:00:00");
    }


    public void testFractionalSeconds() throws Exception {
        TimerDefaults.setZone("UTC");
        assertInstant("2026-12-20T10:00:00.250Z", "2026-12-20T10:00:00.250");
    }


    public void testDaylightSavingGapMovesForward() throws Exception {
        // Sydney clocks go forward from 02:00 to 03:00 on 4 Oct 2026; 02:30 doesn't exist
        TimerDefaults.setTimeOfDay("02:30");
        TimerDefaults.setZone("Australia/Sydney");
        assertInstant("2026-10-03T16:30:00Z", "2026-10-04");             // 03:30 AEDT
    }


    public void testDaylightSavingOverlapUsesEarlierOffset() throws Exception {
        // Sydney clocks go back from 03:00 to 02:00 on 5 Apr 2026; 02:30 happens twice
        TimerDefaults.setTimeOfDay("02:30");
        TimerDefaults.setZone("Australia/Sydney");
        assertInstant("2026-04-04T15:30:00Z", "2026-04-05");             // 02:30 AEDT
    }


    public void testNonDateTypeRejected() throws Exception {
        try {
            resolve("2026");                                             // gYear
            fail("expected IllegalArgumentException for a gYear");
        }
        catch (IllegalArgumentException expected) { /* pass */ }
    }

}
