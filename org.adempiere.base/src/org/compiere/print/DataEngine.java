/******************************************************************************
 * Product: Adempiere ERP & CRM Smart Business Solution                       *
 * Copyright (C) 1999-2006 ComPiere, Inc. All Rights Reserved.                *
 * This program is free software; you can redistribute it and/or modify it    *
 * under the terms version 2 of the GNU General Public License as published   *
 * by the Free Software Foundation. This program is distributed in the hope   *
 * that it will be useful, but WITHOUT ANY WARRANTY; without even the implied *
 * warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.           *
 * See the GNU General Public License for more details.                       *
 * You should have received a copy of the GNU General Public License along    *
 * with this program; if not, write to the Free Software Foundation, Inc.,    *
 * 59 Temple Place, Suite 330, Boston, MA 02111-1307 USA.                     *
 * For the text or an alternative of this public license, you may reach us    *
 * ComPiere, Inc., 2620 Augustine Dr. #245, Santa Clara, CA 95054, USA        *
 * or via info@compiere.org or http://www.compiere.org/license.html           *
 *****************************************************************************/
package org.compiere.print;

import java.io.Serializable;
import java.math.BigDecimal;
import java.sql.Clob;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Savepoint;
import java.sql.Timestamp;
import java.text.DecimalFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;
import java.util.Set;
import java.util.logging.Level;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.adempiere.exceptions.AdempiereException;
import org.compiere.model.AccessSqlParser.TableInfo;
import org.compiere.model.InfoColumnVO;
import org.compiere.model.MColumn;
import org.compiere.model.MInfoWindow;
import org.compiere.model.MLookupFactory;
import org.compiere.model.MQuery;
import org.compiere.model.MReportView;
import org.compiere.model.MRole;
import org.compiere.model.MSysConfig;
import org.compiere.model.MTable;
import org.compiere.model.MUserDefInfo;
import org.compiere.model.PO;
import org.compiere.model.SystemIDs;
import org.compiere.util.CLogMgt;
import org.compiere.util.CLogger;
import org.compiere.util.DB;
import org.compiere.util.DisplayType;
import org.compiere.util.Env;
import org.compiere.util.Ini;
import org.compiere.util.KeyNamePair;
import org.compiere.util.Language;
import org.compiere.util.Msg;
import org.compiere.util.Trx;
import org.compiere.util.Util;
import org.compiere.util.ValueNamePair;
import org.idempiere.db.util.SQLFragment;

import bsh.EvalError;
import bsh.Interpreter;

/**
 * Data Engine.<br/>
 * Creates SQL and loads data into PrintData (including totals/etc).
 *
 * @author 	Jorg Janke
 * @version 	$Id: DataEngine.java,v 1.3 2006/07/30 00:53:02 jjanke Exp $
 * 
 * @author Teo Sarca, SC ARHIPAC SERVICE SRL
 * 				<li>BF [ 1761891 ] Included print format with report view attached issue
 * 				<li>BF [ 1807368 ] DataEngine does not close DB connection
 * 				<li>BF [ 2549128 ] Report View Column not working at all
 * 				<li>BF [ 2865545 ] Error if not all parts of multikey are lookups
 * 					https://sourceforge.net/p/adempiere/bugs/2120/
 * @author Teo Sarca, teo.sarca@gmail.com
 * 				<li>BF [ 2876268 ] DataEngine: error on text long fields
 * 					https://sourceforge.net/p/adempiere/bugs/2169/
 * @author victor.perez@e-evolution.com 
 *				<li>FR [ 2011569 ] Implementing new Summary flag in Report View  https://sourceforge.net/p/adempiere/feature-requests/478/
 * @author Paul Bowden (phib)
 * 				<li> BF 2908435 Virtual columns with lookup reference types can't be printed
 *                   https://sourceforge.net/p/adempiere/bugs/2246/
 * @contributor  Fernandinho (FAIRE)
 *  				- http://jira.idempiere.com/browse/IDEMPIERE-153
 */
public class DataEngine
{
	/**
	 *	Constructor
	 *	@param language Language of the data (for translation)
	 */
	public DataEngine (Language language)
	{
		this(language, null, 0);
	}	//	DataEngine
	
	/**
	 * Constructor
	 * @param language
	 * @param trxName
	 */
	public DataEngine (Language language, String trxName){
		this(language,trxName,0);
	}
	/**
	 *	Constructor
	 *	@param language Language of the data (for translation)
	 *	@param trxName
	 *	@param windowNo
	 */
	public DataEngine (Language language, String trxName, int windowNo){
		if (language != null)
			m_language = language;
		m_trxName = trxName;
		m_windowNo = windowNo;
	}	//	DataEngine

	/**	Logger							*/
	private static CLogger	log = CLogger.getCLogger (DataEngine.class);

	/**	Synonym							*/
	private	String			m_synonym = "A";

	/**	Default Language				*/
	private Language		m_language = Language.getLoginLanguage();
	/** Break & Column Functions		*/
	private PrintDataGroup 	m_group = new PrintDataGroup();
	/**	Start Time						*/
	private long			m_startTime = System.currentTimeMillis();
	/** Running Total after .. lines	*/
	private int				m_runningTotalLines = -1;
	/** Print String					*/
	@SuppressWarnings("unused")
	private String			m_runningTotalString = null;
	/** TrxName String					*/
	private String			m_trxName = null;
	/** Report Summary FR [ 2011569 ]**/ 
	private boolean 		m_summary = false;
	/** Key Indicator in Report			*/
	public static final String KEY = "*";
	/** Window No 						*/
	private int				m_windowNo = 0;

	private Map<Object, Object> m_summarized = new HashMap<Object, Object>();

	public static final int DEFAULT_REPORT_LOAD_TIMEOUT_IN_SECONDS = 120;

	public static final int DEFAULT_GLOBAL_MAX_REPORT_RECORDS = 100000;

	/**
	 * 	Load Data
	 *
	 * 	@param format print format
	 * 	@param query query
	 * 	@param ctx context
	 * 	@return PrintData or null
	 */
	public PrintData getPrintData (Properties ctx, MPrintFormat format, MQuery query)
	{
		return getPrintData(ctx, format, query, false);
	}
	
	/**
	 * 	Load Data
	 *
	 * 	@param format print format
	 * 	@param query query
	 * 	@param ctx context
	 *  @param summary
	 * 	@return PrintData or null
	 */
	public PrintData getPrintData (Properties ctx, MPrintFormat format, MQuery query, boolean summary)
	{
		return getPrintData(ctx, format, query, summary, null);
	}

	/**
	 * 	Load Data with optional Info Window inner WHERE filter
	 *
	 * 	@param ctx context
	 * 	@param format print format
	 * 	@param query query
	 * 	@param summary summary flag
	 * 	@param infoWindowFilter optional inner WHERE filter (with bound parameters) for Info Window Print Formats
	 * 	@return PrintData or null
	 */
	public PrintData getPrintData (Properties ctx, MPrintFormat format, MQuery query, boolean summary, SQLFragment infoWindowFilter)
	{
		MQuery queryCopy = query.deepCopy();

		/** Report Summary FR [ 2011569 ]**/ 
		m_summary = summary; 

		if (format == null)
			throw new IllegalStateException ("No print format");

		 if (format.getJasperProcess_ID() > 0)
			 return null;

		if (format.getAD_InfoWindow_ID() > 0)
		{
			PrintData pd = getInfoWindowPrintDataInfo(ctx, format, queryCopy, format.getName(), infoWindowFilter);
			if (pd == null)
				return null;
			loadPrintData(pd, format);
			return pd;
		}

		String tableName = null;
		String reportName = format.getName();
		//
		if (format.getAD_ReportView_ID() != 0)
		{
			StringBuilder sql = new StringBuilder("SELECT t.AD_Table_ID, t.TableName, rv.Name, rv.WhereClause ")
				.append("FROM AD_Table t")
				.append(" INNER JOIN AD_ReportView rv ON (t.AD_Table_ID=rv.AD_Table_ID) ")
				.append("WHERE rv.AD_ReportView_ID=?");	//	1
			PreparedStatement pstmt = null;
			ResultSet rs = null;
			try
			{				
				pstmt = DB.prepareStatement(sql.toString(), m_trxName);
				pstmt.setInt(1, format.getAD_ReportView_ID());
				rs = pstmt.executeQuery();
				if (rs.next())
				{
					tableName = rs.getString(2);  	//	TableName
					reportName = rs.getString(3);
					// Add WhereClause restriction from AD_ReportView - teo_sarca BF [ 1761891 ]
					String whereClause = rs.getString(4);
					if (!Util.isEmpty(whereClause)) {
						whereClause = "(" + whereClause + ")";  // IDEMPIERE-2597
						if (whereClause.indexOf("@") == -1) {
							queryCopy.addRestriction(new SQLFragment(whereClause));
						} else { // replace context variables
							queryCopy.addRestriction(new SQLFragment(Env.parseContext(ctx, m_windowNo, whereClause.toString(), false, true)));
						}
					}
				}
			}
			catch (SQLException e)
			{
				log.log(Level.SEVERE, sql.toString(), e);
				return null;
			}
			finally
			{
				DB.close(rs, pstmt);
				rs = null; pstmt = null;
			}
		}
		else
		{
			tableName = MTable.getTableName(ctx, format.getAD_Table_ID());
		}
		if (tableName == null)
		{
			log.log(Level.SEVERE, "Not found Format=" + format);
			return null;
		}
		if (format.isTranslationView() && tableName.toLowerCase().endsWith("_v"))	//	_vt not just _v
		{
			boolean hasVT = DB.isTableOrViewExists(tableName+"t");
			if (hasVT)
			{
				tableName += "t";
				format.setTranslationViewQuery (queryCopy);
			}
		}		
		//
		PrintData pd = getPrintDataInfo (ctx, format, queryCopy, reportName, tableName);
		if (pd == null)
			return null;
		loadPrintData(pd, format);
		return pd;
	}	//	getPrintData
	
	/**
	 * 	Construct Load Data SQL and create new PrintData instance
	 *
	 * 	@param ctx context
	 * 	@param format print format
	 * 	@param query query
	 *  @param reportName report name
	 *  @param tableName table name
	 * 	@return PrintData or null
	 */
	private PrintData getPrintDataInfo (Properties ctx, MPrintFormat format, MQuery query,
		String reportName, String tableName)
	{
		m_startTime = System.currentTimeMillis();
		if (log.isLoggable(Level.INFO)) log.info(reportName + " - " + m_language.getAD_Language());
		if (log.isLoggable(Level.FINE))
		{
			log.fine("TableName=" + tableName + ", Query=" + query);
			log.fine("Format=" + format);
		}
		ArrayList<PrintDataColumn> columns = new ArrayList<PrintDataColumn>();
		m_group = new PrintDataGroup();

		//	Order Columns (identified by non zero/null SortNo)
		int[] orderAD_Column_IDs = format.getOrderAD_Column_IDs();
		ArrayList<String> orderColumns = new ArrayList<String>(orderAD_Column_IDs.length);
		for (int i = 0; i < orderAD_Column_IDs.length; i++)
		{
			if (log.isLoggable(Level.FINEST)) log.finest("Order AD_Column_ID=" + orderAD_Column_IDs[i]);
			orderColumns.add("");		//	initial value overwritten with fully qualified name
		}

		//	Direct SQL w/o Reference Info
		StringBuilder sqlSELECT = new StringBuilder("SELECT ");
		StringBuilder sqlFROM = new StringBuilder(" FROM ").append(tableName);
		ArrayList<String> groupByColumns = new ArrayList<String>();
		//
		boolean IsGroupedBy = false;
		//
		StringBuilder sql = new StringBuilder("SELECT c.AD_Column_ID,c.ColumnName,")				//	1..2
			.append("c.AD_Reference_ID,c.AD_Reference_Value_ID,")				//	3..4
			.append("c.FieldLength,c.IsMandatory,c.IsKey,c.IsParent,")			//	5..8
			.append("COALESCE(rvc.IsGroupFunction,'N'),rvc.FunctionColumn,")	//	9..10
			.append("pfi.IsGroupBy,pfi.IsSummarized,pfi.IsAveraged,pfi.IsCounted, ")	//	11..14
			.append("pfi.IsPrinted,pfi.SortNo,pfi.IsPageBreak, ")				//	15..17
			.append("pfi.IsMinCalc,pfi.IsMaxCalc, ")							//	18..19
			.append("pfi.isRunningTotal,pfi.RunningTotalLines, ")				//	20..21
			.append("pfi.IsVarianceCalc, pfi.IsDeviationCalc, ")				//	22..23
			.append("c.ColumnSQL, COALESCE(pfi.FormatPattern, c.FormatPattern) ")		//	24, 25
			//BEGIN http://jira.idempiere.com/browse/IDEMPIERE-153
			/** START DEVCOFFEE: script column **/
			.append(" , pfi.isDesc, pfi.Script, pfi.Name, pfi.AD_PrintFormatItem_ID, pfi.PrintFormatType ") // 26..30
			//END
			.append("FROM AD_PrintFormat pf")
			.append(" INNER JOIN AD_PrintFormatItem pfi ON (pf.AD_PrintFormat_ID=pfi.AD_PrintFormat_ID)")
			.append(" LEFT JOIN AD_Column c ON (pfi.AD_Column_ID=c.AD_Column_ID)")
			.append(" LEFT OUTER JOIN AD_ReportView_Col rvc ON (pf.AD_ReportView_ID=rvc.AD_ReportView_ID AND c.AD_Column_ID=rvc.AD_Column_ID) ")
			.append("WHERE pf.AD_PrintFormat_ID=?")					//	#1
			.append(" AND pfi.IsActive='Y' AND (pfi.IsPrinted='Y' OR c.IsKey='Y' OR pfi.SortNo > 0 ")
			.append(" OR EXISTS(select 1 from AD_PrintFormatItem x where x.AD_PrintFormat_ID=pf.AD_PrintFormat_ID and x.DisplayLogic is not null and ")
			.append("(x.DisplayLogic Like '%@'||c.ColumnName||'@%' OR x.DisplayLogic Like '%@'||c.ColumnName||':%@%' OR x.DisplayLogic Like '%@'||c.ColumnName||'.%@%'))) ")
			.append(" AND pfi.PrintFormatType IN ("
				+ DB.TO_STRING(MPrintFormatItem.PRINTFORMATTYPE_Field)
				+ ","
				+ DB.TO_STRING(MPrintFormatItem.PRINTFORMATTYPE_Image)
				+ ","
				+ DB.TO_STRING(MPrintFormatItem.PRINTFORMATTYPE_PrintFormat)
				+ "," 
				+ DB.TO_STRING(MPrintFormatItem.PRINTFORMATTYPE_Script) 
				+ ") ")
			.append(" ORDER BY pfi.IsPrinted DESC, pfi.SeqNo");			//	Functions are put in first column
		PreparedStatement pstmt = null;
		ResultSet rs = null;
		try
		{
			pstmt = DB.prepareStatement(sql.toString(), m_trxName);
			pstmt.setInt(1, format.get_ID());
			rs = pstmt.executeQuery();

			m_synonym = "A";		//	synonym
			
			// init regular object to replace table name in virtual column
			String orgTable = null;
			Pattern regTranslateTable = null; 
			if (tableName.toLowerCase().endsWith("_vt")){
				orgTable = MTable.getTableName(ctx, format.getAD_Table_ID());
				regTranslateTable =  Pattern.compile("\\b" + orgTable + "\\b", Pattern.CASE_INSENSITIVE);
			}
			
			while (rs.next())
			{
				//	get Values from record
				int AD_Column_ID = rs.getInt(1);
				int AD_PrintFormatItem_ID = rs.getInt("AD_PrintFormatItem_ID");
				String ColumnName = rs.getString(2);
				String ColumnSQL = rs.getString(24);
				if (ColumnSQL != null && ColumnSQL.length() > 0 && ColumnSQL.startsWith(MColumn.VIRTUAL_SEARCH_COLUMN_PREFIX))
					ColumnSQL = ColumnSQL.substring(9);
				if (ColumnSQL != null && ColumnSQL.length() > 0 && ColumnSQL.startsWith(MColumn.VIRTUAL_UI_COLUMN_PREFIX))
					ColumnSQL = "NULL";
				if (ColumnSQL != null && ColumnSQL.contains("@"))
					ColumnSQL = Env.parseContext(Env.getCtx(), m_windowNo, ColumnSQL, false, true);
				if (ColumnSQL == null)
					ColumnSQL = "";
				else{
					// replace table with translate table IDEMPIERE-2234
					if (tableName.toLowerCase().endsWith("_vt")){
						ColumnSQL = regTranslateTable.matcher(ColumnSQL).replaceAll(tableName);
					}
				}
				int AD_Reference_ID = rs.getInt(3);
				int AD_Reference_Value_ID = rs.getInt(4);
				//  ColumnInfo
				int FieldLength = rs.getInt(5);
				boolean IsMandatory = "Y".equals(rs.getString(6));
				boolean IsKey = "Y".equals(rs.getString(7));
				//  SQL GroupBy
				boolean IsGroupFunction = "Y".equals(rs.getString(9));
				if (IsGroupFunction)
					IsGroupedBy = true;
				String FunctionColumn = rs.getString(10);
				if (FunctionColumn == null)
					FunctionColumn = "";
				//	Breaks/Column Functions
				if ("Y".equals(rs.getString(11)))
					m_group.addGroupColumn(AD_PrintFormatItem_ID);
				if ("Y".equals(rs.getString(12)))
					m_group.addFunction(AD_PrintFormatItem_ID, PrintDataFunction.F_SUM);
				if ("Y".equals(rs.getString(13)))
					m_group.addFunction(AD_PrintFormatItem_ID, PrintDataFunction.F_MEAN);
				if ("Y".equals(rs.getString(14)))
					m_group.addFunction(AD_PrintFormatItem_ID, PrintDataFunction.F_COUNT);
				if ("Y".equals(rs.getString(18)))	//	IsMinCalc
					m_group.addFunction(AD_PrintFormatItem_ID, PrintDataFunction.F_MIN);
				if ("Y".equals(rs.getString(19)))	//	IsMaxCalc
					m_group.addFunction(AD_PrintFormatItem_ID, PrintDataFunction.F_MAX);
				if ("Y".equals(rs.getString(22)))	//	IsVarianceCalc
					m_group.addFunction(AD_PrintFormatItem_ID, PrintDataFunction.F_VARIANCE);
				if ("Y".equals(rs.getString(23)))	//	IsDeviationCalc
					m_group.addFunction(AD_PrintFormatItem_ID, PrintDataFunction.F_DEVIATION);
				if ("Y".equals(rs.getString(20)))	//	isRunningTotal
					//	RunningTotalLines only once - use max
					m_runningTotalLines = Math.max(m_runningTotalLines, rs.getInt(21));	

				//	General Info
				boolean IsPrinted = "Y".equals(rs.getString(15));

				boolean isPageBreak = "Y".equals(rs.getString(17));
				
				String formatPattern = rs.getString(25);
				
				String printFormatType = rs.getString(30);
				
				//BEGIN http://jira.idempiere.com/browse/IDEMPIERE-153
				boolean isDesc = "Y".equals(rs.getString(26));
				//END
				/** START DEVCOFFEE: script column  **/
				String script = rs.getString(27);
				String pfiName = rs.getString(28);


				//	Fully qualified Table.Column for ordering
				String orderName = tableName + "." + ColumnName;
				String lookupSQL = orderName;
				PrintDataColumn pdc = null;

				//  -- Key --
				if (IsKey)
				{
					//	=>	Table.Column,
					sqlSELECT.append(tableName).append(".").append(ColumnName).append(",");
					groupByColumns.add(tableName+"."+ColumnName);
					pdc = new PrintDataColumn(AD_PrintFormatItem_ID, AD_Column_ID, ColumnName, AD_Reference_ID, FieldLength, KEY, isPageBreak);	//	KeyColumn
				}
				/** START DEVCOFFEE: script column  **/
				else if (ColumnName == null || script != null && !script.isEmpty())
				{
					//	=> (..) AS AName, Table.ID,
					if (script != null && !script.isEmpty())
					{
						if (script.startsWith(MColumn.VIRTUAL_UI_COLUMN_PREFIX))
						{
							script = "(" + script.replace(MColumn.VIRTUAL_UI_COLUMN_PREFIX, "").trim() + ")";
							script = Env.parseContext(Env.getCtx(), m_windowNo, script, false);
						}
						else
							script = "'@SCRIPT" + script + "'";
					}
					else
						script = "";

					if (ColumnName == null && script.isEmpty())
						continue;

					// IDEMPIERE-7316 NOTE:
					// here is OK to have String concatenation (potential SQL injection)
					// script is an advanced field that must be available just for IT, not for end users
					// it must be treated like part of the Dictionary - as a System field
					sqlSELECT.append(script).append(" AS \"").append(m_synonym).append(pfiName).append("\",")
					// Warning here: Oracle treats empty strings '' as NULL and the code below checks for wasNull on this column
					.append("' '").append(" AS \"").append(pfiName).append("\",");
					//
					int scriptDisplayType = getDisplayTypeFromPattern(formatPattern);
					pdc = new PrintDataColumn(AD_PrintFormatItem_ID, -1, pfiName, scriptDisplayType, FieldLength, orderName, isPageBreak);
					synonymNext();
				}
				//	-- Parent, TableDir (and unqualified Search) --
				else if ( AD_Reference_ID == DisplayType.TableDir
						|| (AD_Reference_ID == DisplayType.Search && AD_Reference_Value_ID == 0)
					)
				{

					//  Creates Embedded SQL in the form
					//  SELECT ColumnTable.Name FROM ColumnTable WHERE TableName.ColumnName=ColumnTable.ColumnName
					String eSql;

					if (ColumnSQL.length() > 0)
					{
						eSql = MLookupFactory.getLookup_TableDirEmbed(m_language, ColumnName, tableName, "(" + ColumnSQL + ")", true);
						lookupSQL = ColumnSQL;
					}
					else
					{
						eSql = MLookupFactory.getLookup_TableDirEmbed(m_language, ColumnName, tableName, true);
					}

					if (Util.isEmpty(eSql)) { // No Identifier records found
						eSql = lookupSQL;
					}
					//  DisplayColumn
					String display = ColumnName;
					//	=> (..) AS AName, Table.ID,
					sqlSELECT.append("(").append(eSql).append(") AS ").append(m_synonym).append(display).append(",")
							.append(lookupSQL).append(" AS ").append(ColumnName).append(",");
					groupByColumns.add(lookupSQL);
					orderName = m_synonym + display;
					//
					pdc = new PrintDataColumn(AD_PrintFormatItem_ID, AD_Column_ID, ColumnName, AD_Reference_ID, FieldLength, orderName, isPageBreak);
					synonymNext();
				}

				//	-- Table --
				else if (AD_Reference_ID == DisplayType.Table
						|| (AD_Reference_ID == DisplayType.Search && AD_Reference_Value_ID != 0)
					)
				{
					String eSql = MLookupFactory.getLookup_TableEmbed(m_language, ColumnName, tableName, AD_Reference_Value_ID, true);

					if (ColumnSQL.length() > 0)
						lookupSQL = ColumnSQL;

					//  DisplayColumn
					String display = ColumnName;
					//	=> (..) AS AName, Table.ID,
					sqlSELECT.append("(").append(eSql).append(") AS ").append(m_synonym).append(display).append(",")
						.append(lookupSQL).append(" AS ").append(ColumnName).append(",");
					groupByColumns.add(m_synonym+display);
					groupByColumns.add(lookupSQL);
					orderName = m_synonym + display;
					//
					TableReference tr = getTableReference(AD_Reference_Value_ID);
					String foreignColumnName = tr.KeyColumn;
					pdc = new PrintDataColumn(AD_PrintFormatItem_ID, AD_Column_ID, ColumnName, AD_Reference_ID, FieldLength, orderName, isPageBreak, foreignColumnName);
					synonymNext();
				}
				
				else if (DisplayType.isChosenMultipleSelection(AD_Reference_ID)) {
					if (ColumnSQL.length() > 0)
						lookupSQL = ColumnSQL;

					String display = ColumnName;
					boolean isOracle = DB.isOracle();

					String lookupValue;
					String csvValuesSql;

					if (isOracle) {
						lookupValue = "NVL(TO_CHAR(" + lookupSQL + "), '')";

						csvValuesSql =
							"(select trim(regexp_substr(replace(" + lookupValue + ", ' ', ''), '[^,]+', 1, level)) " +
							"   from dual " +
							" connect by regexp_substr(replace(" + lookupValue + ", ' ', ''), '[^,]+', 1, level) is not null)";
					} else {
						lookupValue = "NVL(" + lookupSQL + "::text,'')";
						csvValuesSql = "string_to_array(replace(" + lookupValue + ", ' ', ''), ',')";
					}

					if (DisplayType.isList(AD_Reference_ID) || AD_Reference_Value_ID <= 0) {
						String eSql;

						if (Env.isBaseLanguage(m_language, "AD_Ref_List")) {
							if (isOracle) {
								eSql =
									"(select LISTAGG(rl.Name, ', ') WITHIN GROUP (ORDER BY rl.Name) " +
									"   from AD_Ref_List rl " +
									"  where rl.AD_Reference_ID = " + AD_Reference_Value_ID +
									"    and rl.Value in " + csvValuesSql +
									")";
							} else {
								eSql =
									"(select string_agg(rl.Name, ', ' order by rl.Name) " +
									"   from AD_Ref_List rl " +
									"  where rl.AD_Reference_ID = " + AD_Reference_Value_ID +
									"    and rl.Value = any(" + csvValuesSql + ")" +
									")";
							}
						} else {
							String translatedName = "NVL(trl.Name, rl.Name)";

							if (isOracle) {
								eSql =
									"(select LISTAGG(" + translatedName + ", ', ') WITHIN GROUP (ORDER BY " + translatedName + ") " +
									"   from AD_Ref_List rl " +
									"   left join AD_Ref_List_Trl trl " +
									"     on trl.AD_Ref_List_ID = rl.AD_Ref_List_ID " +
									"    and trl.AD_Language = " + DB.TO_STRING(m_language.getAD_Language()) +
									"  where rl.AD_Reference_ID = " + AD_Reference_Value_ID +
									"    and rl.Value in " + csvValuesSql +
									")";
							} else {
								eSql =
									"(select string_agg(" + translatedName + ", ', ' order by " + translatedName + ") " +
									"   from AD_Ref_List rl " +
									"   left join AD_Ref_List_Trl trl " +
									"     on trl.AD_Ref_List_ID = rl.AD_Ref_List_ID " +
									"    and trl.AD_Language = " + DB.TO_STRING(m_language.getAD_Language()) +
									"  where rl.AD_Reference_ID = " + AD_Reference_Value_ID +
									"    and rl.Value = any(" + csvValuesSql + ")" +
									")";
							}
						}

						sqlSELECT.append(eSql).append(" as ").append(m_synonym).append(display).append(",")
								.append(lookupSQL).append(" as ").append(ColumnName).append(",");

						groupByColumns.add(lookupSQL);
						orderName = m_synonym + display;

						pdc = new PrintDataColumn(
								AD_PrintFormatItem_ID,
								AD_Column_ID,
								ColumnName,
								DisplayType.Text,
								FieldLength,
								orderName,
								isPageBreak
						);

						synonymNext();

					} else {
						TableReference tr = getTableReference(AD_Reference_Value_ID);

						String displayColumn = tr.DisplayColumn;
						String keyColumn = tr.KeyColumn;
						String refTable = tr.TableName;

						String translatedDisplay;

						if (tr.IsValueDisplayed) {
							translatedDisplay =
								"NVL(t.Value,'') || CASE WHEN NVL(t.Value,'') <> '' THEN ' - ' ELSE '' END || NVL(t."
								+ displayColumn + ", '')";
						} else {
							translatedDisplay = "t." + displayColumn;
						}

						String eSql;

						if (isOracle) {
							eSql =
								"(select LISTAGG(TO_CHAR(" + translatedDisplay + "), ', ') " +
								"        WITHIN GROUP (ORDER BY TO_CHAR(" + translatedDisplay + ")) " +
								"   from " + refTable + " t " +
								"  where TO_CHAR(t." + keyColumn + ") in " + csvValuesSql +
								")";
						} else {
							eSql =
								"(select string_agg((" + translatedDisplay + ")::text, ', ' order by (" + translatedDisplay + ")::text) " +
								"   from " + refTable + " t " +
								"  where t." + keyColumn + "::text = any(" + csvValuesSql + ")" +
								")";
						}

						sqlSELECT.append(eSql).append(" as ").append(m_synonym).append(display).append(",")
								.append(lookupSQL).append(" as ").append(ColumnName).append(",");

						groupByColumns.add(lookupSQL);
						orderName = m_synonym + display;

						pdc = new PrintDataColumn(
								AD_PrintFormatItem_ID,
								AD_Column_ID,
								ColumnName,
								DisplayType.Text,
								FieldLength,
								orderName,
								isPageBreak,
								keyColumn
						);

						synonymNext();
					}
				}

				//	-- List or Button with ReferenceValue --
				else if (DisplayType.isList(AD_Reference_ID) 
					|| (AD_Reference_ID == DisplayType.Button && AD_Reference_Value_ID != 0))
				{
					if (ColumnSQL.length() > 0)
					{
						lookupSQL = ColumnSQL;
					}
					if (Env.isBaseLanguage(m_language, "AD_Ref_List"))
					{
						//	=> A.Name AS AName,
						sqlSELECT.append(m_synonym).append(".Name AS ").append(m_synonym).append("Name,");
						groupByColumns.add(m_synonym+".Name");
						orderName = m_synonym + "Name";
						//	=> x JOIN AD_Ref_List A ON (x.KeyColumn=A.Value AND A.AD_Reference_ID=123)
						sqlFROM.append(" LEFT OUTER JOIN ");
						sqlFROM.append("AD_Ref_List ").append(m_synonym).append(" ON (")
							.append(lookupSQL).append("=").append(m_synonym).append(".Value")
							.append(" AND ").append(m_synonym).append(".AD_Reference_ID=").append(AD_Reference_Value_ID).append(")");
					}
					else
					{
						//	=> A.Name AS AName,
						sqlSELECT.append(m_synonym).append(".Name AS ").append(m_synonym).append("Name,");
						groupByColumns.add(m_synonym+".Name");
						orderName = m_synonym + "Name";

						//	LEFT OUTER JOIN AD_Ref_List XA ON (AD_Table.EntityType=XA.Value AND XA.AD_Reference_ID=245)
						//	LEFT OUTER JOIN AD_Ref_List_Trl A ON (XA.AD_Ref_List_ID=A.AD_Ref_List_ID AND A.AD_Language='de_DE')
						sqlFROM.append(" LEFT OUTER JOIN ");
						sqlFROM.append(" AD_Ref_List X").append(m_synonym).append(" ON (")
							.append(lookupSQL).append("=X")
							.append(m_synonym).append(".Value AND X").append(m_synonym).append(".AD_Reference_ID=").append(AD_Reference_Value_ID)
							.append(")");
						sqlFROM.append(" LEFT OUTER JOIN ");
						sqlFROM.append(" AD_Ref_List_Trl ").append(m_synonym).append(" ON (X")
							.append(m_synonym).append(".AD_Ref_List_ID=").append(m_synonym).append(".AD_Ref_List_ID")
							.append(" AND ").append(m_synonym).append(".AD_Language=").append(DB.TO_STRING(m_language.getAD_Language())).append(")");
					}
					// 	TableName.ColumnName,
					sqlSELECT.append(lookupSQL).append(" AS ").append(ColumnName).append(",");
					groupByColumns.add(lookupSQL); 
					pdc = new PrintDataColumn(AD_PrintFormatItem_ID, AD_Column_ID, ColumnName, AD_Reference_ID, FieldLength, orderName, isPageBreak);
					synonymNext();
				}

				//  -- Special Lookups --
				else if (AD_Reference_ID == DisplayType.Location
					|| AD_Reference_ID == DisplayType.Account
					|| AD_Reference_ID == DisplayType.Locator
					|| AD_Reference_ID == DisplayType.PAttribute
				)
				{
					if (ColumnSQL.length() > 0)
					{
						lookupSQL = ColumnSQL;
					}
					//	TableName, DisplayColumn
					String table = ""; 
					String key = ""; 
					String display = ""; 
					String synonym = null;
					//
					if (AD_Reference_ID == DisplayType.Location)
					{
						table = "C_Location";
						key = "C_Location_ID";
						display = "City";
						synonym = "Address";
					}
					else if (AD_Reference_ID == DisplayType.Account)
					{
						table = "C_ValidCombination";
						key = "C_ValidCombination_ID";
						display = "Combination";
					}
					else if (AD_Reference_ID == DisplayType.Locator)
					{
						table = "M_Locator";
						key = "M_Locator_ID";
						display = "Value";
					}
					else if (AD_Reference_ID == DisplayType.PAttribute)
					{
						table = "M_AttributeSetInstance";
						key = "M_AttributeSetInstance_ID";
						display = "Description";
						if (CLogMgt.isLevelFine())
							display += "||'{'||" + m_synonym + ".M_AttributeSetInstance_ID||'}'";
						synonym = "Description";
					}
					if (synonym == null)
						synonym = display;

					// IDEMPIERE-6443
					if ("City".equals(display)) {
						sqlSELECT.append("COALESCE(").append(m_synonym).append(".").append(display).append(", '.')");
					}else {
						sqlSELECT.append(m_synonym).append(".").append(display);
					}
//					=> A.Name AS AName, table.ID,
					sqlSELECT.append(" AS ")
						.append(m_synonym).append(synonym).append(",")
						.append(lookupSQL).append(" AS ").append(ColumnName).append(",");
					groupByColumns.add(m_synonym+"."+synonym);
					groupByColumns.add(lookupSQL);
					orderName = m_synonym + synonym;
					//	=> x JOIN table A ON (table.ID=A.Key)
					if (IsMandatory)
						sqlFROM.append(" INNER JOIN ");
					else
						sqlFROM.append(" LEFT OUTER JOIN ");
					sqlFROM.append(table).append(" ").append(m_synonym).append(" ON (")
						.append(lookupSQL).append("=")
						.append(m_synonym).append(".").append(key).append(")");
					//
					pdc = new PrintDataColumn(AD_PrintFormatItem_ID, AD_Column_ID, ColumnName, AD_Reference_ID, FieldLength, orderName, isPageBreak);
					synonymNext();
				}

				//	-- Standard Column --
				else
				{
					int index = FunctionColumn.indexOf('@');
					if (ColumnSQL != null && ColumnSQL.length() > 0)
					{
					//	=> ColumnSQL AS ColumnName
						sqlSELECT.append(ColumnSQL).append(" AS ").append(ColumnName).append(",");
						if (!IsGroupFunction)
							groupByColumns.add(ColumnSQL);
						orderName = ColumnName;		//	no prefix for synonym
					}
					else if (index == -1)
					{
					//	=> Table.Column,
						StringBuilder sb = new StringBuilder();
						sb.append(tableName).append(".").append(ColumnName);
						sqlSELECT.append(sb).append(",");
						if (!IsGroupFunction)
							groupByColumns.add(sb.toString());
					}
					else
					{
					//  => Function(Table.Column) AS Column   -- function has @ where column name goes
						StringBuilder sb = new StringBuilder();
						sb.append(FunctionColumn.substring(0, index))
							.append(tableName).append(".").append(ColumnName)
							.append(FunctionColumn.substring(index+1));
						sqlSELECT.append(sb).append(" AS ").append(ColumnName).append(",");
						if (!IsGroupFunction)
							groupByColumns.add(sb.toString());
						orderName = ColumnName;		//	no prefix for synonym
					}
					pdc = new PrintDataColumn(AD_PrintFormatItem_ID, AD_Column_ID, ColumnName, 
						AD_Reference_ID, FieldLength, ColumnName, isPageBreak);
				}

				//	Order Sequence - Overwrite order column name
				for (int i = 0; i < orderAD_Column_IDs.length; i++)
				{
					if (AD_Column_ID == orderAD_Column_IDs[i])
					{
						
						//BEGIN fernandinho - http://jira.idempiere.com/browse/IDEMPIERE-153
						if (isDesc)
							orderName += " DESC";
						//END

						orderColumns.set(i, orderName);
						// We need to GROUP BY even is not printed, because is used in ORDER clause
						if (!IsPrinted && !IsGroupFunction)
						{
							groupByColumns.add(tableName+"."+ColumnName);
						}
						break;
					}
				}

				//
				pdc.setFormatPattern(formatPattern);
				pdc.setPrintFormatType(printFormatType);
				columns.add(pdc);
			}	//	for all Fields in Tab
		}
		catch (SQLException e)
		{
			log.log(Level.SEVERE, "SQL=" + sql + " - ID=" + format.get_ID(), e);
		}
		finally
		{
			DB.close(rs, pstmt);
			rs = null;
			pstmt = null;
		}

		if (columns.size() == 0)
		{
			log.log(Level.SEVERE, "No Columns - Delete Report Format " + reportName + " and start again");
			if (log.isLoggable(Level.FINEST)) log.finest("No Columns - SQL=" + sql + " - ID=" + format.get_ID());
			return null;
		}

		boolean hasLevelNo = false;
		if (tableName.startsWith("T_Report"))
		{
			hasLevelNo = true;
			if (sqlSELECT.indexOf("LevelNo") == -1)
				sqlSELECT.append("LevelNo,");

			if (tableName.equals("T_Report") && sqlSELECT.indexOf("PA_ReportLine_ID") == -1)
				sqlSELECT.append("PA_ReportLine_ID,");
		}

		/**
		 *	Assemble final SQL - delete last SELECT ','
		 */
		StringBuilder finalSQL = new StringBuilder();
		finalSQL.append(sqlSELECT.substring(0, sqlSELECT.length()-1))
			.append(sqlFROM);

		//	WHERE clause
		List<Object>params = new ArrayList<Object>();
		if (tableName.startsWith("T_Report"))
		{
			finalSQL.append(" WHERE ");
			for (int i = 0; i < query.getRestrictionCount(); i++)
			{
				String q = query.getSQLFilter(i).sqlClause();
				if (q.indexOf("AD_PInstance_ID") != -1)	//	ignore all other Parameters
				{
					finalSQL.append (q);
					params.addAll(query.getSQLFilter(i).parameters());
				}
			}	//	for all restrictions
		}
		else
		{
			//	User supplied Where Clause
			if (query != null && query.isActive ())
			{
				finalSQL.append (" WHERE ");
				if (!query.getTableName ().equals (tableName))
					query.setTableName (tableName);
				SQLFragment filter = query.getSQLFilter(true);
				finalSQL.append(filter.sqlClause());
				params.addAll(filter.parameters());
			}
			//	Access Restriction
			MRole role = MRole.getDefault(ctx, false);
			if (role.getAD_Role_ID() == SystemIDs.ROLE_SYSTEM && !Ini.isClient())
				;	//	System Access
			else
				finalSQL = new StringBuilder (role.addAccessSQL (finalSQL.toString (), 
					tableName, MRole.SQL_FULLYQUALIFIED, MRole.SQL_RO));
		}

		//	Add GROUP BY clause
		if (IsGroupedBy)
		{
			for (int i = 0; i < groupByColumns.size(); i++)
			{
				if (i == 0)
					finalSQL.append(" GROUP BY ");
				else
					finalSQL.append(",");
				finalSQL.append(groupByColumns.get(i));
			}
		}

		//	Add ORDER BY clause
		if (orderColumns != null && orderColumns.size() > 0)
		{
			for (int i = 0; i < orderColumns.size(); i++)
			{
				if (i == 0)
					finalSQL.append(" ORDER BY ");
				else
					finalSQL.append(",");
				String by = (String)orderColumns.get(i);
				if (by == null || by.length() == 0)
					by = String.valueOf(i+1);
				finalSQL.append(by);
			}
		}	//	order by
		else if (format.getAD_ReportView_ID() > 0)
		{
			MReportView reportView = MReportView.get(Env.getCtx(),format.getAD_ReportView_ID());

			if (reportView!=null && !Util.isEmpty(reportView.getOrderByClause(), true))
			{
				finalSQL.append(" ORDER BY ").append(reportView.getOrderByClause());
			}
		} // Report view order by clause.

		//	Print Data
		PrintData pd = new PrintData (ctx, reportName);
		PrintDataColumn[] info = new PrintDataColumn [columns.size()];
		columns.toArray(info);		//	column order is is m_synonymc with SELECT column position
		pd.setColumnInfo(info);
		pd.setTableName(tableName);
		pd.setSQLClause(new SQLFragment(finalSQL.toString(), params));
		pd.setHasLevelNo(hasLevelNo);
		pd.setSummary(m_summary);

		if (log.isLoggable(Level.FINEST))
		{
			log.finest (finalSQL.toString ());
			log.finest ("Group=" + m_group);
		}
		return pd;
	}	//	getPrintDataInfo

	/** Pattern for top-level trailing AS alias in SelectClause */
	private static final Pattern TRAILING_AS_ALIAS_PATTERN = Pattern.compile("\\s+AS\\s+(\"[^\"]+\"|[A-Za-z_][A-Za-z0-9_]*)\\s*$", Pattern.CASE_INSENSITIVE);
	/** Pattern for trailing ASC/DESC keyword in OrderByClause item */
	private static final Pattern TRAILING_ORDER_DIR_PATTERN = Pattern.compile("\\s+(ASC|DESC)\\s*$", Pattern.CASE_INSENSITIVE);

	/**
	 * 	Construct Load Data SQL for an Info Window backed Print Format using a derived table (inline view)
	 * 	compatible with both PostgreSQL and Oracle.
	 * 	@param ctx context
	 * 	@param format print format
	 * 	@param query outer MQuery restrictions
	 * 	@param reportName report name
	 * 	@param infoWindowFilter optional inner WHERE filter (with bound parameters)
	 * 	@return PrintData or null
	 */
	private PrintData getInfoWindowPrintDataInfo(Properties ctx, MPrintFormat format, MQuery query,
		String reportName, SQLFragment infoWindowFilter)
	{
		m_startTime = System.currentTimeMillis();
		int infoWindowId = format.getAD_InfoWindow_ID();
		MRole role = MRole.getDefault(ctx, false);
		Boolean infoAccess = role.getInfoAccess(infoWindowId);
		if (infoAccess == null || !infoAccess.booleanValue())
		{
			log.log(Level.WARNING, "No access to InfoWindow AD_InfoWindow_ID=" + infoWindowId);
			return null;
		}

		MInfoWindow iw = !Util.isEmpty(m_trxName, true)
			? new MInfoWindow(ctx, infoWindowId, m_trxName)
			: MInfoWindow.getInfoWindow(infoWindowId);
		if (iw == null || iw.get_ID() != infoWindowId)
		{
			log.log(Level.SEVERE, "Not found AD_InfoWindow_ID=" + infoWindowId);
			return null;
		}

		String tableName = MTable.getTableName(ctx, iw.getAD_Table_ID());
		if (Util.isEmpty(tableName, true))
		{
			log.log(Level.SEVERE, "Table not found for InfoWindow AD_InfoWindow_ID=" + infoWindowId);
			return null;
		}

		if (log.isLoggable(Level.INFO)) log.info(reportName + " (InfoWindow=" + iw.getName() + ") - " + m_language.getAD_Language());

		MUserDefInfo userDef = MUserDefInfo.getBestMatch(ctx, infoWindowId);
		String fromClause = (userDef != null && !Util.isEmpty(userDef.getFromClause(), true))
			? userDef.getFromClause()
			: iw.getFromClause();
		TableInfo[] tableInfos = MPrintFormat.getInfoWindowTableInfos(ctx, iw);
		InfoColumnVO[] allInfoCols = InfoColumnVO.create(ctx, iw.getInfoColumns(tableInfos));

		// Count ColumnName occurrences to assign guaranteed-unique derived aliases
		Map<String, Integer> colNameCounts = new HashMap<String, Integer>();
		for (InfoColumnVO vo : allInfoCols)
		{
			if (!Util.isEmpty(vo.getColumnName(), true))
			{
				String upper = vo.getColumnName().toUpperCase();
				colNameCounts.put(upper, colNameCounts.getOrDefault(upper, 0) + 1);
			}
		}

		Map<Integer, InfoColumnVO> voById = new HashMap<Integer, InfoColumnVO>();
		Map<Integer, String> aliasById = new HashMap<Integer, String>();
		Map<String, InfoColumnVO> firstVoByColName = new HashMap<String, InfoColumnVO>();
		for (InfoColumnVO vo : allInfoCols)
		{
			voById.put(vo.getAD_InfoColumn_ID(), vo);
			String colName = vo.getColumnName();
			String upper = colName != null ? colName.toUpperCase() : "";
			String derivedAlias = (!Util.isEmpty(colName, true) && colNameCounts.getOrDefault(upper, 0) == 1)
				? colName
				: "ic_" + vo.getAD_InfoColumn_ID();
			aliasById.put(vo.getAD_InfoColumn_ID(), derivedAlias);
			if (!Util.isEmpty(upper, true) && !firstVoByColName.containsKey(upper))
				firstVoByColName.put(upper, vo);
		}

		// Order items (identified by non-zero SortNo)
		int[] orderPfiIds = format.getOrderAD_PrintFormatItem_IDs();
		ArrayList<String> orderColumns = new ArrayList<String>(orderPfiIds.length);
		for (int i = 0; i < orderPfiIds.length; i++)
			orderColumns.add("");

		// Query active print format items
		ArrayList<PrintDataColumn> columns = new ArrayList<PrintDataColumn>();
		m_group = new PrintDataGroup();
		Map<Integer, InfoColumnVO> innerCols = new LinkedHashMap<Integer, InfoColumnVO>();
		List<Object[]> pfiRows = new ArrayList<Object[]>();

		String sql = "SELECT pfi.AD_InfoColumn_ID, pfi.IsGroupBy, pfi.IsSummarized, pfi.IsAveraged, pfi.IsCounted, "
			+ "pfi.IsPrinted, pfi.SortNo, pfi.IsPageBreak, "
			+ "pfi.IsMinCalc, pfi.IsMaxCalc, "
			+ "pfi.IsRunningTotal, pfi.RunningTotalLines, "
			+ "pfi.IsVarianceCalc, pfi.IsDeviationCalc, "
			+ "pfi.FormatPattern, pfi.IsDesc, pfi.Script, pfi.Name, "
			+ "pfi.AD_PrintFormatItem_ID, pfi.PrintFormatType, pfi.AD_InfoRelated_ID "
			+ "FROM AD_PrintFormatItem pfi "
			+ "LEFT JOIN AD_InfoColumn ic ON (pfi.AD_InfoColumn_ID=ic.AD_InfoColumn_ID) "
			+ "WHERE pfi.AD_PrintFormat_ID=? "
			+ "AND pfi.IsActive='Y' AND (pfi.IsPrinted='Y' OR ic.IsKey='Y' OR pfi.SortNo <> 0 "
			+ "OR pfi.PrintFormatType='S' "
			+ "OR EXISTS (SELECT 1 FROM AD_PrintFormatItem x "
				+ "WHERE x.AD_PrintFormat_ID=pfi.AD_PrintFormat_ID "
				+ "AND x.DisplayLogic IS NOT NULL "
				+ "AND (x.DisplayLogic LIKE '%@'||ic.ColumnName||'@%' "
					+ "OR x.DisplayLogic LIKE '%@'||ic.ColumnName||':%@%' "
					+ "OR x.DisplayLogic LIKE '%@'||ic.ColumnName||'.%@%'))) "
			+ "AND pfi.PrintFormatType IN ("
				+ DB.TO_STRING(MPrintFormatItem.PRINTFORMATTYPE_Field) + ","
				+ DB.TO_STRING(MPrintFormatItem.PRINTFORMATTYPE_Image) + ","
				+ DB.TO_STRING(MPrintFormatItem.PRINTFORMATTYPE_PrintFormat) + ","
				+ DB.TO_STRING(MPrintFormatItem.PRINTFORMATTYPE_Script) + ") "
			+ "ORDER BY pfi.IsPrinted DESC, pfi.SeqNo";
		boolean needParentTableKey = false;
		PreparedStatement pstmt = null;
		ResultSet rs = null;
		try
		{
			pstmt = DB.prepareStatement(sql, m_trxName);
			pstmt.setInt(1, format.get_ID());
			rs = pstmt.executeQuery();
			while (rs.next())
			{
				int infoColId = rs.getInt(1);
				String printFormatType = rs.getString(20);
				int infoRelatedId = rs.getInt(21);
				if (infoColId > 0)
				{
					InfoColumnVO vo = voById.get(infoColId);
					if (vo == null)
						continue;	// role does not have column access or column inactive
					innerCols.put(infoColId, vo);
				}
				else if (MPrintFormatItem.PRINTFORMATTYPE_PrintFormat.equals(printFormatType) && infoRelatedId > 0)
				{
					needParentTableKey = true;
				}
				else if (!MPrintFormatItem.PRINTFORMATTYPE_Script.equals(printFormatType))
				{
					continue;
				}
				pfiRows.add(new Object[] {
					infoColId,						// 0
					"Y".equals(rs.getString(2)),	// 1 IsGroupBy
					"Y".equals(rs.getString(3)),	// 2 IsSummarized
					"Y".equals(rs.getString(4)),	// 3 IsAveraged
					"Y".equals(rs.getString(5)),	// 4 IsCounted
					"Y".equals(rs.getString(6)),	// 5 IsPrinted
					rs.getInt(7),					// 6 SortNo
					"Y".equals(rs.getString(8)),	// 7 IsPageBreak
					"Y".equals(rs.getString(9)),	// 8 IsMinCalc
					"Y".equals(rs.getString(10)),	// 9 IsMaxCalc
					"Y".equals(rs.getString(11)),	// 10 IsRunningTotal
					rs.getInt(12),					// 11 RunningTotalLines
					"Y".equals(rs.getString(13)),	// 12 IsVarianceCalc
					"Y".equals(rs.getString(14)),	// 13 IsDeviationCalc
					rs.getString(15),				// 14 FormatPattern
					"Y".equals(rs.getString(16)),	// 15 IsDesc
					rs.getString(17),				// 16 Script
					rs.getString(18),				// 17 Name
					rs.getInt(19),					// 18 AD_PrintFormatItem_ID
					printFormatType,				// 19 PrintFormatType
					infoRelatedId					// 20 AD_InfoRelated_ID
				});
			}
		}
		catch (SQLException e)
		{
			log.log(Level.SEVERE, "SQL=" + sql + " - ID=" + format.get_ID(), e);
		}
		finally
		{
			DB.close(rs, pstmt);
		}

		MTable baseTable = MTable.get(ctx, iw.getAD_Table_ID());
		String[] baseKeyCols = baseTable != null ? baseTable.getKeyColumns() : null;
		String parentKeyCol = (baseKeyCols != null && baseKeyCols.length == 1) ? baseKeyCols[0] : null;
		String parentKeyAlias = null;
		String keyTableAlias = (tableInfos.length > 0 && !Util.isEmpty(tableInfos[0].getSynonym(), true))
			? tableInfos[0].getSynonym()
			: tableName;
		String pushDownAlias = (tableInfos.length > 0 && tableName.equalsIgnoreCase(tableInfos[0].getTableName()))
			? keyTableAlias
			: null;

		// Ensure columns referenced by outer MQuery restrictions are projected from inner view;
		// standalone top-level AND direct/EXISTS restrictions on base-table columns are pushed
		// into the inner WHERE clause so DISTINCT/GROUP BY semantics and query plans stay intact.
		Set<Integer> pushedDownIndices = new LinkedHashSet<>();
		List<SQLFragment> pushedDownFilters = new ArrayList<>();
		Set<String> extraBaseCols = new LinkedHashSet<>();
		if (query != null && query.isActive())
		{
			for (int i = 0; i < query.getRestrictionCount(); i++)
			{
				String qCol = extractBaseColumnName(query.getColumnName(i));
				if (!Util.isEmpty(qCol, true))
				{
					InfoColumnVO vo = firstVoByColName.get(qCol.toUpperCase());
					if (vo != null)
						innerCols.put(vo.getAD_InfoColumn_ID(), vo);
					else if (parentKeyCol != null && parentKeyCol.equalsIgnoreCase(qCol))
						needParentTableKey = true;
				}
				else
				{
					SQLFragment standalone = query.getStandaloneAndSQLFilter(i, true);
					SQLFragment rf = standalone != null ? standalone : query.getSQLFilter(i, true);
					if (rf == null || Util.isEmpty(rf.sqlClause(), true))
						continue;
					DirectRestrictionAnalysis analysis = analyzeDirectRestriction(
						rf.sqlClause(), tableName, pushDownAlias, baseTable, firstVoByColName);
					if (standalone != null && analysis.canPushDown())
					{
						pushedDownIndices.add(i);
						pushedDownFilters.add(new SQLFragment(analysis.rewrittenSql(), rf.parameters()));
					}
					else
					{
						for (String colName : analysis.referencedColumns())
						{
							InfoColumnVO vo = firstVoByColName.get(colName.toUpperCase());
							if (vo != null)
								innerCols.put(vo.getAD_InfoColumn_ID(), vo);
							else if (parentKeyCol != null && parentKeyCol.equalsIgnoreCase(colName))
								needParentTableKey = true;
							else if (pushDownAlias != null && baseTable != null)
							{
								MColumn baseCol = baseTable.getColumn(colName);
								if (baseCol != null && !baseCol.isVirtualColumn())
									extraBaseCols.add(baseCol.getColumnName());
							}
						}
					}
				}
			}
		}

		// Resolve whether parent table key needs to be appended to inner SELECT
		boolean appendParentKey = false;
		if (needParentTableKey && parentKeyCol != null)
		{
			for (InfoColumnVO vo : innerCols.values())
			{
				String a = aliasById.get(vo.getAD_InfoColumn_ID());
				if (parentKeyCol.equalsIgnoreCase(a))
				{
					parentKeyAlias = a;
					break;
				}
			}
			if (parentKeyAlias == null)
			{
				parentKeyAlias = parentKeyCol;
				appendParentKey = true;
			}
		}

		if (!extraBaseCols.isEmpty())
		{
			Set<String> projectedAliases = new HashSet<>();
			for (InfoColumnVO vo : innerCols.values())
			{
				String a = aliasById.get(vo.getAD_InfoColumn_ID());
				if (!Util.isEmpty(a, true))
					projectedAliases.add(a.toUpperCase());
			}
			if (parentKeyAlias != null)
				projectedAliases.add(parentKeyAlias.toUpperCase());
			extraBaseCols.removeIf(col -> projectedAliases.contains(col.toUpperCase()));
		}

		// Resolve default Info Window OrderByClause before building inner SQL so accessible
		// ordering columns are projected even when unprinted. Skip adding unprinted columns
		// when OtherClause has GROUP BY (avoids ORA-00979 / PG GROUP BY errors) or when
		// IsDistinct is set without a key column (avoids changing DISTINCT cardinality).
		String defaultOrderBy = null;
		if (orderColumns.isEmpty() && !Util.isEmpty(iw.getOrderByClause(), true))
		{
			List<InfoColumnVO> orderExtraCols = new ArrayList<>();
			String mapped = mapInfoWindowOrderBy(iw.getOrderByClause(), tableName, innerCols, voById, aliasById, orderExtraCols);
			if (!Util.isEmpty(mapped, true))
			{
				if (orderExtraCols.isEmpty())
				{
					defaultOrderBy = mapped;
				}
				else
				{
					boolean hasGroupBy = containsGroupByClause(iw.getOtherClause());
					boolean hasInnerKey = parentKeyCol != null && innerCols.values().stream()
						.anyMatch(vo -> vo.isKey() || parentKeyCol.equalsIgnoreCase(vo.getColumnName()));
					if (!hasGroupBy && (!iw.isDistinct() || hasInnerKey))
					{
						for (InfoColumnVO extraVo : orderExtraCols)
							innerCols.put(extraVo.getAD_InfoColumn_ID(), extraVo);
						defaultOrderBy = mapped;
					}
					else if (log.isLoggable(Level.CONFIG))
					{
						log.config("Skipping unprinted InfoWindow OrderByClause columns for " + iw.getName()
							+ " (hasGroupBy=" + hasGroupBy + ", isDistinct=" + iw.isDistinct() + ", hasKey=" + hasInnerKey + ")");
					}
				}
			}
		}

		// Build inner inline view SELECT ... FROM ... WHERE ... [AccessSQL] [OtherClause]
		List<Object> innerParams = new ArrayList<Object>();
		StringBuilder innerSQL = new StringBuilder("SELECT ");
		if (iw.isDistinct())
			innerSQL.append("DISTINCT ");
		boolean hasInnerCol = !innerCols.isEmpty();
		if (innerCols.isEmpty() && !appendParentKey && extraBaseCols.isEmpty())
		{
			innerSQL.append("1 AS dummy_col");
		}
		else
		{
			boolean first = true;
			for (InfoColumnVO vo : innerCols.values())
			{
				if (!first)
					innerSQL.append(", ");
				first = false;
				String expr = stripTrailingAlias(vo.getSelectClause());
				if ("0".equals(expr) && vo.isQueryCriteria() && !Util.isEmpty(vo.getColumnName(), true))
				{
					List<Object> colParams = new ArrayList<Object>();
					String parsed = Env.parseContextForSql(ctx, m_windowNo, "@" + vo.getColumnName() + "@", false, false, colParams);
					if (!Util.isEmpty(parsed))
					{
						expr = isNumericOrIdReference(vo) ? "CAST(" + parsed + " AS NUMERIC)" : parsed;
						if (!colParams.isEmpty())
							innerParams.addAll(colParams);
					}
				}
				else if (expr != null && expr.indexOf('@') >= 0)
				{
					expr = stripTabInfoContextPrefix(expr);
					List<Object> colParams = new ArrayList<Object>();
					String parsed = Env.parseContextForSql(ctx, m_windowNo, expr, false, false, colParams);
					if (Util.isEmpty(parsed))
					{
						if (log.isLoggable(Level.CONFIG))
							log.config("Unresolved context variable in InfoColumn " + vo.getColumnName()
								+ " SelectClause=" + expr + ", substituting NULL");
						expr = typedNullExpression(vo);
					}
					else
					{
						expr = parsed;
						if (!colParams.isEmpty())
							innerParams.addAll(colParams);
					}
				}
				innerSQL.append(expr).append(" AS ").append(aliasById.get(vo.getAD_InfoColumn_ID()));
			}
		}

		if (appendParentKey)
		{
			if (hasInnerCol)
				innerSQL.append(", ");
			innerSQL.append(keyTableAlias).append(".").append(parentKeyCol).append(" AS ").append(parentKeyAlias);
			hasInnerCol = true;
		}
		for (String extraCol : extraBaseCols)
		{
			if (hasInnerCol)
				innerSQL.append(", ");
			innerSQL.append(keyTableAlias).append(".").append(extraCol).append(" AS ").append(extraCol);
			hasInnerCol = true;
		}

		String parsedFrom = fromClause;
		if (parsedFrom != null && parsedFrom.indexOf('@') >= 0)
			parsedFrom = Env.parseContextForSql(ctx, m_windowNo, stripTabInfoContextPrefix(parsedFrom), false, true, innerParams);
		innerSQL.append(" FROM ").append(parsedFrom);

		List<String> innerWhereParts = new ArrayList<String>();
		if (!Util.isEmpty(iw.getWhereClause(), true))
		{
			String iwWhere = iw.getWhereClause().trim();
			if (iwWhere.length() >= 6 && iwWhere.substring(0, 6).equalsIgnoreCase("WHERE "))
				iwWhere = iwWhere.substring(6).trim();
			if (iwWhere.indexOf('@') >= 0)
				iwWhere = Env.parseContextForSql(ctx, m_windowNo, stripTabInfoContextPrefix(iwWhere), false, true, innerParams);
			if (!Util.isEmpty(iwWhere, true))
				innerWhereParts.add("(" + iwWhere + ")");
		}
		if (infoWindowFilter != null && !Util.isEmpty(infoWindowFilter.sqlClause(), true))
		{
			innerWhereParts.add("(" + infoWindowFilter.sqlClause() + ")");
			if (infoWindowFilter.parameters() != null && !infoWindowFilter.parameters().isEmpty())
				innerParams.addAll(infoWindowFilter.parameters());
		}
		for (SQLFragment pushed : pushedDownFilters)
		{
			innerWhereParts.add("(" + pushed.sqlClause() + ")");
			if (pushed.parameters() != null && !pushed.parameters().isEmpty())
				innerParams.addAll(pushed.parameters());
		}
		if (!innerWhereParts.isEmpty())
		{
			innerSQL.append(" WHERE ");
			for (int i = 0; i < innerWhereParts.size(); i++)
			{
				if (i > 0)
					innerSQL.append(" AND ");
				innerSQL.append(innerWhereParts.get(i));
			}
		}

		if (role.getAD_Role_ID() == SystemIDs.ROLE_SYSTEM && !Ini.isClient())
			;	// System Access
		else
		{
			String accessTableName = (tableInfos.length > 0 && !Util.isEmpty(tableInfos[0].getSynonym(), true))
				? tableInfos[0].getSynonym()
				: (tableInfos.length > 0 ? tableInfos[0].getTableName() : tableName);
			innerSQL = new StringBuilder(role.addAccessSQL(innerSQL.toString(), accessTableName, MRole.SQL_FULLYQUALIFIED, MRole.SQL_RO));
		}

		if (!Util.isEmpty(iw.getOtherClause(), true))
		{
			String otherClause = iw.getOtherClause().trim();
			if (otherClause.indexOf('@') >= 0)
				otherClause = Env.parseContextForSql(ctx, m_windowNo, stripTabInfoContextPrefix(otherClause), false, true, innerParams);
			if (!Util.isEmpty(otherClause, true))
				innerSQL.append(" ").append(otherClause);
		}

		// Build outer query (no AS keyword before table alias for PostgreSQL & Oracle compatibility)
		StringBuilder sqlSELECT = new StringBuilder("SELECT ");
		StringBuilder sqlFROM = new StringBuilder(" FROM (").append(innerSQL).append(") ").append(tableName);
		m_synonym = "A";

		for (Object[] row : pfiRows)
		{
			int infoColId = (Integer) row[0];
			InfoColumnVO vo = infoColId > 0 ? voById.get(infoColId) : null;
			String ColumnName = vo != null ? vo.getColumnName() : null;
			String derivedAlias = vo != null ? aliasById.get(infoColId) : null;
			int AD_Reference_ID = vo != null ? vo.getAD_Reference_ID() : 0;
			int AD_Reference_Value_ID = vo != null ? vo.getAD_Reference_Value_ID() : 0;
			int FieldLength = 0;
			boolean IsKey = vo != null && vo.isKey();
			boolean isPageBreak = (Boolean) row[7];
			String formatPattern = (String) row[14];
			boolean isDesc = (Boolean) row[15];
			String script = (String) row[16];
			String pfiName = (String) row[17];
			int AD_PrintFormatItem_ID = (Integer) row[18];
			String printFormatType = (String) row[19];
			int infoRelatedId = (Integer) row[20];

			if ((Boolean) row[1])
				m_group.addGroupColumn(AD_PrintFormatItem_ID);
			if ((Boolean) row[2])
				m_group.addFunction(AD_PrintFormatItem_ID, PrintDataFunction.F_SUM);
			if ((Boolean) row[3])
				m_group.addFunction(AD_PrintFormatItem_ID, PrintDataFunction.F_MEAN);
			if ((Boolean) row[4])
				m_group.addFunction(AD_PrintFormatItem_ID, PrintDataFunction.F_COUNT);
			if ((Boolean) row[8])
				m_group.addFunction(AD_PrintFormatItem_ID, PrintDataFunction.F_MIN);
			if ((Boolean) row[9])
				m_group.addFunction(AD_PrintFormatItem_ID, PrintDataFunction.F_MAX);
			if ((Boolean) row[12])
				m_group.addFunction(AD_PrintFormatItem_ID, PrintDataFunction.F_VARIANCE);
			if ((Boolean) row[13])
				m_group.addFunction(AD_PrintFormatItem_ID, PrintDataFunction.F_DEVIATION);
			if ((Boolean) row[10])
				m_runningTotalLines = Math.max(m_runningTotalLines, (Integer) row[11]);

			String qualifiedCol = derivedAlias != null ? tableName + "." + derivedAlias : null;
			String orderName = qualifiedCol;
			PrintDataColumn pdc = null;

			if (IsKey)
			{
				sqlSELECT.append(qualifiedCol).append(",");
				pdc = new PrintDataColumn(AD_PrintFormatItem_ID, 0, ColumnName, AD_Reference_ID, FieldLength, KEY, isPageBreak);
			}
			else if (infoColId == 0 && infoRelatedId > 0
				&& MPrintFormatItem.PRINTFORMATTYPE_PrintFormat.equals(printFormatType)
				&& parentKeyAlias != null)
			{
				sqlSELECT.append(tableName).append(".").append(parentKeyAlias).append(",");
				int keyRefId = parentKeyCol.endsWith("_UU") ? DisplayType.UUID : DisplayType.ID;
				pdc = new PrintDataColumn(AD_PrintFormatItem_ID, 0, parentKeyCol, keyRefId, FieldLength, KEY, isPageBreak);
			}
			else if (ColumnName == null || (script != null && !script.isEmpty()))
			{
				if (script != null && !script.isEmpty())
				{
					if (script.startsWith(MColumn.VIRTUAL_UI_COLUMN_PREFIX))
					{
						script = "(" + script.replace(MColumn.VIRTUAL_UI_COLUMN_PREFIX, "").trim() + ")";
						script = Env.parseContext(ctx, m_windowNo, script, false);
					}
					else
						script = "'@SCRIPT" + script + "'";
				}
				else
					script = "";
				if (ColumnName == null && script.isEmpty())
					continue;
				sqlSELECT.append(script).append(" AS \"").append(m_synonym).append(pfiName).append("\",")
					.append("' '").append(" AS \"").append(pfiName).append("\",");
				int scriptDisplayType = getDisplayTypeFromPattern(formatPattern);
				pdc = new PrintDataColumn(AD_PrintFormatItem_ID, -1, pfiName, scriptDisplayType, FieldLength, orderName, isPageBreak);
				synonymNext();
			}
			else if (AD_Reference_ID == DisplayType.TableDir
				|| (AD_Reference_ID == DisplayType.Search && AD_Reference_Value_ID == 0))
			{
				String eSql = derivedAlias.equals(ColumnName)
					? MLookupFactory.getLookup_TableDirEmbed(m_language, ColumnName, tableName, true)
					: MLookupFactory.getLookup_TableDirEmbed(m_language, ColumnName, tableName, "(" + qualifiedCol + ")", true);
				if (Util.isEmpty(eSql))
					eSql = qualifiedCol;
				String display = derivedAlias;
				sqlSELECT.append("(").append(eSql).append(") AS ").append(m_synonym).append(display).append(",")
					.append(qualifiedCol).append(" AS ").append(derivedAlias).append(",");
				orderName = m_synonym + display;
				pdc = new PrintDataColumn(AD_PrintFormatItem_ID, 0, ColumnName, AD_Reference_ID, FieldLength, orderName, isPageBreak);
				synonymNext();
			}
			else if (AD_Reference_ID == DisplayType.Table
				|| (AD_Reference_ID == DisplayType.Search && AD_Reference_Value_ID != 0))
			{
				String eSql = MLookupFactory.getLookup_TableEmbed(m_language, derivedAlias, tableName, AD_Reference_Value_ID, true);
				if (Util.isEmpty(eSql))
					eSql = qualifiedCol;
				String display = derivedAlias;
				sqlSELECT.append("(").append(eSql).append(") AS ").append(m_synonym).append(display).append(",")
					.append(qualifiedCol).append(" AS ").append(derivedAlias).append(",");
				orderName = m_synonym + display;
				TableReference tr = getTableReference(AD_Reference_Value_ID);
				pdc = new PrintDataColumn(AD_PrintFormatItem_ID, 0, ColumnName, AD_Reference_ID, FieldLength, orderName, isPageBreak, tr.KeyColumn);
				synonymNext();
			}
			else if (DisplayType.isChosenMultipleSelection(AD_Reference_ID))
			{
				boolean isOracle = DB.isOracle();
				String lookupValue = isOracle ? "NVL(TO_CHAR(" + qualifiedCol + "), '')" : "NVL(" + qualifiedCol + "::text,'')";
				String csvValuesSql = isOracle
					? "(select trim(regexp_substr(replace(" + lookupValue + ", ' ', ''), '[^,]+', 1, level)) from dual connect by regexp_substr(replace(" + lookupValue + ", ' ', ''), '[^,]+', 1, level) is not null)"
					: "string_to_array(replace(" + lookupValue + ", ' ', ''), ',')";
				String eSql;
				String foreignKeyColumn = null;
				if (DisplayType.isList(AD_Reference_ID) || AD_Reference_Value_ID <= 0)
				{
					if (Env.isBaseLanguage(m_language, "AD_Ref_List"))
					{
						eSql = isOracle
							? "(select LISTAGG(rl.Name, ', ') WITHIN GROUP (ORDER BY rl.Name) from AD_Ref_List rl where rl.AD_Reference_ID = " + AD_Reference_Value_ID + " and rl.Value in " + csvValuesSql + ")"
							: "(select string_agg(rl.Name, ', ' order by rl.Name) from AD_Ref_List rl where rl.AD_Reference_ID = " + AD_Reference_Value_ID + " and rl.Value = any(" + csvValuesSql + "))";
					}
					else
					{
						String translatedName = "NVL(trl.Name, rl.Name)";
						eSql = isOracle
							? "(select LISTAGG(" + translatedName + ", ', ') WITHIN GROUP (ORDER BY " + translatedName + ") from AD_Ref_List rl left join AD_Ref_List_Trl trl on trl.AD_Ref_List_ID = rl.AD_Ref_List_ID and trl.AD_Language = " + DB.TO_STRING(m_language.getAD_Language()) + " where rl.AD_Reference_ID = " + AD_Reference_Value_ID + " and rl.Value in " + csvValuesSql + ")"
							: "(select string_agg(" + translatedName + ", ', ' order by " + translatedName + ") from AD_Ref_List rl left join AD_Ref_List_Trl trl on trl.AD_Ref_List_ID = rl.AD_Ref_List_ID and trl.AD_Language = " + DB.TO_STRING(m_language.getAD_Language()) + " where rl.AD_Reference_ID = " + AD_Reference_Value_ID + " and rl.Value = any(" + csvValuesSql + "))";
					}
				}
				else
				{
					TableReference tr = getTableReference(AD_Reference_Value_ID);
					foreignKeyColumn = tr.KeyColumn;
					StringBuilder trlJoin = new StringBuilder();
					String translatedDisplay = buildChosenMultiSelectDisplaySQL(tr, "t", m_language, trlJoin);
					eSql = isOracle
						? "(select LISTAGG(TO_CHAR(" + translatedDisplay + "), ', ') WITHIN GROUP (ORDER BY TO_CHAR(" + translatedDisplay + ")) from " + tr.TableName + " t" + trlJoin + " where TO_CHAR(t." + tr.KeyColumn + ") in " + csvValuesSql + ")"
						: "(select string_agg((" + translatedDisplay + ")::text, ', ' order by (" + translatedDisplay + ")::text) from " + tr.TableName + " t" + trlJoin + " where t." + tr.KeyColumn + "::text = any(" + csvValuesSql + "))";
				}
				sqlSELECT.append(eSql).append(" AS ").append(m_synonym).append(derivedAlias).append(",")
					.append(qualifiedCol).append(" AS ").append(derivedAlias).append(",");
				orderName = m_synonym + derivedAlias;
				pdc = foreignKeyColumn != null
					? new PrintDataColumn(AD_PrintFormatItem_ID, 0, ColumnName, DisplayType.Text, FieldLength, orderName, isPageBreak, foreignKeyColumn)
					: new PrintDataColumn(AD_PrintFormatItem_ID, 0, ColumnName, DisplayType.Text, FieldLength, orderName, isPageBreak);
				synonymNext();
			}
			else if (DisplayType.isList(AD_Reference_ID)
				|| (AD_Reference_ID == DisplayType.Button && AD_Reference_Value_ID != 0))
			{
				if (Env.isBaseLanguage(m_language, "AD_Ref_List"))
				{
					sqlSELECT.append(m_synonym).append(".Name AS ").append(m_synonym).append("Name,");
					orderName = m_synonym + "Name";
					sqlFROM.append(" LEFT OUTER JOIN AD_Ref_List ").append(m_synonym)
						.append(" ON (").append(qualifiedCol).append("=").append(m_synonym).append(".Value")
						.append(" AND ").append(m_synonym).append(".AD_Reference_ID=").append(AD_Reference_Value_ID).append(")");
				}
				else
				{
					sqlSELECT.append(m_synonym).append(".Name AS ").append(m_synonym).append("Name,");
					orderName = m_synonym + "Name";
					sqlFROM.append(" LEFT OUTER JOIN AD_Ref_List X").append(m_synonym)
						.append(" ON (").append(qualifiedCol).append("=X").append(m_synonym).append(".Value")
						.append(" AND X").append(m_synonym).append(".AD_Reference_ID=").append(AD_Reference_Value_ID).append(")");
					sqlFROM.append(" LEFT OUTER JOIN AD_Ref_List_Trl ").append(m_synonym)
						.append(" ON (X").append(m_synonym).append(".AD_Ref_List_ID=").append(m_synonym).append(".AD_Ref_List_ID")
						.append(" AND ").append(m_synonym).append(".AD_Language=").append(DB.TO_STRING(m_language.getAD_Language())).append(")");
				}
				sqlSELECT.append(qualifiedCol).append(" AS ").append(derivedAlias).append(",");
				pdc = new PrintDataColumn(AD_PrintFormatItem_ID, 0, ColumnName, AD_Reference_ID, FieldLength, orderName, isPageBreak);
				synonymNext();
			}
			else if (AD_Reference_ID == DisplayType.Location
				|| AD_Reference_ID == DisplayType.Account
				|| AD_Reference_ID == DisplayType.Locator
				|| AD_Reference_ID == DisplayType.PAttribute)
			{
				String refTable = "";
				String key = "";
				String display = "";
				String synonym = null;
				if (AD_Reference_ID == DisplayType.Location)
				{
					refTable = "C_Location";
					key = "C_Location_ID";
					display = "City";
					synonym = "Address";
				}
				else if (AD_Reference_ID == DisplayType.Account)
				{
					refTable = "C_ValidCombination";
					key = "C_ValidCombination_ID";
					display = "Combination";
				}
				else if (AD_Reference_ID == DisplayType.Locator)
				{
					refTable = "M_Locator";
					key = "M_Locator_ID";
					display = "Value";
				}
				else if (AD_Reference_ID == DisplayType.PAttribute)
				{
					refTable = "M_AttributeSetInstance";
					key = "M_AttributeSetInstance_ID";
					display = "Description";
					if (CLogMgt.isLevelFine())
						display += "||'{'||" + m_synonym + ".M_AttributeSetInstance_ID||'}'";
					synonym = "Description";
				}
				if (synonym == null)
					synonym = display;
				if ("City".equals(display))
					sqlSELECT.append("COALESCE(").append(m_synonym).append(".").append(display).append(", '.')");
				else
					sqlSELECT.append(m_synonym).append(".").append(display);
				sqlSELECT.append(" AS ").append(m_synonym).append(synonym).append(",")
					.append(qualifiedCol).append(" AS ").append(derivedAlias).append(",");
				orderName = m_synonym + synonym;
				// Always LEFT OUTER JOIN for Info Window columns so rows are never dropped
				sqlFROM.append(" LEFT OUTER JOIN ").append(refTable).append(" ").append(m_synonym)
					.append(" ON (").append(qualifiedCol).append("=").append(m_synonym).append(".").append(key).append(")");
				pdc = new PrintDataColumn(AD_PrintFormatItem_ID, 0, ColumnName, AD_Reference_ID, FieldLength, orderName, isPageBreak);
				synonymNext();
			}
			else
			{
				sqlSELECT.append(qualifiedCol).append(",");
				pdc = new PrintDataColumn(AD_PrintFormatItem_ID, 0, ColumnName, AD_Reference_ID, FieldLength, ColumnName, isPageBreak);
			}

			for (int i = 0; i < orderPfiIds.length; i++)
			{
				if (AD_PrintFormatItem_ID == orderPfiIds[i] && orderName != null)
				{
					if (isDesc)
						orderName += " DESC";
					orderColumns.set(i, orderName);
					break;
				}
			}

			pdc.setFormatPattern(formatPattern);
			pdc.setPrintFormatType(printFormatType);
			columns.add(pdc);
		}

		if (columns.isEmpty())
		{
			log.log(Level.SEVERE, "No Columns - Delete Report Format " + reportName + " and start again");
			return null;
		}

		StringBuilder finalSQL = new StringBuilder();
		finalSQL.append(sqlSELECT.substring(0, sqlSELECT.length() - 1)).append(sqlFROM);

		List<Object> combinedParams = new ArrayList<Object>(innerParams);
		if (query != null && query.isActive())
		{
			if (!tableName.equals(query.getTableName()))
				query.setTableName(tableName);
			SQLFragment outerFilter = pushedDownIndices.isEmpty()
				? query.getSQLFilter(true)
				: query.getSQLFilter(true, pushedDownIndices);
			if (outerFilter != null && !Util.isEmpty(outerFilter.sqlClause(), true))
			{
				finalSQL.append(" WHERE ").append(outerFilter.sqlClause());
				if (outerFilter.parameters() != null && !outerFilter.parameters().isEmpty())
					combinedParams.addAll(outerFilter.parameters());
			}
		}

		if (!orderColumns.isEmpty())
		{
			for (int i = 0; i < orderColumns.size(); i++)
			{
				if (i == 0)
					finalSQL.append(" ORDER BY ");
				else
					finalSQL.append(",");
				String by = orderColumns.get(i);
				if (Util.isEmpty(by))
					by = String.valueOf(i + 1);
				finalSQL.append(by);
			}
		}
		else if (!Util.isEmpty(defaultOrderBy, true))
		{
			finalSQL.append(" ORDER BY ").append(defaultOrderBy);
		}

		PrintData pd = new PrintData(ctx, reportName);
		PrintDataColumn[] info = columns.toArray(new PrintDataColumn[0]);
		pd.setColumnInfo(info);
		pd.setTableName(tableName);
		pd.setSQLClause(new SQLFragment(finalSQL.toString(), combinedParams));
		pd.setHasLevelNo(false);
		pd.setSummary(m_summary);

		if (log.isLoggable(Level.FINEST))
		{
			log.finest(finalSQL.toString());
			log.finest("Group=" + m_group);
		}
		return pd;
	}	//	getInfoWindowPrintDataInfo

	/**
	 * 	Rewrite Info Window tab-specific context tokens ({@code @1113|Var@}) to {@code @Var@}
	 * 	so Print Formats resolve them from window/global/criteria context instead of {@link Env#TAB_INFO}.
	 * 	Preserves escaped {@code @@} sequences.
	 * 	@param sql SQL fragment
	 * 	@return SQL fragment with {@code 1113|} prefix stripped from context variables
	 */
	private static String stripTabInfoContextPrefix(String sql)
	{
		if (sql == null || sql.indexOf('@') < 0)
			return sql;
		String tabInfoPrefix = Env.TAB_INFO + "|";
		if (sql.indexOf("@" + tabInfoPrefix) < 0)
			return sql;
		StringBuilder sb = new StringBuilder(sql.length());
		int i = 0;
		while (i < sql.length())
		{
			int at = sql.indexOf('@', i);
			if (at < 0)
			{
				sb.append(sql, i, sql.length());
				break;
			}
			if (at + 1 < sql.length() && sql.charAt(at + 1) == '@')
			{
				sb.append(sql, i, at + 2);
				i = at + 2;
				continue;
			}
			int end = sql.indexOf('@', at + 1);
			if (end < 0)
			{
				sb.append(sql, i, sql.length());
				break;
			}
			sb.append(sql, i, at);
			String token = sql.substring(at + 1, end);
			if (token.startsWith(tabInfoPrefix) && token.length() > tabInfoPrefix.length())
				token = token.substring(tabInfoPrefix.length());
			sb.append('@').append(token).append('@');
			i = end + 1;
		}
		return sb.toString();
	}	//	stripTabInfoContextPrefix

	/**
	 * 	Check if an Info Column uses a numeric or integer ID reference type.
	 * 	@param vo info column value object
	 * 	@return true if numeric or integer ID reference
	 */
	private static boolean isNumericOrIdReference(InfoColumnVO vo)
	{
		int refId = vo.getAD_Reference_ID();
		String colName = vo.getColumnName();
		return DisplayType.isNumeric(refId)
			|| refId == DisplayType.ID
			|| refId == DisplayType.TableDir
			|| refId == DisplayType.Location
			|| refId == DisplayType.Account
			|| refId == DisplayType.Locator
			|| refId == DisplayType.PAttribute
			|| ((refId == DisplayType.Table || refId == DisplayType.Search)
				&& colName != null && colName.endsWith("_ID"));
	}	//	isNumericOrIdReference

	/**
	 * 	Return a typed SQL NULL expression matching an Info Column's reference type
	 * 	so PostgreSQL and Oracle accept the derived column in DISTINCT, joins, and aggregates.
	 * 	@param vo info column value object
	 * 	@return SQL NULL expression
	 */
	private static String typedNullExpression(InfoColumnVO vo)
	{
		if (isNumericOrIdReference(vo))
			return "CAST(NULL AS NUMERIC)";
		if (DisplayType.isDate(vo.getAD_Reference_ID()))
			return "CAST(NULL AS TIMESTAMP)";
		return "NULL";
	}	//	typedNullExpression

	/**
	 * 	Strip a top-level (paren-depth 0, outside quotes) trailing {@code AS alias} from an Info Window SelectClause.
	 * 	@param selectClause raw select clause
	 * 	@return expression without trailing AS alias
	 */
	static String stripTrailingAlias(String selectClause)
	{
		if (selectClause == null)
			return null;
		String s = selectClause.trim();
		int depth = 0;
		boolean inQuote = false;
		int lastTopLevelEnd = 0;
		for (int i = 0; i < s.length(); i++)
		{
			char ch = s.charAt(i);
			if (ch == '\'')
			{
				inQuote = !inQuote;
			}
			else if (!inQuote)
			{
				if (ch == '(')
					depth++;
				else if (ch == ')')
				{
					depth--;
					if (depth == 0)
						lastTopLevelEnd = i + 1;
				}
			}
		}
		String tail = s.substring(lastTopLevelEnd);
		Matcher m = TRAILING_AS_ALIAS_PATTERN.matcher(tail);
		if (m.find())
			return (s.substring(0, lastTopLevelEnd) + tail.substring(0, m.start())).trim();
		return s;
	}	//	stripTrailingAlias

	private static final Set<String> SQL_KEYWORDS = Set.of(
		"AND", "OR", "NOT", "IS", "NULL", "IN", "LIKE", "ILIKE", "BETWEEN", "EXISTS",
		"SELECT", "DISTINCT", "FROM", "WHERE", "JOIN", "INNER", "LEFT", "RIGHT", "OUTER", "ON",
		"GROUP", "BY", "HAVING", "ORDER", "UNION", "ALL", "CASE", "WHEN", "THEN", "ELSE", "END",
		"TRUE", "FALSE", "ASC", "DESC", "ESCAPE", "CAST", "AS", "FETCH", "FIRST", "ONLY", "ROW", "ROWS"
	);

	private record DirectRestrictionAnalysis(String rewrittenSql, boolean canPushDown, Set<String> referencedColumns) {}

	private static boolean isSqlIdentStart(char ch)
	{
		return (ch >= 'a' && ch <= 'z') || (ch >= 'A' && ch <= 'Z') || ch == '_';
	}

	private static boolean isSqlIdentPart(char ch)
	{
		return isSqlIdentStart(ch) || (ch >= '0' && ch <= '9') || ch == '$';
	}

	private static boolean isPushableBaseColumn(String colName, String baseTableAlias,
		MTable baseTable, Map<String, InfoColumnVO> firstVoByColName)
	{
		if (baseTable == null || Util.isEmpty(colName, true))
			return false;
		MColumn col = baseTable.getColumn(colName);
		if (col == null || col.isVirtualColumn())
			return false;
		InfoColumnVO vo = firstVoByColName.get(colName.toUpperCase());
		if (vo == null)
			return true;
		String expr = stripTrailingAlias(vo.getSelectClause());
		if (Util.isEmpty(expr, true))
			return false;
		String trimmed = expr.trim();
		return trimmed.equalsIgnoreCase(colName)
			|| trimmed.equalsIgnoreCase(baseTableAlias + "." + colName);
	}

	/**
	 * 	Scan a direct/EXISTS MQuery SQL restriction (skipping literals and comments) to collect
	 * 	referenced base-table or Info Column identifiers and rewrite pushable references to
	 * 	{@code baseTableAlias.colName} for inner WHERE push-down.
	 */
	private static DirectRestrictionAnalysis analyzeDirectRestriction(
		String sql, String tableName, String baseTableAlias,
		MTable baseTable, Map<String, InfoColumnVO> firstVoByColName)
	{
		if (Util.isEmpty(sql, true))
			return new DirectRestrictionAnalysis(sql, false, Set.of());

		StringBuilder rewritten = new StringBuilder(sql.length() + 16);
		Set<String> refCols = new LinkedHashSet<>();
		boolean canPushDown = baseTableAlias != null && baseTable != null;
		int len = sql.length();
		int i = 0;
		int depth = 0;
		int[] selectAtDepth = new int[32];
		int selectDepth = 0;

		while (i < len)
		{
			char ch = sql.charAt(i);
			if (ch == '\'')
			{
				int start = i++;
				while (i < len)
				{
					if (sql.charAt(i) == '\'')
					{
						if (i + 1 < len && sql.charAt(i + 1) == '\'')
						{
							i += 2;
							continue;
						}
						i++;
						break;
					}
					i++;
				}
				rewritten.append(sql, start, i);
				continue;
			}
			if (ch == '"')
			{
				int start = i++;
				while (i < len)
				{
					if (sql.charAt(i) == '"')
					{
						if (i + 1 < len && sql.charAt(i + 1) == '"')
						{
							i += 2;
							continue;
						}
						i++;
						break;
					}
					i++;
				}
				rewritten.append(sql, start, i);
				continue;
			}
			if (ch == '-' && i + 1 < len && sql.charAt(i + 1) == '-')
			{
				int start = i;
				i += 2;
				while (i < len && sql.charAt(i) != '\n')
					i++;
				rewritten.append(sql, start, i);
				continue;
			}
			if (ch == '/' && i + 1 < len && sql.charAt(i + 1) == '*')
			{
				int start = i;
				i += 2;
				while (i + 1 < len && !(sql.charAt(i) == '*' && sql.charAt(i + 1) == '/'))
					i++;
				i = (i + 1 < len) ? i + 2 : len;
				rewritten.append(sql, start, i);
				continue;
			}
			if (ch == '(')
			{
				depth++;
				if (depth < selectAtDepth.length)
					selectAtDepth[depth] = 0;
				else
					canPushDown = false;
				rewritten.append(ch);
				i++;
				continue;
			}
			if (ch == ')')
			{
				if (depth > 0 && depth < selectAtDepth.length && selectAtDepth[depth] > 0)
				{
					selectDepth -= selectAtDepth[depth];
					selectAtDepth[depth] = 0;
				}
				if (depth > 0)
					depth--;
				rewritten.append(ch);
				i++;
				continue;
			}
			if (isSqlIdentStart(ch))
			{
				int start = i++;
				while (i < len && isSqlIdentPart(sql.charAt(i)))
					i++;
				String ident = sql.substring(start, i);
				if (i < len && sql.charAt(i) == '.')
				{
					int dotIdx = i;
					int j = i + 1;
					if (j < len && isSqlIdentStart(sql.charAt(j)))
					{
						while (j < len && isSqlIdentPart(sql.charAt(j)))
							j++;
						String col = sql.substring(dotIdx + 1, j);
						if (ident.equalsIgnoreCase(tableName))
						{
							refCols.add(col);
							if (canPushDown && isPushableBaseColumn(col, baseTableAlias, baseTable, firstVoByColName))
								rewritten.append(baseTableAlias).append('.').append(col);
							else
							{
								canPushDown = false;
								rewritten.append(ident).append('.').append(col);
							}
						}
						else
						{
							rewritten.append(ident).append('.').append(col);
						}
						i = j;
						continue;
					}
				}
				String upper = ident.toUpperCase();
				if ("SELECT".equals(upper))
				{
					if (depth < selectAtDepth.length)
					{
						selectAtDepth[depth]++;
						selectDepth++;
					}
					else
					{
						canPushDown = false;
					}
					rewritten.append(ident);
					continue;
				}
				int peek = i;
				while (peek < len && Character.isWhitespace(sql.charAt(peek)))
					peek++;
				boolean isFuncCall = peek < len && sql.charAt(peek) == '(';
				if (selectDepth == 0 && !isFuncCall && !SQL_KEYWORDS.contains(upper))
				{
					boolean inInfoCols = firstVoByColName.containsKey(upper);
					boolean inBaseTable = baseTable != null && baseTable.getColumn(ident) != null;
					if (inInfoCols || inBaseTable)
					{
						refCols.add(ident);
						if (canPushDown && isPushableBaseColumn(ident, baseTableAlias, baseTable, firstVoByColName))
							rewritten.append(baseTableAlias).append('.').append(ident);
						else
						{
							canPushDown = false;
							rewritten.append(ident);
						}
						continue;
					}
				}
				rewritten.append(ident);
				continue;
			}
			rewritten.append(ch);
			i++;
		}
		return new DirectRestrictionAnalysis(rewritten.toString(), canPushDown, refCols);
	}	//	analyzeDirectRestriction

	/**
	 * 	Extract base column name from a restriction column expression (strips TRUNC(...) and table prefix).
	 * 	@param colExpr column expression
	 * 	@return base column name or null
	 */
	private static String extractBaseColumnName(String colExpr)
	{
		if (Util.isEmpty(colExpr, true))
			return null;
		String s = colExpr.trim();
		if (s.length() > 7 && s.substring(0, 6).equalsIgnoreCase("TRUNC(") && s.endsWith(")"))
			s = s.substring(6, s.length() - 1).trim();
		int dot = s.lastIndexOf('.');
		if (dot >= 0 && dot < s.length() - 1)
			s = s.substring(dot + 1).trim();
		return s;
	}	//	extractBaseColumnName

	/**
	 * 	Split a SQL expression list on top-level commas (outside parentheses and single-quoted literals).
	 * 	@param sql SQL expression list
	 * 	@return list of raw token substrings
	 */
	private static List<String> splitTopLevelCommas(String sql)
	{
		List<String> parts = new ArrayList<>();
		int depth = 0;
		boolean inQuote = false;
		int start = 0;
		for (int i = 0; i < sql.length(); i++)
		{
			char ch = sql.charAt(i);
			if (ch == '\'')
			{
				if (inQuote && i + 1 < sql.length() && sql.charAt(i + 1) == '\'')
					i++;
				else
					inQuote = !inQuote;
			}
			else if (!inQuote)
			{
				if (ch == '(')
					depth++;
				else if (ch == ')' && depth > 0)
					depth--;
				else if (ch == ',' && depth == 0)
				{
					parts.add(sql.substring(start, i));
					start = i + 1;
				}
			}
		}
		parts.add(sql.substring(start));
		return parts;
	}	//	splitTopLevelCommas

	private static final Pattern GROUP_BY_PATTERN = Pattern.compile("\\bGROUP\\s+BY\\b", Pattern.CASE_INSENSITIVE);

	/**
	 * 	Check whether a SQL OtherClause contains a GROUP BY keyword outside string literals and comments.
	 * 	@param otherClause SQL OtherClause
	 * 	@return true if a GROUP BY clause is present
	 */
	public static boolean containsGroupByClause(String otherClause)
	{
		if (Util.isEmpty(otherClause, true))
			return false;
		StringBuilder stripped = new StringBuilder(otherClause.length());
		int len = otherClause.length();
		int i = 0;
		while (i < len)
		{
			char ch = otherClause.charAt(i);
			if (ch == '\'')
			{
				i++;
				while (i < len)
				{
					if (otherClause.charAt(i) == '\'')
					{
						if (i + 1 < len && otherClause.charAt(i + 1) == '\'')
						{
							i += 2;
							continue;
						}
						i++;
						break;
					}
					i++;
				}
				stripped.append(' ');
			}
			else if (ch == '-' && i + 1 < len && otherClause.charAt(i + 1) == '-')
			{
				i += 2;
				while (i < len && otherClause.charAt(i) != '\n')
					i++;
				stripped.append(' ');
			}
			else if (ch == '/' && i + 1 < len && otherClause.charAt(i + 1) == '*')
			{
				i += 2;
				while (i + 1 < len && !(otherClause.charAt(i) == '*' && otherClause.charAt(i + 1) == '/'))
					i++;
				i = (i + 1 < len) ? i + 2 : len;
				stripped.append(' ');
			}
			else
			{
				stripped.append(ch);
				i++;
			}
		}
		return GROUP_BY_PATTERN.matcher(stripped).find();
	}	//	containsGroupByClause

	/**
	 * 	Scan a SQL fragment (skipping single-quoted literals, comments, and escaped {@code @@})
	 * 	for context variables that cannot be resolved from {@code ctx} / {@code windowNo}.
	 * 	@param ctx context
	 * 	@param windowNo window number
	 * 	@param sql SQL fragment (e.g. FromClause, WhereClause, OtherClause)
	 * 	@return comma-separated unresolved {@code @Var@} tokens, or {@code null} if all resolve
	 */
	public static String findUnresolvedContextVariables(Properties ctx, int windowNo, String sql)
	{
		if (Util.isEmpty(sql, true) || sql.indexOf('@') < 0)
			return null;
		String normalized = stripTabInfoContextPrefix(sql);
		Set<String> unresolved = new LinkedHashSet<>();
		int len = normalized.length();
		int i = 0;
		while (i < len)
		{
			char ch = normalized.charAt(i);
			if (ch == '\'')
			{
				i++;
				while (i < len)
				{
					if (normalized.charAt(i) == '\'')
					{
						if (i + 1 < len && normalized.charAt(i + 1) == '\'')
						{
							i += 2;
							continue;
						}
						i++;
						break;
					}
					i++;
				}
			}
			else if (ch == '-' && i + 1 < len && normalized.charAt(i + 1) == '-')
			{
				i += 2;
				while (i < len && normalized.charAt(i) != '\n')
					i++;
			}
			else if (ch == '/' && i + 1 < len && normalized.charAt(i + 1) == '*')
			{
				i += 2;
				while (i + 1 < len && !(normalized.charAt(i) == '*' && normalized.charAt(i + 1) == '/'))
					i++;
				i = (i + 1 < len) ? i + 2 : len;
			}
			else if (ch == '@')
			{
				if (i + 1 < len && normalized.charAt(i + 1) == '@')
				{
					i += 2;
					continue;
				}
				int end = normalized.indexOf('@', i + 1);
				if (end < 0)
					break;
				String token = normalized.substring(i, end + 1);
				String parsed = Env.parseContextForSql(ctx, windowNo, token, false, false, new ArrayList<>());
				if (Util.isEmpty(parsed))
					unresolved.add(token);
				i = end + 1;
			}
			else
			{
				i++;
			}
		}
		return unresolved.isEmpty() ? null : String.join(", ", unresolved);
	}	//	findUnresolvedContextVariables

	/**
	 * 	Perform static checks on an Info Window's SQL configuration before creating a Print Format.
	 * 	@param ctx context
	 * 	@param iw info window
	 * 	@param windowNo window number
	 * 	@return localized error message with reason and hint, or {@code null} if valid
	 */
	public static String validateInfoWindowConfiguration(Properties ctx, MInfoWindow iw, int windowNo)
	{
		if (iw == null || !iw.isValid())
			return Msg.getElement(ctx, "AD_InfoWindow_ID") + " is not valid";
		MUserDefInfo userDef = MUserDefInfo.getBestMatch(ctx, iw.getAD_InfoWindow_ID());
		String fromClause = (userDef != null && !Util.isEmpty(userDef.getFromClause(), true))
			? userDef.getFromClause()
			: iw.getFromClause();
		if (Util.isEmpty(fromClause, true))
			return Msg.getElement(ctx, "AD_InfoWindow_ID") + " FromClause is empty";

		String unresolvedFrom = findUnresolvedContextVariables(ctx, windowNo, fromClause);
		if (unresolvedFrom != null)
			return Msg.getMsg(ctx, "InfoWindowPFUnresolvedContext", new Object[] { unresolvedFrom, "FromClause" });
		String unresolvedWhere = findUnresolvedContextVariables(ctx, windowNo, iw.getWhereClause());
		if (unresolvedWhere != null)
			return Msg.getMsg(ctx, "InfoWindowPFUnresolvedContext", new Object[] { unresolvedWhere, "WhereClause" });
		String unresolvedOther = findUnresolvedContextVariables(ctx, windowNo, iw.getOtherClause());
		if (unresolvedOther != null)
			return Msg.getMsg(ctx, "InfoWindowPFUnresolvedContext", new Object[] { unresolvedOther, "OtherClause" });
		return null;
	}	//	validateInfoWindowConfiguration

	/**
	 * 	Validate an Info Window backed Print Format by running static checks and a zero-row SQL dry run
	 * 	({@code SELECT * FROM (<generatedSQL>) pf_chk WHERE 1=0}) so database-specific SQL errors
	 * 	(e.g. GROUP BY, DISTINCT/ORDER BY, invalid expressions) are caught before saving.
	 * 	@param ctx context
	 * 	@param format print format (already saved with its items in {@code trxName})
	 * 	@param iw info window
	 * 	@param windowNo window number
	 * 	@param trxName transaction name
	 * 	@return localized error message, or {@code null} if valid
	 */
	public static String validateInfoWindowPrintFormat(Properties ctx, MPrintFormat format,
		MInfoWindow iw, int windowNo, String trxName)
	{
		String configErr = validateInfoWindowConfiguration(ctx, iw, windowNo);
		if (configErr != null)
			return configErr;
		String tableName = MTable.getTableName(ctx, iw.getAD_Table_ID());
		if (Util.isEmpty(tableName, true))
			return Msg.getElement(ctx, "AD_InfoWindow_ID") + " table not found";

		DataEngine de = new DataEngine(format.getLanguage(), trxName, windowNo);
		PrintData pd = de.getInfoWindowPrintDataInfo(ctx, format, new MQuery(tableName), format.getName(), null);
		if (pd == null || pd.getSQLClause() == null || Util.isEmpty(pd.getSQLClause().sqlClause(), true))
			return Msg.getMsg(ctx, "InfoWindowPFNoColumns");

		String dryRunSql = "SELECT * FROM (" + pd.getSQLClause().sqlClause() + ") pf_chk WHERE 1=0";
		Trx trx = !Util.isEmpty(trxName, true) ? Trx.get(trxName, false) : null;
		Savepoint savepoint = null;
		PreparedStatement pstmt = null;
		ResultSet rs = null;
		try
		{
			if (trx != null)
				savepoint = trx.setSavepoint(null);
			pstmt = DB.prepareStatement(dryRunSql, trxName);
			List<Object> params = pd.getSQLClause().parameters();
			if (params != null && !params.isEmpty())
				DB.setParameters(pstmt, params);
			rs = pstmt.executeQuery();
			if (trx != null && savepoint != null)
				trx.releaseSavepoint(savepoint);
			return null;
		}
		catch (SQLException e)
		{
			if (trx != null && savepoint != null)
			{
				try
				{
					trx.rollback(savepoint);
				}
				catch (SQLException rollbackEx)
				{
					log.log(Level.WARNING, "Failed to rollback savepoint after dry-run error", rollbackEx);
				}
			}
			if (log.isLoggable(Level.WARNING))
				log.log(Level.WARNING, "InfoWindow PrintFormat dry-run failed: " + dryRunSql, e);
			return Msg.getMsg(ctx, "InfoWindowPFSQLValidationError", new Object[] { iw.getName(), e.getMessage() });
		}
		finally
		{
			DB.close(rs, pstmt);
		}
	}	//	validateInfoWindowPrintFormat

	/**
	 * 	Map Info Window OrderByClause tokens to outer derived-table aliases.
	 * 	Prefers already-projected columns in {@code innerCols}, falling back to accessible columns in
	 * 	{@code allAccessibleCols} (collected into {@code extraColsOut} for the caller to project).
	 * 	Returns null if any token cannot be mapped cleanly to an accessible Info Column.
	 */
	private static String mapInfoWindowOrderBy(String orderByClause, String tableName,
		Map<Integer, InfoColumnVO> innerCols, Map<Integer, InfoColumnVO> allAccessibleCols,
		Map<Integer, String> aliasById, List<InfoColumnVO> extraColsOut)
	{
		List<String> parts = splitTopLevelCommas(orderByClause);
		StringBuilder sb = new StringBuilder();
		for (String rawPart : parts)
		{
			String part = rawPart.trim();
			if (part.isEmpty())
				continue;
			String dir = "";
			Matcher m = TRAILING_ORDER_DIR_PATTERN.matcher(part);
			if (m.find())
			{
				dir = " " + m.group(1).toUpperCase();
				part = part.substring(0, m.start()).trim();
			}
			InfoColumnVO matchedVo = findMatchingInfoColumn(part, innerCols.values());
			if (matchedVo == null && allAccessibleCols != null)
			{
				matchedVo = findMatchingInfoColumn(part, allAccessibleCols.values());
				if (matchedVo != null && extraColsOut != null && !innerCols.containsKey(matchedVo.getAD_InfoColumn_ID()))
					extraColsOut.add(matchedVo);
			}
			String matchedAlias = matchedVo != null ? aliasById.get(matchedVo.getAD_InfoColumn_ID()) : null;
			if (matchedAlias == null)
				return null;
			if (sb.length() > 0)
				sb.append(", ");
			sb.append(tableName).append(".").append(matchedAlias).append(dir);
		}
		return sb.length() > 0 ? sb.toString() : null;
	}	//	mapInfoWindowOrderBy

	private static InfoColumnVO findMatchingInfoColumn(String token, Iterable<InfoColumnVO> cols)
	{
		for (InfoColumnVO vo : cols)
		{
			String expr = stripTrailingAlias(vo.getSelectClause());
			if (token.equalsIgnoreCase(expr) || token.equalsIgnoreCase(vo.getColumnName()))
				return vo;
		}
		return null;
	}	//	findMatchingInfoColumn

	/**
	 * Try to determine the display type from a pattern
	 * - try a DecimalFormat if the pattern contains any of the characters # 0
	 * - try a SimpleDateFormat if the pattern contains any of the characters y M d h H m s S
	 * - otherwise (or if the format is not valid) return Text
	 * @param pattern
	 * @return DateTime for a SimpleDateFormat, Number for a DecimalFormat, otherwise Text
	 */
	private int getDisplayTypeFromPattern(String pattern) {
		if (! Util.isEmpty(pattern, true)) {
 			if (pattern.matches(".*[#0].*")) {
 		        try {
 	                new DecimalFormat(pattern);
 	                return DisplayType.Number;
	            } catch (Exception ex) {}
 			} else if (pattern.matches(".*[yMdhHmsS].*")) {
	            try {
		            new SimpleDateFormat(pattern);
		            return DisplayType.DateTime;
	            } catch (Exception ex) {}
	        }
		}
        return DisplayType.Text;
    }

	/**
	 *	Next Synonym.<br/>
	 * 	Creates next synonym A..Z AA..ZZ AAA..ZZZ
	 */
	private void synonymNext()
	{
		int length = m_synonym.length();
		char cc = m_synonym.charAt(0);
		if (cc == 'Z')
		{
			cc = 'A';
			length++;
		}
		else
		{
			cc++;
			// Refs #6532
			if (cc == 'X')
				cc++;
		}

		//
		m_synonym = String.valueOf(cc);
		for (int i = 1; i < length; i++) {
			m_synonym += String.valueOf(cc);
		}
	}	//	synonymNext

	/**
	 * 	Build a PostgreSQL/Oracle compatible SQL display expression for a {@link TableReference}
	 * 	used inside a Chosen Multiple Selection subquery. When {@code AD_Display} points to the
	 * 	table's key or UUID column (e.g. {@code C_BPartner (Trx)}), resolves the table's identifier
	 * 	columns just like {@link MLookupFactory}.
	 * 	@param tr table reference metadata
	 * 	@param tableAlias alias of the referenced table in the subquery
	 * 	@param language target display language
	 * 	@param trlJoin out-parameter populated with a {@code _Trl} INNER JOIN when needed
	 * 	@return SQL display expression
	 */
	private static String buildChosenMultiSelectDisplaySQL(TableReference tr, String tableAlias, Language language, StringBuilder trlJoin)
	{
		if (tr == null || Util.isEmpty(tr.TableName, true) || Util.isEmpty(tr.DisplayColumn, true))
			return tableAlias + "." + (tr != null ? tr.KeyColumn : "");

		boolean showID = tr.DisplayColumn.equalsIgnoreCase(tr.TableName + "_ID")
			|| tr.DisplayColumn.equalsIgnoreCase(PO.getUUIDColumnName(tr.TableName));

		String displayExpr = null;
		boolean isTranslated = false;
		if (showID)
		{
			MTable table = MTable.get(Env.getCtx(), tr.TableName);
			if (table != null)
			{
				String[] idColumns = table.getIdentifierColumns();
				if (idColumns != null && idColumns.length > 0)
				{
					String separator = MSysConfig.getValue(MSysConfig.IDENTIFIER_SEPARATOR, "_", Env.getAD_Client_ID(Env.getCtx()));
					boolean useTrl = !Env.isBaseLanguage(language, tr.TableName);
					StringBuilder sb = new StringBuilder();
					for (String idColName : idColumns)
					{
						MColumn col = table.getColumn(idColName);
						if (col == null)
							continue;
						if (sb.length() > 0)
							sb.append(" || '").append(separator).append("' || ");
						String colExpr = col.isVirtualColumn() ? col.getColumnSQL(true) : tableAlias + "." + col.getColumnName();
						String partExpr;
						if (col.isTranslated() && useTrl && !col.isVirtualColumn())
						{
							partExpr = "trl." + col.getColumnName();
							isTranslated = true;
						}
						else if (!col.isVirtualColumn()
							&& (col.getAD_Reference_ID() == DisplayType.TableDir
								|| (col.getAD_Reference_ID() == DisplayType.Search && col.getAD_Reference_Value_ID() == 0))
							&& col.getColumnName().endsWith("_ID"))
						{
							String embed = MLookupFactory.getLookup_TableDirEmbed(language, col.getColumnName(), tableAlias, col.getColumnName(), true);
							partExpr = !Util.isEmpty(embed, true)
								? "(" + embed + ")"
								: DB.TO_CHAR(colExpr, col.getAD_Reference_ID(), language.getAD_Language());
						}
						else if (DisplayType.isDate(col.getAD_Reference_ID())
							|| DisplayType.isNumeric(col.getAD_Reference_ID())
							|| DisplayType.isID(col.getAD_Reference_ID()))
						{
							partExpr = DB.TO_CHAR(colExpr, col.getAD_Reference_ID(), language.getAD_Language());
						}
						else if (DisplayType.isList(col.getAD_Reference_ID()) && col.getAD_Reference_Value_ID() > 0)
						{
							String embed = MLookupFactory.getLookup_ListEmbed(language, col.getAD_Reference_Value_ID(), colExpr);
							partExpr = !Util.isEmpty(embed, true) ? "(" + embed + ")" : colExpr;
						}
						else
						{
							partExpr = colExpr;
						}
						if (idColumns.length > 1)
							sb.append("NVL(").append(partExpr).append(", '')");
						else
							sb.append(partExpr);
					}
					if (sb.length() > 0)
					{
						displayExpr = sb.toString();
						if (isTranslated)
						{
							String realKeyCol = (tr.KeyColumn.endsWith("_ID") || tr.KeyColumn.endsWith("_UU"))
								? tr.KeyColumn
								: (table.isUUIDKeyTable() ? PO.getUUIDColumnName(tr.TableName) : tr.TableName + "_ID");
							trlJoin.append(" INNER JOIN ").append(tr.TableName).append("_Trl trl ON (")
								.append(tableAlias).append(".").append(realKeyCol).append("=trl.").append(realKeyCol)
								.append(" AND trl.AD_Language=").append(DB.TO_STRING(language.getAD_Language())).append(")");
						}
					}
				}
			}
		}

		if (displayExpr == null)
		{
			if (tr.IsTranslated && !Env.isBaseLanguage(language, tr.TableName))
			{
				MTable table = MTable.get(Env.getCtx(), tr.TableName);
				String realKeyCol = (tr.KeyColumn.endsWith("_ID") || tr.KeyColumn.endsWith("_UU"))
					? tr.KeyColumn
					: (table != null && table.isUUIDKeyTable() ? PO.getUUIDColumnName(tr.TableName) : tr.TableName + "_ID");
				trlJoin.append(" INNER JOIN ").append(tr.TableName).append("_Trl trl ON (")
					.append(tableAlias).append(".").append(realKeyCol).append("=trl.").append(realKeyCol)
					.append(" AND trl.AD_Language=").append(DB.TO_STRING(language.getAD_Language())).append(")");
				displayExpr = "trl." + tr.DisplayColumn;
			}
			else
			{
				displayExpr = tableAlias + "." + tr.DisplayColumn;
			}
		}

		return tr.IsValueDisplayed
			? "NVL(" + tableAlias + ".Value,'') || CASE WHEN NVL(" + tableAlias + ".Value,'') <> '' THEN ' - ' ELSE '' END || NVL(" + displayExpr + ", '')"
			: displayExpr;
	}	//	buildChosenMultiSelectDisplaySQL

	/**
	 *	Get TableName and ColumnName for Reference Tables.
	 *  @param AD_Reference_Value_ID reference value
	 *	@return 0=TableName, 1=KeyColumn, 2=DisplayColumn
	 */
	public static TableReference getTableReference (int AD_Reference_Value_ID)
	{
		if (AD_Reference_Value_ID <= 0)
			throw new IllegalArgumentException("AD_Reference_Value_ID <= 0");
		//
		TableReference tr = new TableReference();
		//
		StringBuilder SQL = new StringBuilder("SELECT t.TableName, ck.ColumnName AS KeyColumn,")	//	1..2
			.append(" cd.ColumnName AS DisplayColumn, rt.IsValueDisplayed, cd.IsTranslated ")
			.append("FROM AD_Ref_Table rt")
			.append(" INNER JOIN AD_Table t ON (rt.AD_Table_ID = t.AD_Table_ID)")
			.append(" INNER JOIN AD_Column ck ON (rt.AD_Key = ck.AD_Column_ID)")
			.append(" INNER JOIN AD_Column cd ON (rt.AD_Display = cd.AD_Column_ID) ")
			.append("WHERE rt.AD_Reference_ID=?")			//	1
			.append(" AND rt.IsActive = 'Y' AND t.IsActive = 'Y'");
		PreparedStatement pstmt = null;
		ResultSet rs = null;
		try
		{
			pstmt = DB.prepareStatement(SQL.toString(), null);
			pstmt.setInt (1, AD_Reference_Value_ID);
			rs = pstmt.executeQuery();
			if (rs.next())
			{
				tr.TableName = rs.getString(1);
				tr.KeyColumn = rs.getString(2);
				tr.DisplayColumn = rs.getString(3);
				tr.IsValueDisplayed = "Y".equals(rs.getString(4));
				tr.IsTranslated = "Y".equals(rs.getString(5));
			}
		}
		catch (SQLException ex)
		{
			log.log(Level.SEVERE, SQL.toString(), ex);
		}
		finally
		{
			DB.close(rs, pstmt);
			rs = null; pstmt = null;
		}
		return tr;
	}	//  getTableReference
	
	/**
	 * 	Load Data into PrintData
	 * 	@param pd print data with SQL and ColumnInfo set
	 *  @param format print format
	 */
	private void loadPrintData (PrintData pd, MPrintFormat format)
	{
		//	Translate Spool Output
		boolean translateSpool = pd.getTableName().equals("T_Spool");
		m_runningTotalString = Msg.getMsg(format.getLanguage(), "RunningTotal");
		int rowNo = 0;
		PrintDataColumn pdc = null;
		boolean hasLevelNo = pd.hasLevelNo();
		int levelNo = 0;
		int reportLineID = 0;
		ArrayList<PrintDataColumn> scriptColumns = new ArrayList<PrintDataColumn>();
		//
		int timeout = MSysConfig.getIntValue(MSysConfig.REPORT_LOAD_TIMEOUT_IN_SECONDS, DEFAULT_REPORT_LOAD_TIMEOUT_IN_SECONDS, Env.getAD_Client_ID(Env.getCtx()));
		PreparedStatement pstmt = null;
		ResultSet rs = null;
		SQLFragment sqlFragment = pd.getSQLClause();
		String sqlClause = sqlFragment.sqlClause();
		try
		{
			int maxRows = MSysConfig.getIntValue(MSysConfig.GLOBAL_MAX_REPORT_RECORDS, DEFAULT_GLOBAL_MAX_REPORT_RECORDS, Env.getAD_Client_ID(Env.getCtx()));
			if (maxRows > 0 && DB.getDatabase().isPagingSupported())
				sqlClause = DB.getDatabase().addPagingSQL(sqlClause, 1, maxRows+1);
			pstmt = DB.prepareNormalReadReplicaStatement(sqlClause, m_trxName);
			if (maxRows > 0 && ! DB.getDatabase().isPagingSupported())
				pstmt.setMaxRows(maxRows+1);
			if (timeout > 0)
				pstmt.setQueryTimeout(timeout);
			List<Object> sqlParams = sqlFragment.parameters();
			if (sqlParams != null && sqlParams.size() > 0)
			{
				DB.setParameters(pstmt, sqlParams);
			}
			rs = pstmt.executeQuery();

			boolean isExistsT_Report_PA_ReportLine_ID = false;
			if (pd.getTableName().equals("T_Report"))
			{
				ResultSetMetaData rsmd = rs.getMetaData();
				for (int i = 1; i <= rsmd.getColumnCount(); i++)
				{
					if (rsmd.getColumnLabel(i).equalsIgnoreCase("PA_ReportLine_ID"))
					{
						isExistsT_Report_PA_ReportLine_ID = true;
						break;
					}
				}
			}

			int cnt = 0;
			//	Row Loop
			while (rs.next())
			{
				cnt++;
				if (maxRows > 0 && cnt > maxRows)
					throw new AdempiereException(Msg.getMsg(Env.getCtx(), "ReportMaxRowsReached", new Object[] {maxRows}));
				if (hasLevelNo)
				{
					levelNo = rs.getInt("LevelNo");
					if (isExistsT_Report_PA_ReportLine_ID)
						reportLineID = rs.getInt("PA_ReportLine_ID");
				}
				else
					levelNo = 0;
				//	Check Group Change ----------------------------------------
				if (m_group.getGroupColumnCount() > 1)	//	one is GRANDTOTAL_
				{
					ArrayList<PrintDataColumn> changedGroups = new ArrayList<PrintDataColumn>();
					ArrayList<Object> changedValues = new ArrayList<Object>();
					boolean force = false;
					
					//	Check Columns for Function Columns
					for (int i = 0; i < pd.getColumnInfo().length; i++)	
					{
						PrintDataColumn group_pdc = pd.getColumnInfo()[i];
						if (!m_group.isGroupColumn(group_pdc.getAD_PrintFormatItem_ID()))
							continue;
						
						//	Group change
						Object value = m_group.groupChange(group_pdc.getAD_PrintFormatItem_ID(), rs.getObject(group_pdc.getAlias()), force);
						if (value != null)	//	Group change
						{
							changedGroups.add(group_pdc);
							changedValues.add(value);
							force = true; // all subsequent groups force change
						}
					}
					
					for (int j = changedGroups.size() - 1; j >= 0; j--) //	backwards (least group first)
					{
						PrintDataColumn group_pdc = changedGroups.get(j);
						Object value = changedValues.get(j);
						
							char[] functions = m_group.getFunctions(group_pdc.getAD_PrintFormatItem_ID());
							for (int f = 0; f < functions.length; f++)
							{
								printRunningTotal(pd, levelNo, rowNo++);
								pd.addRow(levelNo, functions[f]);
								//	get columns
								for (int c = 0; c < pd.getColumnInfo().length; c++)
								{
									pdc = pd.getColumnInfo()[c];
								//	log.fine("loadPrintData - PageBreak = " + pdc.isPageBreak());

									if (group_pdc.getAD_PrintFormatItem_ID() == pdc.getAD_PrintFormatItem_ID())
									{
										String valueString = value.toString();
										if (value instanceof Timestamp)
											valueString = DisplayType.getDateFormat(pdc.getDisplayType(), m_language, pdc.getFormatPattern()).format(value);
										if (format.getTableFormat().isPrintFunctionSymbols())		//	Translate Sum, etc.
											valueString	+= PrintDataFunction.getFunctionSymbol(functions[f]);
										pd.addNode(new PrintDataElement(pdc.getAD_PrintFormatItem_ID(), pdc.getColumnName(),
											valueString, DisplayType.String, false, pdc.isPageBreak(), pdc.getFormatPattern()));
									}
									else if (m_group.isFunctionColumn(pdc.getAD_PrintFormatItem_ID(), functions[f]))
									{
										pd.addNode(new PrintDataElement(pdc.getAD_PrintFormatItem_ID(), pdc.getColumnName(),
												m_group.getValue(group_pdc.getAD_PrintFormatItem_ID(), 
														pdc.getAD_PrintFormatItem_ID(), functions[f]), 
												PrintDataFunction.getFunctionDisplayType(functions[f], pdc.getDisplayType()), 
												false, pdc.isPageBreak(), pdc.getFormatPattern()));
									}
								}	//	 for all columns
							}	//	for all functions
							//	Reset Group Values
							for (int c = 0; c < pd.getColumnInfo().length; c++)
							{
								pdc = pd.getColumnInfo()[c];
								m_group.reset(group_pdc.getAD_PrintFormatItem_ID(), pdc.getAD_PrintFormatItem_ID());
							}
						}	//	Group change
				}	//	group change

				//	new row ---------------------------------------------------
				printRunningTotal(pd, levelNo, rowNo++);

				/** Report Summary FR [ 2011569 ]**/ 
				if (!m_summary)
					pd.addRow(false, levelNo, reportLineID);
				int counter = 1;
				//	get columns
				for (int i = 0; i < pd.getColumnInfo().length; i++)
				{
					pdc = pd.getColumnInfo()[i];
					PrintDataElement pde = null;

					//	Key Column - No DisplayColumn
					if (pdc.getAlias().equals(KEY))
					{
						if (pdc.getColumnName().endsWith("_ID"))
						{
							int id = rs.getInt(counter++);
							if (!rs.wasNull())
							{
								KeyNamePair pp = new KeyNamePair(id, KEY);	//	Key
								pde = new PrintDataElement(pdc.getAD_PrintFormatItem_ID(), pdc.getColumnName(), pp, pdc.getDisplayType(),
										true, pdc.isPageBreak(), pdc.getFormatPattern());
							}
						}
						else
						{
							String id = rs.getString(counter++);
							if (!rs.wasNull())
							{
								ValueNamePair pp = new ValueNamePair(id, KEY);	//	Key
								pde = new PrintDataElement(pdc.getAD_PrintFormatItem_ID(), pdc.getColumnName(), pp, pdc.getDisplayType(),
										true, pdc.isPageBreak(), pdc.getFormatPattern());
							}
						}
					}
					//	Non-Key Column
					else
					{
						//	Display and Value Column
						if (pdc.hasAlias())
						{
							int displayIndex = counter++;
							//	DisplayColumn first
							String display = rs.getString(displayIndex);
							if (pdc.getColumnName().endsWith("_ID"))
							{
								int id = rs.getInt(counter++);
								if (display != null && !rs.wasNull())
								{
									KeyNamePair pp = new KeyNamePair(id, display);
									pde = new PrintDataElement(pdc.getAD_PrintFormatItem_ID(), pdc.getColumnName(), pp, pdc.getDisplayType(), pdc.getFormatPattern(), pdc.getForeignColumnName());
								}
							}
							else
							{
								String id = rs.getString(counter++);
								if (display != null && !rs.wasNull())
								{
									/** START DEVCOFFEE: script column **/
									int displayType = pdc.getDisplayType();
									if(MPrintFormatItem.PRINTFORMATTYPE_Script.equalsIgnoreCase(pdc.getPrintFormatType())) {	// ScriptColumn	
										Object value = rs.getObject(displayIndex);
									
										if (display.startsWith("@SCRIPT")) {
											if(!scriptColumns.contains(pdc))
												scriptColumns.add(pdc);
											displayType = DisplayType.Text;
										}
										else {
											displayType = getDisplayType(value);
										}
										pde = new PrintDataElement(pdc.getAD_PrintFormatItem_ID(), pdc.getColumnName(), (Serializable) value, displayType, pdc.getFormatPattern());
									} else {
										ValueNamePair pp = new ValueNamePair(id, display);
										pde = new PrintDataElement(pdc.getAD_PrintFormatItem_ID(), pdc.getColumnName(), pp, displayType, pdc.getFormatPattern());
									}
								}
							}
						}
						//	Display Value only
						else
						{
							//	Transformation for Booleans
							if (pdc.getDisplayType() == DisplayType.YesNo)
							{
								String s = rs.getString(counter++);
								if (!rs.wasNull())
								{
									boolean b = s.equals("Y");
									pde = new PrintDataElement(pdc.getAD_PrintFormatItem_ID(), pdc.getColumnName(), Boolean.valueOf(b), pdc.getDisplayType(), pdc.getFormatPattern());
								}
							}
							else if (pdc.getDisplayType() == DisplayType.TextLong || (pdc.getDisplayType() == DisplayType.JSON && DB.isOracle()))
							{
								String value = "";
								if ("java.lang.String".equals(rs.getMetaData().getColumnClassName(counter)))
								{
									value = rs.getString(counter++);
								}
								else
								{
									Clob clob = rs.getClob(counter++);
									if (clob != null)
									{
										long length = clob.length();
										value = clob.getSubString(1, (int)length);
									}
								}
								pde = new PrintDataElement(pdc.getAD_PrintFormatItem_ID(), pdc.getColumnName(), value, pdc.getDisplayType(), pdc.getFormatPattern());
							}
                            // fix bug [ 1755592 ] Printing time in format
                            else if (pdc.getDisplayType() == DisplayType.DateTime)
                            {
                                Timestamp datetime = rs.getTimestamp(counter++);
                                pde = new PrintDataElement(pdc.getAD_PrintFormatItem_ID(), pdc.getColumnName(), datetime, pdc.getDisplayType(), pdc.getFormatPattern());
                            }
							else
							//	The general case
							{
								Object obj = rs.getObject(counter++);
								if (obj != null && obj instanceof String)
								{
									obj = ((String)obj).trim();
									if (((String)obj).length() == 0)
										obj = null;
								}
								if (obj != null)
								{
									//	Translate Spool Output
									if (translateSpool  && obj instanceof String)
									{
										String s = (String)obj;
										s = Msg.parseTranslation(pd.getCtx(), s);
										pde = new PrintDataElement(pdc.getAD_PrintFormatItem_ID(), pdc.getColumnName(), s, pdc.getDisplayType(), pdc.getFormatPattern());
									}
									else
										pde = new PrintDataElement(pdc.getAD_PrintFormatItem_ID(), pdc.getColumnName(), (Serializable)obj, pdc.getDisplayType(), pdc.getFormatPattern());
								}
							}
						}	//	Value only
					}	//	Non-Key Column
					if (pde != null)
					{
						/** Report Summary FR [ 2011569 ]**/ 
						if(!m_summary)
							pd.addNode(pde);
						m_group.addValue(pde.getAD_PrintFormatItem_ID(), pde.getFunctionValue());
					}
				}	//	for all columns

			}	//	for all rows
		}
		catch (SQLException e)
		{
			if (DB.getDatabase().isQueryTimeout(e))
				throw new AdempiereException(Msg.getMsg(Env.getCtx(), "ReportQueryTimeout", new Object[] {timeout}));
			log.log(Level.SEVERE, pdc + " - " + e.getMessage() + "\nSQL=" + sqlFragment.sqlClause());
			throw new AdempiereException(e);
		}
		finally
		{
			DB.close(rs, pstmt);
			rs = null; pstmt = null;
		}

		// Parse Script column values
		if(scriptColumns.size() > 0) {
			for(int i = 0; i < pd.getRowCount(); i++) {
				for(PrintDataColumn c : scriptColumns) {
					pd.setRowIndex(i);
					PrintDataElement e = (PrintDataElement) pd.getNodeByPrintFormatItemId(c.getAD_PrintFormatItem_ID());
					if(e == null)	// primarily on grouping rows, if no functions are assigned to the script column
						continue;
					Object value = parseVariable(e.getValueAsString().replace("@SCRIPT", ""), c, pd);
					Interpreter bsh = new Interpreter();
					try {
						value = bsh.eval(value.toString());
					}
					catch (EvalError err) {
						log.severe(err.getMessage());
					}
					e.setDisplayType(getDisplayType(value));
					if(value instanceof Serializable)
						e.setValue((Serializable) value);
					else
						e.setValue(Objects.toString(value, ""));
				}
			}
		}
		//	--	we have all rows - finish
		//	Check last Group Change
		if (m_group.getGroupColumnCount() > 1)	//	one is TOTAL
		{
			for (int i = pd.getColumnInfo().length-1; i >= 0; i--)	//	backwards (last group first)
			{
				PrintDataColumn group_pdc = pd.getColumnInfo()[i];
				if (!m_group.isGroupColumn(group_pdc.getAD_PrintFormatItem_ID()))
					continue;
				Object value = m_group.groupChange(group_pdc.getAD_PrintFormatItem_ID(), new Object(), false);
				if (value != null)	//	Group change
				{
					char[] functions = m_group.getFunctions(group_pdc.getAD_PrintFormatItem_ID());
					for (int f = 0; f < functions.length; f++)
					{
						printRunningTotal(pd, levelNo, rowNo++);
						pd.addRow(levelNo, functions[f]);
						//	get columns
						for (int c = 0; c < pd.getColumnInfo().length; c++)
						{
							pdc = pd.getColumnInfo()[c];
							if (group_pdc.getColumnName().equals(pdc.getColumnName()))
							{
								String valueString = value.toString();
								if (value instanceof Timestamp)
									valueString = DisplayType.getDateFormat(pdc.getDisplayType(), m_language, pdc.getFormatPattern()).format(value);
								if (format.getTableFormat().isPrintFunctionSymbols())		//	Translate Sum, etc.
									valueString	+= PrintDataFunction.getFunctionSymbol(functions[f]);
								pd.addNode(new PrintDataElement(pdc.getAD_PrintFormatItem_ID(), pdc.getColumnName(),
									valueString, DisplayType.String, pdc.getFormatPattern()));
							}
							else if (m_group.isFunctionColumn(pdc.getAD_PrintFormatItem_ID(), functions[f]))
							{
								pd.addNode(new PrintDataElement(pdc.getAD_PrintFormatItem_ID(), pdc.getColumnName(),
										m_group.getValue(group_pdc.getAD_PrintFormatItem_ID(), 
												pdc.getAD_PrintFormatItem_ID(), functions[f]),	
										PrintDataFunction.getFunctionDisplayType(functions[f],
											pdc.getDisplayType()),pdc.getFormatPattern()));
							}
						}
					}	//	for all functions
					//	No Need to Reset
				}	//	Group change
			}
		}	//	last group change

		//	Add Total Lines
		if (m_group.isGroupColumn(PrintDataGroup.TOTAL))
		{
			char[] functions = m_group.getFunctions(PrintDataGroup.TOTAL);
			for (int f = 0; f < functions.length; f++)
			{
				printRunningTotal(pd, levelNo, rowNo++);
				pd.addRow(levelNo, functions[f], true);
				//	get columns
				for (int c = 0; c < pd.getColumnInfo().length; c++)
				{
					pdc = pd.getColumnInfo()[c];
					if (c == 0)		//	put Function in first Column
					{
						String name;
						if (!format.getTableFormat().isPrintFunctionSymbols())		//	Translate Sum, etc.
							name = Msg.getMsg(format.getLanguage(), PrintDataFunction.getFunctionName(functions[f]));
						else
							name = PrintDataFunction.getFunctionSymbol(functions[f]);	//	Symbol
						if (m_group.isFunctionColumn(pdc.getAD_PrintFormatItem_ID(), functions[f]))
							name += " " + m_group.getValue(PrintDataGroup.TOTAL, pdc.getAD_PrintFormatItem_ID(), functions[f]);
						pd.addNode(new PrintDataElement(pdc.getAD_PrintFormatItem_ID(), pdc.getColumnName(), name.trim(),
								DisplayType.String, pdc.getFormatPattern()));
					}
					else if (m_group.isFunctionColumn(pdc.getAD_PrintFormatItem_ID(), functions[f]))
					{
						pd.addNode(new PrintDataElement(pdc.getAD_PrintFormatItem_ID(), pdc.getColumnName(),
								m_group.getValue(PrintDataGroup.TOTAL, 
										pdc.getAD_PrintFormatItem_ID(), functions[f]), 
								PrintDataFunction.getFunctionDisplayType(functions[f], pdc.getDisplayType()), pdc.getFormatPattern()));
					}
				}	//	for all columns
			}	//	for all functions
			//	No Need to Reset
		}	//	TotalLine

		if (pd.getRowCount() == 0)
		{
			if (CLogMgt.isLevelFiner())
				log.finer("NO Rows - ms=" + (System.currentTimeMillis()-m_startTime) 
					+ " - " + sqlFragment.sqlClause());
			else
				log.info("NO Rows - ms=" + (System.currentTimeMillis()-m_startTime)); 
		}
		else
			if (log.isLoggable(Level.INFO)) log.info("Rows=" + pd.getRowCount()
				+ " - ms=" + (System.currentTimeMillis()-m_startTime));
	}	//	loadPrintData

	/**
	 * 	Print Running Total
	 *	@param pd Print Data to add lines to
	 *	@param levelNo level no
	 *	@param rowNo row no
	 */
	private void printRunningTotal (PrintData pd, int levelNo, int rowNo)
	{
		if (m_runningTotalLines < 1)	//	-1 = none
			return;
		if (log.isLoggable(Level.FINE))
			log.fine("(" + m_runningTotalLines + ") - Row=" + rowNo 
					+ ", mod=" + rowNo % m_runningTotalLines);
		if (rowNo % m_runningTotalLines != 0)
			return;
			
		if (log.isLoggable(Level.FINE))
			log.fine("Row=" + rowNo);
		PrintDataColumn pdc = null;
		int start = 0;
		if (rowNo == 0)	//	no page break on page 1
			start = 1;
		for (int rt = start; rt < 2; rt++)
		{
			pd.addRow (true, levelNo);
			//	get sum columns
			for (int c = 0; c < pd.getColumnInfo().length; c++)
			{
				pdc = pd.getColumnInfo()[c];
				if (c == 0)
				{
					String title = "RunningTotal";
					pd.addNode(new PrintDataElement(pdc.getAD_PrintFormatItem_ID(), pdc.getColumnName(),
						title, DisplayType.String, false, rt==0, pdc.getFormatPattern()));		//	page break
				}
				else if (m_group.isFunctionColumn(pdc.getAD_PrintFormatItem_ID(), PrintDataFunction.F_SUM))
				{
					pd.addNode(new PrintDataElement(pdc.getAD_PrintFormatItem_ID(), pdc.getColumnName(),
						m_group.getValue(PrintDataGroup.TOTAL, pdc.getAD_PrintFormatItem_ID(), PrintDataFunction.F_SUM),
						PrintDataFunction.getFunctionDisplayType(PrintDataFunction.F_SUM,
								pdc.getDisplayType()), false, false, pdc.getFormatPattern()));
				}
			}	//	for all sum columns
		}	//	 two lines
	}	//	printRunningTotal

	/**
	 * Get Display Type of value
	 * @param value
	 * @return int Display Type
	 */
	private int getDisplayType(Object value) {
		if (value instanceof Number)
			return DisplayType.Number;
		else if (value instanceof Boolean)
			return DisplayType.YesNo;
		else if (value instanceof Date)
			return DisplayType.Date;
		else
			return DisplayType.Text;
	}
	
	/**
	 * Parse expression, replaces @tag@ with column value (COL/) or pdc value (ACCUMULATE/ or LINE)
	 * @param expression
	 * @param pdc
	 * @param pd
	 * @return String
	 */
	public String parseVariable(String expression, PrintDataColumn pdc, PrintData pd) {
		if (expression == null || expression.length() == 0)
			return "";

		if (log.isLoggable(Level.CONFIG)) log.config("Analyzing Expression " + expression);
		String token;
		String inStr = new String(expression);
		StringBuffer outStr = new StringBuffer();
		int i = inStr.indexOf('@');
		while (i != -1)
		{
			outStr.append(inStr.substring(0, i));			// up to @
			inStr = inStr.substring(i+1, inStr.length());	// from first @

			int j = inStr.indexOf('@');						// next @
			if (j < 0)
			{
				return "";						//	no second tag
			}

			token = inStr.substring(0, j);

			if (token.startsWith("ACCUMULATE/"))
			{
				token = token.replace("ACCUMULATE/", "");
				Object tokenPDE = pd.getNode(token);
				if (tokenPDE == null)
					return "\"Item not found: " + token + "\"";
				BigDecimal value = (BigDecimal) ((PrintDataElement)tokenPDE).getValue();

				if (m_summarized.containsKey(pdc))
				{
					value= ((BigDecimal) m_summarized.get(pdc)).add(value);
					m_summarized.remove(pdc);
				}

				m_summarized.put(pdc, value);

				outStr.append(value);
			}
			else if (token.startsWith("COL/"))
			{
				token = token.replace("COL/", "");
				Object tokenPDE = pd.getNode(token);
				if (tokenPDE == null)
					return "\"Item not found: " + token + "\"";
				Object value;
				if (token.endsWith("_ID") || token.endsWith("_UU"))
					value = ((PrintDataElement)tokenPDE).getValueKey();
				else
					value = ((PrintDataElement)tokenPDE).getValue();
				outStr.append(value);
			}
			else if (token.equals("LINE"))
			{
				BigDecimal value = Env.ONE;
				if (m_summarized.containsKey(pdc))
				{
					value = ((BigDecimal)m_summarized.get(pdc)).add(value);
					m_summarized.remove(pdc);
				}
				m_summarized.put(pdc, value);
				outStr.append(value);
			}

			inStr = inStr.substring(j+1, inStr.length());	// from second @
			i = inStr.indexOf('@');
		}
		outStr.append(inStr);						// add the rest of the string

		return outStr.toString();
	}

	/**
	 * Get window no
	 * @return window no
	 */
	public int getWindowNo()
	{
		return m_windowNo;
	}

	/**
	 * Set window no
	 * @param windowNo
	 */
	public void setWindowNo(int windowNo)
	{
		this.m_windowNo = windowNo;
	}
}	//	DataEngine

/**
 *	Table Reference Info
 */
class TableReference
{
	/** Table Name		*/
	public String 	TableName;
	/** Key Column		*/
	public String 	KeyColumn;
	/** Display Column	*/
	public String 	DisplayColumn;
	/** Displayed		*/
	public boolean 	IsValueDisplayed = false;
	/** Translated		*/
	public boolean	IsTranslated = false;
}	//	TableReference
