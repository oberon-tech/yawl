/*
 * Copyright (c) 2004-2026 The YAWL Foundation. All rights reserved.
 * The YAWL Foundation is a collaboration of individuals and
 * organisations who are committed to improving workflow technology.
 *
 * This file is part of YAWL. YAWL is free software: you can
 * redistribute it and/or modify it under the terms of the GNU Lesser
 * General Public License as published by the Free Software Foundation.
 *
 * YAWL is distributed in the hope that it will be useful, but WITHOUT
 * ANY WARRANTY; without even the implied warranty of MERCHANTABILITY
 * or FITNESS FOR A PARTICULAR PURPOSE. See the GNU Lesser General
 * Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public
 * License along with YAWL. If not, see <http://www.gnu.org/licenses/>.
 */

package org.yawlfoundation.yawl.engine.time;

import javax.xml.datatype.DatatypeConstants;
import javax.xml.datatype.XMLGregorianCalendar;
import java.math.BigDecimal;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.util.Date;

/**
 * Engine-wide defaults used to resolve timer expiry values that are xsd:date or
 * xsd:dateTime values lacking a time of day or a timezone:
 * <ul>
 *   <li>an xsd:date (e.g. 2026-12-20) expires at the default time of day;</li>
 *   <li>an xsd:date or xsd:dateTime without a timezone is in the default timezone.</li>
 * </ul>
 * A timezone given in the expiry value always takes precedence.
 * <p>
 * Unless set, the default time of day is midnight and the default timezone is the
 * JVM's default timezone, which matches the behaviour before these defaults existed.
 * The stateful engine sets them from the 'TimerDefaultTimeOfDay' and
 * 'TimerDefaultTimezone' context parameters, each overridden by the JVM system
 * property of the same name prefixed with 'org.yawlfoundation.time.' if set; a
 * stateless engine host may call the setters directly. Shared by the stateful and stateless engines.
 */
public final class TimerDefaults {

    private static volatile LocalTime _timeOfDay = LocalTime.MIDNIGHT;
    private static volatile ZoneId _zone = null;           // null = JVM default

    private TimerDefaults() { }


    /** @return the time of day applied to an xsd:date expiry value */
    public static LocalTime getTimeOfDay() { return _timeOfDay; }


    /**
     * @return the timezone applied to an expiry value without a timezone: the
     * configured timezone, or the JVM's current default timezone if not configured
     */
    public static ZoneId getZone() {
        ZoneId zone = _zone;
        return zone != null ? zone : ZoneId.systemDefault();
    }


    /** @param timeOfDay the default time of day; null resets it to midnight */
    public static void setTimeOfDay(LocalTime timeOfDay) {
        _timeOfDay = timeOfDay != null ? timeOfDay : LocalTime.MIDNIGHT;
    }


    /** @param zone the default timezone; null resets it to the JVM's default */
    public static void setZone(ZoneId zone) { _zone = zone; }


    /**
     * Sets the default time of day from an ISO-8601 local time, e.g. '08:00' or
     * '17:30:00'. A null or blank value resets it to midnight.
     * @throws IllegalArgumentException if the value is not a valid time
     */
    public static void setTimeOfDay(String timeOfDay) {
        if (isBlank(timeOfDay)) {
            setTimeOfDay((LocalTime) null);
            return;
        }
        try {
            setTimeOfDay(LocalTime.parse(timeOfDay.trim()));
        }
        catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Invalid timer default time of day '" +
                    timeOfDay + "': expected a time such as '08:00'");
        }
    }


    /**
     * Sets the default timezone from a region ID (e.g. 'Australia/Brisbane') or an
     * offset (e.g. '+10:00', 'Z', 'UTC'). A region ID is preferred, as it follows
     * daylight saving changes. A null or blank value resets it to the JVM's default.
     * @throws IllegalArgumentException if the value is not a valid timezone
     */
    public static void setZone(String zone) {
        if (isBlank(zone)) {
            setZone((ZoneId) null);
            return;
        }
        try {
            setZone(ZoneId.of(zone.trim()));
        }
        catch (DateTimeException e) {
            throw new IllegalArgumentException("Invalid timer default timezone '" +
                    zone + "': expected a timezone such as 'Australia/Brisbane' or '+10:00'");
        }
    }


    /** Resets both defaults: midnight, and the JVM's default timezone */
    public static void reset() {
        setTimeOfDay((LocalTime) null);
        setZone((ZoneId) null);
    }


    /**
     * Resolves an xsd:date or xsd:dateTime value to an instant, applying the default
     * time of day to a date, and the default timezone if the value has none.
     * A local time that falls in a daylight saving gap is moved forward by the length
     * of the gap; in an overlap, the earlier offset is used.
     * @param cal an xsd:date or xsd:dateTime value
     * @return the instant the value represents
     * @throws IllegalArgumentException if the value is not an xsd:date or xsd:dateTime
     */
    public static Date resolve(XMLGregorianCalendar cal) {
        boolean isDate = DatatypeConstants.DATE.equals(cal.getXMLSchemaType());
        if (! (isDate || DatatypeConstants.DATETIME.equals(cal.getXMLSchemaType()))) {
            throw new IllegalArgumentException("Not an xsd:date or xsd:dateTime: " + cal);
        }

        LocalDateTime local;
        LocalDate date = LocalDate.of(cal.getYear(), cal.getMonth(), cal.getDay());
        if (isDate) {
            local = date.atTime(getTimeOfDay());
        }
        else {
            BigDecimal fraction = cal.getFractionalSecond();
            int nanos = fraction == null ? 0 :
                    fraction.movePointRight(9).intValue();
            local = date.atTime(cal.getHour(), cal.getMinute(), cal.getSecond(), nanos);
        }

        int tzMinutes = cal.getTimezone();
        ZoneId zone = tzMinutes == DatatypeConstants.FIELD_UNDEFINED ? getZone() :
                ZoneOffset.ofTotalSeconds(tzMinutes * 60);

        return Date.from(local.atZone(zone).toInstant());
    }


    private static boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }

}
