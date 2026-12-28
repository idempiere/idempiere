/***********************************************************************
 * This file is part of iDempiere ERP Open Source                      *
 * http://www.idempiere.org                                            *
 *                                                                     *
 * Copyright (C) Contributors                                          *
 *                                                                     *
 * This program is free software; you can redistribute it and/or       *
 * modify it under the terms of the GNU General Public License         *
 * as published by the Free Software Foundation; either version 2      *
 * of the License, or (at your option) any later version.              *
 *                                                                     *
 * This program is distributed in the hope that it will be useful,     *
 * but WITHOUT ANY WARRANTY; without even the implied warranty of      *
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the        *
 * GNU General Public License for more details.                        *
 *                                                                     *
 * You should have received a copy of the GNU General Public License   *
 * along with this program; if not, write to the Free Software         *
 * Foundation, Inc., 51 Franklin Street, Fifth Floor, Boston,          *
 * MA 02110-1301, USA.                                                 *
 *                                                                     *
 * Contributors:                                                       *
 * - hengsin                         								   *
 **********************************************************************/
package org.idempiere.test.base;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.sql.Timestamp;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.GregorianCalendar;
import java.util.TimeZone;

import org.compiere.model.SystemIDs;
import org.compiere.model.X_C_NonBusinessDay;
import org.compiere.util.DB;
import org.compiere.util.Env;
import org.compiere.util.Language;
import org.compiere.util.TimeUtil;
import org.idempiere.test.AbstractTestCase;
import org.idempiere.test.DictionaryIDs;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Isolated;

@Isolated("The midnight DST tests temporarily change the JVM default time zone")
public class TimeUtilTest extends AbstractTestCase {

	public TimeUtilTest() {
	}

	@Test
	public void testTrunc() {
		SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS");
		
		try {
			GregorianCalendar cal = new GregorianCalendar(Language.getLoginLanguage().getLocale());
			Timestamp source = Timestamp.from(sdf.parse("2022-10-28 11:11:00.000").toInstant());
			
			Timestamp dayTarget = Timestamp.from(sdf.parse("2022-10-28 00:00:00.000").toInstant());
			Timestamp truncated = TimeUtil.trunc(source, TimeUtil.TRUNC_DAY);
			assertEquals(dayTarget, truncated, "TRUNC_DAY not working as expected");			
			
			Timestamp weekTarget = null;
			if (cal.getFirstDayOfWeek() == Calendar.SUNDAY)
				weekTarget = Timestamp.from(sdf.parse("2022-10-23 00:00:00.000").toInstant());
			else
				weekTarget = Timestamp.from(sdf.parse("2022-10-24 00:00:00.000").toInstant());
			truncated = TimeUtil.trunc(source, TimeUtil.TRUNC_WEEK);
			assertEquals(weekTarget, truncated, "TRUNC_WEEK not working as expected");
			
			Timestamp monthTarget = Timestamp.from(sdf.parse("2022-10-01 00:00:00.000").toInstant());
			truncated = TimeUtil.trunc(source, TimeUtil.TRUNC_MONTH);
			assertEquals(monthTarget, truncated, "TRUNC_MONTH not working as expected");
			
			Timestamp yearTarget = Timestamp.from(sdf.parse("2022-01-01 00:00:00.000").toInstant());
			truncated = TimeUtil.trunc(source, TimeUtil.TRUNC_YEAR);
			assertEquals(yearTarget, truncated, "TRUNC_YEAR not working as expected");
			
			Timestamp quarter4 = Timestamp.from(sdf.parse("2022-10-01 00:00:00.000").toInstant());
			truncated = TimeUtil.trunc(source, TimeUtil.TRUNC_QUARTER);
			assertEquals(quarter4, truncated, "TRUNC_QUARTER not working as expected for October");
			
			source = Timestamp.from(sdf.parse("2022-09-28 11:11:00.000").toInstant());
			Timestamp quarter3 = Timestamp.from(sdf.parse("2022-07-01 00:00:00.000").toInstant());
			truncated = TimeUtil.trunc(source, TimeUtil.TRUNC_QUARTER);
			assertEquals(quarter3, truncated, "TRUNC_QUARTER not working as expected for September");
			
			source = Timestamp.from(sdf.parse("2022-06-28 11:11:00.000").toInstant());
			Timestamp quarter2 = Timestamp.from(sdf.parse("2022-04-01 00:00:00.000").toInstant());
			truncated = TimeUtil.trunc(source, TimeUtil.TRUNC_QUARTER);
			assertEquals(quarter2, truncated, "TRUNC_QUARTER not working as expected for June");
			
			source = Timestamp.from(sdf.parse("2022-03-28 11:11:00.000").toInstant());
			Timestamp quarter1 = Timestamp.from(sdf.parse("2022-01-01 00:00:00.000").toInstant());
			truncated = TimeUtil.trunc(source, TimeUtil.TRUNC_QUARTER);
			assertEquals(quarter1, truncated, "TRUNC_QUARTER not working as expected for March");
		} catch (ParseException e) {
			fail(e);
		}
	}
	
	@Test
	public void testGetDay() {
		SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS");
		try {
			Timestamp source = Timestamp.from(sdf.parse("2022-10-28 11:11:00.000").toInstant());
			Timestamp dayTarget = Timestamp.from(sdf.parse("2022-10-28 00:00:00.000").toInstant());
			assertEquals(dayTarget, TimeUtil.getDay(source), "getDay not working as expected");
			
			Timestamp nextDayTarget = Timestamp.from(sdf.parse("2022-10-29 00:00:00.000").toInstant());
			assertEquals(nextDayTarget, TimeUtil.getNextDay(source), "getNextDay not working as expected");
			
			Timestamp previousDayTarget = Timestamp.from(sdf.parse("2022-10-27 00:00:00.000").toInstant());
			assertEquals(previousDayTarget, TimeUtil.getPreviousDay(source), "getPreviousDay not working as expected");
			
			Timestamp monthLastDayTarget = Timestamp.from(sdf.parse("2022-10-31 00:00:00.000").toInstant());
			assertEquals(monthLastDayTarget, TimeUtil.getMonthLastDay(source), "getMonthLastDay not working as expected");
			
			Timestamp monthFirstDayTarget = Timestamp.from(sdf.parse("2022-10-01 00:00:00.000").toInstant());
			assertEquals(monthFirstDayTarget, TimeUtil.getMonthFirstDay(source), "getMonthFirstDay not working as expected");
			
			Timestamp from = Timestamp.from(sdf.parse("2022-10-01 00:00:00.000").toInstant());
			Timestamp to = source;
			assertEquals(27, TimeUtil.getDaysBetween(from, to), "getDaysBetween not working as expected for positive difference");
			assertEquals(-27, TimeUtil.getDaysBetween(to, from), "getDaysBetween not working as expected for negative difference");
			
			from = Timestamp.from(sdf.parse("2021-10-01 00:00:00.000").toInstant());
			assertEquals(392, TimeUtil.getDaysBetween(from, source), "getDaysBetween not working as expected for cross year positive difference");
			assertEquals(-392, TimeUtil.getDaysBetween(source, from), "getDaysBetween not working as expected for cross year negative difference");
			assertEquals(12, TimeUtil.getMonthsBetween(from, source), "getMonthsBetween not working as expected");
			
			Timestamp datePart = Timestamp.from(sdf.parse("2022-09-28 00:00:00.000").toInstant());
			Timestamp timePart = source;
			Timestamp combine = Timestamp.from(sdf.parse("2022-09-28 11:11:00.000").toInstant());
			assertEquals(combine, TimeUtil.getDayBorder(datePart, timePart, false), "getDayBorder doesn't combine date part and time part as expected");
			assertEquals(combine, TimeUtil.getDayTime(datePart, timePart), "getDayTime doesn't combine date part and time part as expected");
			assertEquals(datePart, TimeUtil.getDayBorder(combine, null, false), "getDayBorder doesn't return start of day date as expected");
			Timestamp endOfDay = Timestamp.from(sdf.parse("2022-09-28 23:59:59.999").toInstant());
			assertEquals(endOfDay, TimeUtil.getDayBorder(combine, null, true), "getDayBorder doesn't return end of day date as expected");
		} catch (ParseException e) {
			fail(e);
		}
	}
	
	@Test
	public void testValidation() {
		SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS");
		
		try {
			//end1 in range2
			Timestamp from1 = Timestamp.from(sdf.parse("2022-10-20 00:00:00.000").toInstant());
			Timestamp to1 = Timestamp.from(sdf.parse("2022-10-25 00:00:00.000").toInstant());
			Timestamp from2 = Timestamp.from(sdf.parse("2022-10-24 00:00:00.000").toInstant());
			Timestamp to2 = Timestamp.from(sdf.parse("2022-10-28 00:00:00.000").toInstant());
			assertTrue(TimeUtil.inRange(from1, to1, from2, to2), "Wrong inRange validation");
			
			//range1 before range2
			to1 = Timestamp.from(sdf.parse("2022-10-23 00:00:00.000").toInstant());
			assertFalse(TimeUtil.inRange(from1, to1, from2, to2), "Wrong inRange validation");
			
			//start1 in range2
			from1 = Timestamp.from(sdf.parse("2022-10-26 00:00:00.000").toInstant());
			to1 = Timestamp.from(sdf.parse("2022-10-30 00:00:00.000").toInstant());
			assertTrue(TimeUtil.inRange(from1, to1, from2, to2), "Wrong inRange validation");
			
			//start1 = end of range2
			from1 = Timestamp.from(sdf.parse("2022-10-28 00:00:00.000").toInstant());
			assertFalse(TimeUtil.inRange(from1, to1, from2, to2), "Wrong inRange validation");
			
			//end1 = start of range2
			from1 = Timestamp.from(sdf.parse("2022-10-20 00:00:00.000").toInstant());
			to1 = Timestamp.from(sdf.parse("2022-10-24 00:00:00.000").toInstant());
			assertFalse(TimeUtil.inRange(from1, to1, from2, to2), "Wrong inRange validation");
			
			//range1 after range2
			from1 = Timestamp.from(sdf.parse("2022-10-25 00:00:00.000").toInstant());
			to1 = Timestamp.from(sdf.parse("2022-10-27 00:00:00.000").toInstant());
			assertTrue(TimeUtil.inRange(from1, to1, from2, to2), "Wrong inRange validation");
			
			//in range for test against day of week
			Calendar cal = TimeUtil.getToday(); 
			cal.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY);
			from1 = new Timestamp(cal.getTimeInMillis());
			cal.set(Calendar.DAY_OF_WEEK, Calendar.WEDNESDAY);
			to1 = new Timestamp(cal.getTimeInMillis());
			assertFalse(TimeUtil.inRange(from1, to1, false, false, false, false, true, true, true), "Invalid inRange validation");
			assertTrue(TimeUtil.inRange(from1, to1, false, true, false, false, false, false, false), "Invalid inRange validation");
			
			//same day and same hour check
			from1 = Timestamp.from(sdf.parse("2022-10-20 00:00:00.000").toInstant());
			to1 = Timestamp.from(sdf.parse("2022-10-24 00:00:00.000").toInstant());
			assertFalse(TimeUtil.isSameDay(from1, to1), "Invalid isSameDay validation");
			
			from1 = Timestamp.from(sdf.parse("2022-10-20 00:00:00.000").toInstant());
			to1 = Timestamp.from(sdf.parse("2022-10-20 00:00:00.000").toInstant());
			assertTrue(TimeUtil.isSameDay(from1, to1), "Invalid isSameDay validation");
			
			from1 = Timestamp.from(sdf.parse("2022-10-20 01:00:00.000").toInstant());
			to1 = Timestamp.from(sdf.parse("2022-10-24 01:00:00.000").toInstant());
			assertFalse(TimeUtil.isSameHour(from1, to1), "Invalid isSameHour validation");
			
			to1 = Timestamp.from(sdf.parse("2022-10-20 02:00:00.000").toInstant());
			assertFalse(TimeUtil.isSameHour(from1, to1), "Invalid isSameHour validation");
			
			to1 = Timestamp.from(sdf.parse("2022-10-20 01:00:00.000").toInstant());
			assertTrue(TimeUtil.isSameHour(from1, to1), "Invalid isSameHour validation");
			
			//is all day
			from1 = Timestamp.from(sdf.parse("2022-10-20 00:00:00.000").toInstant());
			to1 = Timestamp.from(sdf.parse("2022-10-20 00:00:00.000").toInstant());
			assertFalse(TimeUtil.isAllDay(from1, to1), "Invalid isAllDay validation");
			
			to1 = Timestamp.from(sdf.parse("2022-10-21 00:00:00.000").toInstant());
			assertTrue(TimeUtil.isAllDay(from1, to1), "Invalid isAllDay validation");
			
			//isvalid
			from1 = TimeUtil.getDay(System.currentTimeMillis());
			to1 = TimeUtil.addDays(from1, 1);
			assertTrue(TimeUtil.isValid(from1, to1), "Invalid isValid validation");
			
			from1 = TimeUtil.addDays(from1, -2);
			to1 = TimeUtil.addDays(from1, 1);
			assertFalse(TimeUtil.isValid(from1, to1), "Invalid isValid validation");
			
			Timestamp test1 = TimeUtil.addDays(to1, 1);
			assertFalse(TimeUtil.isValid(from1, to1, test1), "Invalid isValid validation");
			
			test1 = TimeUtil.addDays(from1, 1);
			to1 = TimeUtil.addDays(from1, 1);
			assertTrue(TimeUtil.isValid(from1, to1, test1), "Invalid isValid validation");
			
			to1 = TimeUtil.addDays(to1, 1);
			assertTrue(TimeUtil.isValid(from1, to1, test1), "Invalid isValid validation");
		} catch (ParseException e) {
			fail(e);
		}
	}
	
	@Test
	public void testNonBusinessDays() {
		Calendar cal = TimeUtil.getToday();
		cal.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY);
		Timestamp from = new Timestamp(cal.getTimeInMillis());
		cal.set(Calendar.DAY_OF_WEEK, Calendar.FRIDAY);
		Timestamp to = new Timestamp(cal.getTimeInMillis());
		//make sure no non business days records
		DB.executeUpdateEx("DELETE FROM C_NonBusinessDay WHERE AD_Client_ID=? AND Date1 BETWEEN ? AND ?", new Object[] {getAD_Client_ID(), from, to}, getTrxName());
		
		//test add
		cal.set(Calendar.DAY_OF_WEEK, Calendar.WEDNESDAY);
		Timestamp expected = new Timestamp(cal.getTimeInMillis());
		assertEquals(expected, TimeUtil.addOnlyBusinessDays(from, 2, getAD_Client_ID(), getTrxName()));
		
		X_C_NonBusinessDay nbd = new X_C_NonBusinessDay(Env.getCtx(), 0, getTrxName());
		nbd.setName("testNonBusinessDays1");
		cal.set(Calendar.DAY_OF_WEEK, Calendar.TUESDAY);
		nbd.setDate1(new Timestamp(cal.getTimeInMillis()));
		nbd.setC_Calendar_ID(DictionaryIDs.C_Calendar.GARDENWORLD_CALENDAR.id);
		nbd.saveEx();
		cal.set(Calendar.DAY_OF_WEEK, Calendar.THURSDAY);
		expected = new Timestamp(cal.getTimeInMillis());
		assertEquals(expected, TimeUtil.addOnlyBusinessDays(from, 2, getAD_Client_ID(), getTrxName()));
		
		//get business days
		to = expected;
		assertEquals(2, TimeUtil.getBusinessDaysBetween(from, to, getAD_Client_ID(), getTrxName()));
		assertEquals(3, TimeUtil.getBusinessDaysBetween(from, to, getAD_Client_ID(), true, getTrxName()));
		nbd.deleteEx(true);
		assertEquals(3, TimeUtil.getBusinessDaysBetween(from, to, getAD_Client_ID(), getTrxName()));
		assertEquals(4, TimeUtil.getBusinessDaysBetween(from, to, getAD_Client_ID(), true, getTrxName()));
	}

	/** Equal endpoints count a single weekday only when the end is included. */
	@Test
	public void testBusinessDaysBetweenEqualEndpoints() {
		Timestamp monday = Timestamp.valueOf("2030-12-30 00:00:00");
		Timestamp noon = Timestamp.valueOf("2030-12-30 12:00:00");
		Timestamp saturday = Timestamp.valueOf("2031-01-04 00:00:00");
		Timestamp sunday = Timestamp.valueOf("2031-01-05 00:00:00");
		int client = getAD_Client_ID();
		String trx = getTrxName();

		assertEquals(0, TimeUtil.getBusinessDaysBetween(monday, monday, client, trx));
		assertEquals(0, TimeUtil.getBusinessDaysBetween(monday, monday, client, false, trx));
		assertEquals(0, TimeUtil.getBusinessDaysBetween(saturday, saturday, client, true, trx));
		assertEquals(0, TimeUtil.getBusinessDaysBetween(sunday, sunday, client, true, trx));
		assertEquals(1, TimeUtil.getBusinessDaysBetween(monday, monday, client, true, trx));
		assertEquals(1, TimeUtil.getBusinessDaysBetween(noon, noon, client, SystemIDs.COUNTRY_US, true, trx));
	}

	/** Cover a year boundary, weekends and the existing sign convention. */
	@Test
	public void testBusinessDaysBetweenRanges() {
		Timestamp monday = Timestamp.valueOf("2030-12-30 00:00:00");
		Timestamp noon = Timestamp.valueOf("2030-12-30 12:00:00");
		Timestamp friday = Timestamp.valueOf("2031-01-03 00:00:00");
		Timestamp nextMonday = Timestamp.valueOf("2031-01-06 00:00:00");
		int client = getAD_Client_ID();
		String trx = getTrxName();

		assertEquals(4, TimeUtil.getBusinessDaysBetween(monday, friday, client, false, trx));
		assertEquals(5, TimeUtil.getBusinessDaysBetween(monday, friday, client, true, trx));
		assertEquals(1, TimeUtil.getBusinessDaysBetween(friday, nextMonday, client, false, trx));
		assertEquals(2, TimeUtil.getBusinessDaysBetween(friday, nextMonday, client, true, trx));
		assertEquals(-4, TimeUtil.getBusinessDaysBetween(friday, monday, client, false, trx));
		assertEquals(-5, TimeUtil.getBusinessDaysBetween(friday, monday, client, true, trx));
		assertEquals(0, TimeUtil.getBusinessDaysBetween(monday, noon, client, false, trx));
		assertEquals(1, TimeUtil.getBusinessDaysBetween(monday, noon, client, true, trx));
	}

	/** Include only active holidays applicable to the requested country. */
	@Test
	public void testBusinessDaysBetweenHolidays() {
		Timestamp monday = Timestamp.valueOf("2030-12-30 00:00:00");
		Timestamp noon = Timestamp.valueOf("2030-12-30 12:00:00");
		Timestamp tuesday = Timestamp.valueOf("2030-12-31 00:00:00");
		Timestamp wednesday = Timestamp.valueOf("2031-01-01 00:00:00");
		Timestamp thursday = Timestamp.valueOf("2031-01-02 00:00:00");
		Timestamp friday = Timestamp.valueOf("2031-01-03 00:00:00");
		int client = getAD_Client_ID();
		String trx = getTrxName();

		createHoliday(monday, 0, true);
		createHoliday(wednesday, SystemIDs.COUNTRY_US, true);
		createHoliday(thursday, 0, false);
		createHoliday(friday, 0, true);

		assertEquals(0, TimeUtil.getBusinessDaysBetween(monday, monday, client, true, trx));
		assertEquals(0, TimeUtil.getBusinessDaysBetween(noon, noon, client, true, trx));
		assertEquals(1, TimeUtil.getBusinessDaysBetween(monday, tuesday, client, true, trx));
		assertEquals(1, TimeUtil.getBusinessDaysBetween(thursday, friday, client, false, trx));
		assertEquals(1, TimeUtil.getBusinessDaysBetween(thursday, friday, client, true, trx));
		assertEquals(2, TimeUtil.getBusinessDaysBetween(tuesday, thursday, client, SystemIDs.COUNTRY_US, true, trx));
		assertEquals(3, TimeUtil.getBusinessDaysBetween(tuesday, thursday, client, SystemIDs.COUNTRY_JAPAN, true, trx));
		assertEquals(0, TimeUtil.getBusinessDaysBetween(wednesday, wednesday, client, SystemIDs.COUNTRY_US, true, trx));
		assertEquals(1, TimeUtil.getBusinessDaysBetween(wednesday, wednesday, client, SystemIDs.COUNTRY_JAPAN, true, trx));
	}

	/** Holiday lookup must use the same calendar days as the counting loop. */
	@Test
	public void testBusinessDaysBetweenPartialFirstDay() {
		Timestamp monday = Timestamp.valueOf("2030-12-30 00:00:00");
		Timestamp noon = Timestamp.valueOf("2030-12-30 12:00:00");
		Timestamp tuesday = Timestamp.valueOf("2030-12-31 00:00:00");
		int client = getAD_Client_ID();
		String trx = getTrxName();

		assertEquals(1, TimeUtil.getBusinessDaysBetween(noon, tuesday, client, false, trx));
		createHoliday(monday, 0, true);
		assertEquals(0, TimeUtil.getBusinessDaysBetween(monday, tuesday, client, false, trx));
		assertEquals(0, TimeUtil.getBusinessDaysBetween(noon, tuesday, client, false, trx));
		assertEquals(1, TimeUtil.getBusinessDaysBetween(noon, tuesday, client, true, trx));
		assertEquals(-1, TimeUtil.getBusinessDaysBetween(tuesday, noon, client, true, trx));
		assertEquals(0, TimeUtil.getBusinessDaysBetween(noon, monday, client, true, trx));
	}

	/** Both endpoints can be holidays, even if the end is excluded. */
	@Test
	public void testBusinessDaysBetweenTwoHolidays() {
		Timestamp monday = Timestamp.valueOf("2030-12-30 00:00:00");
		Timestamp friday = Timestamp.valueOf("2031-01-03 00:00:00");
		int client = getAD_Client_ID();
		String trx = getTrxName();

		createHoliday(monday, 0, true);
		assertEquals(4, TimeUtil.getBusinessDaysBetween(monday, friday, client, true, trx));
		createHoliday(friday, 0, true);
		assertEquals(3, TimeUtil.getBusinessDaysBetween(monday, friday, client, true, trx));
		assertEquals(3, TimeUtil.getBusinessDaysBetween(monday, friday, client, false, trx));
		assertEquals(-3, TimeUtil.getBusinessDaysBetween(friday, monday, client, true, trx));
	}

	/** Apply all matching holidays, regardless of their order or country scope. */
	@Test
	public void testBusinessDaysBetweenMultipleCountryHolidays() {
		Timestamp monday = Timestamp.valueOf("2030-12-30 00:00:00");
		Timestamp friday = Timestamp.valueOf("2031-01-03 00:00:00");
		int client = getAD_Client_ID();
		String trx = getTrxName();

		createHoliday(Timestamp.valueOf("2031-01-02 00:00:00"), SystemIDs.COUNTRY_US, true);
		createHoliday(Timestamp.valueOf("2031-01-01 00:00:00"), 0, false);
		createHoliday(Timestamp.valueOf("2030-12-31 00:00:00"), 0, true);
		assertEquals(4, TimeUtil.getBusinessDaysBetween(monday, friday, client, SystemIDs.COUNTRY_JAPAN, true, trx));
		assertEquals(3, TimeUtil.getBusinessDaysBetween(monday, friday, client, SystemIDs.COUNTRY_US, true, trx));
		assertEquals(2, TimeUtil.getBusinessDaysBetween(monday, friday, client, SystemIDs.COUNTRY_US, false, trx));
	}

	/** Santiago skipped midnight on Sunday, September 7, 2025. Monday must still be included. */
	@Test
	public void testBusinessDaysBetweenInclusiveEndAfterMidnightGap() {
		inSantiagoTimeZone(() -> {
			Timestamp friday = Timestamp.valueOf("2025-09-05 00:00:00");
			Timestamp monday = Timestamp.valueOf("2025-09-08 00:00:00");
			int client = getAD_Client_ID();
			String trx = getTrxName();

			assertEquals(1, TimeUtil.getBusinessDaysBetween(friday, monday, client, false, trx));
			assertEquals(2, TimeUtil.getBusinessDaysBetween(friday, monday, client, true, trx));
			assertEquals(-2, TimeUtil.getBusinessDaysBetween(monday, friday, client, true, trx));
		});
	}

	/** A holiday at midnight must match even after a day that started at 01:00. */
	@Test
	public void testBusinessDaysBetweenHolidayAfterMidnightGap() {
		inSantiagoTimeZone(() -> {
			Timestamp friday = Timestamp.valueOf("2025-09-05 00:00:00");
			Timestamp monday = Timestamp.valueOf("2025-09-08 00:00:00");
			Timestamp tuesday = Timestamp.valueOf("2025-09-09 00:00:00");
			int client = getAD_Client_ID();
			String trx = getTrxName();

			assertEquals(2, TimeUtil.getBusinessDaysBetween(friday, tuesday, client, false, trx));
			createHoliday(monday, 0, true);
			assertEquals(1, TimeUtil.getBusinessDaysBetween(friday, tuesday, client, false, trx));
			assertEquals(2, TimeUtil.getBusinessDaysBetween(friday, tuesday, client, true, trx));
		});
	}

	private void inSantiagoTimeZone(Runnable test) {
		TimeZone original = TimeZone.getDefault();
		try {
			TimeZone.setDefault(TimeZone.getTimeZone("America/Santiago"));
			test.run();
		} finally {
			TimeZone.setDefault(original);
		}
	}

	private void createHoliday(Timestamp date, int countryID, boolean active) {
		X_C_NonBusinessDay holiday = new X_C_NonBusinessDay(Env.getCtx(), 0, getTrxName());
		holiday.setC_Calendar_ID(DictionaryIDs.C_Calendar.GARDENWORLD_CALENDAR.id);
		holiday.setName("TimeUtilAudit " + date);
		holiday.setDate1(date);
		holiday.setC_Country_ID(countryID);
		holiday.setIsActive(active);
		holiday.saveEx();
	}
}

