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
 * - devCoffee                                                         *
 **********************************************************************/
package org.compiere.util;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Value of a {@link DisplayType#ChosenMultipleSelectionSearchEditable} field.
 * <p>
 * Format: <code>ID[Column1:Value1,Column2:Value2];ID;ID[Column1:Value1]</code>
 * <ul>
 * <li>records are separated by <code>;</code> (a <code>,</code> outside of brackets is also accepted when parsing,
 * to read values in the plain <code>ID,ID,ID</code> format);</li>
 * <li>each record is the ID, optionally followed by <code>[...]</code> with the <code>ColumnName:Value</code>
 * pairs of the edited columns, separated by <code>,</code>;</li>
 * <li>null values are not written; a record without values is just the ID;</li>
 * <li>the characters <code>\ ; , [ ] :</code> inside column names and values are prefixed by <code>\</code>;</li>
 * <li>numbers are written with <code>.</code> as decimal separator and without grouping, dates as
 * <code>yyyy-MM-dd</code> (or <code>yyyy-MM-dd HH:mm:ss</code> when there is a time part), booleans as
 * <code>Y</code>/<code>N</code>, lists by their Value and lookups by their ID.</li>
 * </ul>
 * Process fields annotated with {@link org.adempiere.base.annotation.ParameterEditable} receive the value
 * already parsed (see {@link #toParameterMap()}).
 */
public class EditableMultiSelection
{
	private static final String RESERVED_CHARS = "\\;,[]:";
	private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd");
	private static final DateTimeFormatter DATE_TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

	/** Record ID -&gt; (column name -&gt; formatted value), in selection order */
	private final LinkedHashMap<Integer, LinkedHashMap<String, String>> records = new LinkedHashMap<>();

	/**
	 * Create an empty selection
	 */
	public EditableMultiSelection()
	{
	}

	/**
	 * Parse a text value
	 * @param value text in the format of this class (null or empty results in an empty selection)
	 * @return parsed selection
	 * @throws IllegalArgumentException if the text is malformed
	 */
	public static EditableMultiSelection parse(String value)
	{
		EditableMultiSelection selection = new EditableMultiSelection();
		if (!Util.isEmpty(value, true))
			new Parser(value, selection).parse();
		return selection;
	}

	/**
	 * Add or replace a record, keeping its position if it is already selected.
	 * @param id record ID
	 * @param valuesByColumn values of the edited columns (null values are ignored), can be null
	 */
	public void add(int id, Map<String, ?> valuesByColumn)
	{
		LinkedHashMap<String, String> values = new LinkedHashMap<>();
		if (valuesByColumn != null)
		{
			for (Map.Entry<String, ?> column : valuesByColumn.entrySet())
			{
				String formattedValue = formatValue(column.getValue());
				if (formattedValue != null)
					values.put(column.getKey(), formattedValue);
			}
		}
		records.put(id, values);
	}

	/**
	 * Get selected record IDs
	 * @return IDs in selection order
	 */
	public List<Integer> getIDs()
	{
		return new ArrayList<>(records.keySet());
	}

	/**
	 * Get the edited values of a record
	 * @param id record ID
	 * @return column name -&gt; formatted value (empty if the ID is not selected)
	 */
	public Map<String, String> getValues(int id)
	{
		LinkedHashMap<String, String> values = records.get(id);
		return values != null ? Collections.unmodifiableMap(values) : Collections.emptyMap();
	}

	/**
	 * Get the value set into process fields annotated with {@link org.adempiere.base.annotation.ParameterEditable}.
	 * @return record ID (as text) -&gt; (column name -&gt; formatted value), in selection order
	 */
	public Map<String, Map<String, String>> toParameterMap()
	{
		LinkedHashMap<String, Map<String, String>> parameterMap = new LinkedHashMap<>();
		for (Map.Entry<Integer, LinkedHashMap<String, String>> record : records.entrySet())
			parameterMap.put(String.valueOf(record.getKey()), new LinkedHashMap<>(record.getValue()));
		return parameterMap;
	}

	/**
	 * Format the selection
	 * @return text in the format of this class, or null if the selection is empty
	 */
	public String format()
	{
		if (records.isEmpty())
			return null;
		StringBuilder text = new StringBuilder();
		for (Map.Entry<Integer, LinkedHashMap<String, String>> record : records.entrySet())
		{
			if (text.length() > 0)
				text.append(';');
			text.append(record.getKey());
			if (record.getValue().isEmpty())
				continue;
			text.append('[');
			boolean firstColumn = true;
			for (Map.Entry<String, String> column : record.getValue().entrySet())
			{
				if (!firstColumn)
					text.append(',');
				firstColumn = false;
				text.append(escape(column.getKey()))
					.append(':')
					.append(escape(column.getValue()));
			}
			text.append(']');
		}
		return text.toString();
	}

	@Override
	public String toString()
	{
		String text = format();
		return text != null ? text : "";
	}

	/**
	 * Convert a cell value to its stored text (not escaped)
	 * @param value
	 * @return text, or null if value is null
	 */
	private static String formatValue(Object value)
	{
		if (value == null)
			return null;
		if (value instanceof Boolean)
			return ((Boolean) value).booleanValue() ? "Y" : "N";
		if (value instanceof BigDecimal)
			return ((BigDecimal) value).stripTrailingZeros().toPlainString();
		if (value instanceof Double || value instanceof Float)
			return BigDecimal.valueOf(((Number) value).doubleValue()).stripTrailingZeros().toPlainString();
		if (value instanceof Number)
			return value.toString();
		if (value instanceof java.util.Date)
		{
			LocalDateTime dateTime = new Timestamp(((java.util.Date) value).getTime()).toLocalDateTime();
			if (dateTime.toLocalTime().equals(LocalTime.MIDNIGHT))
				return dateTime.format(DATE_FORMAT);
			return dateTime.format(DATE_TIME_FORMAT);
		}
		if (value instanceof KeyNamePair)
			return String.valueOf(((KeyNamePair) value).getKey());
		if (value instanceof NamePair)
			return ((NamePair) value).getID();
		return value.toString();
	}

	/**
	 * Escape reserved characters
	 * @param text
	 * @return text with <code>\</code> before each reserved character
	 */
	private static String escape(String text)
	{
		if (text == null)
			return "";
		StringBuilder escaped = new StringBuilder(text.length());
		for (int i = 0; i < text.length(); i++)
		{
			char c = text.charAt(i);
			if (RESERVED_CHARS.indexOf(c) >= 0)
				escaped.append('\\');
			escaped.append(c);
		}
		return escaped.toString();
	}

	/**
	 * Character by character parser, handling the escape character
	 */
	private static class Parser
	{
		private final String value;
		private final EditableMultiSelection selection;
		private final StringBuilder id = new StringBuilder();
		private final StringBuilder columnName = new StringBuilder();
		private final StringBuilder columnValue = new StringBuilder();
		private LinkedHashMap<String, String> columns = null;
		private boolean insideBrackets = false;
		private boolean readingColumnValue = false;
		/** index of the character being parsed */
		private int position = 0;

		private Parser(String value, EditableMultiSelection selection)
		{
			this.value = value;
			this.selection = selection;
		}

		private void parse()
		{
			for (position = 0; position < value.length(); position++)
			{
				char c = value.charAt(position);
				if (c == '\\')
				{
					if (position + 1 >= value.length())
						throw error("escape at end of text");
					c = value.charAt(++position);
					if (!insideBrackets)
						throw error("escape outside of brackets");
					currentColumnText().append(c);
				}
				else if (insideBrackets)
					parseInsideBrackets(c);
				else
					parseOutsideBrackets(c);
			}
			if (insideBrackets)
				throw error("bracket not closed");
			endRecord();
		}

		private void parseOutsideBrackets(char c)
		{
			if (c == ';' || c == ',')
				endRecord();
			else if (c == '[')
			{
				if (columns != null)
					throw error("record with more than one column block");
				columns = new LinkedHashMap<>();
				insideBrackets = true;
			}
			else if (columns != null)
			{
				if (!Character.isWhitespace(c))
					throw error("text after ']'");
			}
			else
				id.append(c);
		}

		private void parseInsideBrackets(char c)
		{
			if (c == ']')
			{
				endColumn();
				insideBrackets = false;
			}
			else if (c == ',')
				endColumn();
			else if (c == ':' && !readingColumnValue)
				readingColumnValue = true;
			else
				currentColumnText().append(c);
		}

		private StringBuilder currentColumnText()
		{
			return readingColumnValue ? columnValue : columnName;
		}

		private void endColumn()
		{
			String name = columnName.toString().trim();
			if (!readingColumnValue)
			{
				if (name.length() > 0)
					throw error("column without ':'");
			}
			else
			{
				if (name.length() == 0)
					throw error("value without column name");
				columns.put(name, columnValue.toString());
			}
			columnName.setLength(0);
			columnValue.setLength(0);
			readingColumnValue = false;
		}

		private void endRecord()
		{
			String idText = id.toString().trim();
			if (idText.startsWith("\"") && idText.endsWith("\"") && idText.length() > 1)
				idText = idText.substring(1, idText.length() - 1).trim();
			if (idText.length() == 0)
			{
				if (columns != null)
					throw error("columns without ID");
			}
			else
			{
				int recordId;
				try
				{
					recordId = Integer.parseInt(idText);
				}
				catch (NumberFormatException e)
				{
					throw error("invalid ID");
				}
				LinkedHashMap<String, String> values = selection.records.get(recordId);
				if (values == null)
				{
					values = new LinkedHashMap<>();
					selection.records.put(recordId, values);
				}
				if (columns != null)
					values.putAll(columns);
			}
			id.setLength(0);
			columns = null;
		}

		/**
		 * The parsed value is not included in the message, as it can contain data typed by the user
		 * @param reason
		 * @return exception with the reason and the position of the error
		 */
		private IllegalArgumentException error(String reason)
		{
			return new IllegalArgumentException("Invalid editable multiple selection (" + reason + ") at position " + position);
		}
	}
}
