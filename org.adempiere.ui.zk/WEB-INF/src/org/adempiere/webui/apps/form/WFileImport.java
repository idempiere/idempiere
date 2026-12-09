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

/**
 * 2007, Modified by Posterita Ltd.
 */

package org.adempiere.webui.apps.form;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;

import org.adempiere.webui.AdempiereWebUI;
import org.adempiere.webui.apps.AEnv;
import org.adempiere.webui.component.Button;
import org.adempiere.webui.component.ConfirmPanel;
import org.adempiere.webui.component.FlexHlayout;
import org.adempiere.webui.component.FlexVlayout;
import org.adempiere.webui.component.Label;
import org.adempiere.webui.component.ListItem;
import org.adempiere.webui.component.Listbox;
import org.adempiere.webui.component.Textbox;
import org.adempiere.webui.panel.ADForm;
import org.adempiere.webui.session.SessionManager;
import org.adempiere.webui.util.ReaderInputStream;
import org.adempiere.webui.util.ZKUpdateUtil;
import org.adempiere.webui.window.Dialog;
import org.compiere.impexp.ImpFormat;
import org.compiere.impexp.ImpFormatRow;
import org.compiere.model.MQuery;
import org.compiere.model.MRole;
import org.compiere.util.CLogger;
import org.compiere.util.DB;
import org.compiere.util.Env;
import org.compiere.util.Ini;
import org.compiere.util.Msg;
import org.compiere.util.Util;
import org.idempiere.db.util.SQLFragment;
import org.zkoss.util.media.AMedia;
import org.zkoss.util.media.Media;
import org.zkoss.zk.ui.Desktop;
import org.zkoss.zk.ui.Executions;
import org.zkoss.zk.ui.event.Event;
import org.zkoss.zk.ui.event.EventListener;
import org.zkoss.zk.ui.event.Events;
import org.zkoss.zk.ui.event.UploadEvent;
import org.zkoss.zk.ui.util.DesktopCleanup;
import org.zkoss.zul.Borderlayout;
import org.zkoss.zul.Cell;
import org.zkoss.zul.Center;
import org.zkoss.zul.Div;
import org.zkoss.zul.Filedownload;
import org.zkoss.zul.North;
import org.zkoss.zul.Separator;
import org.zkoss.zul.South;

/**
 * 	Fixed length file import.<br/>
 *  Import data from text file into DB with definition from AD_ImpFormat.
 *
 *  @author 	Niraj Sohun
 *  			Aug 16, 2007
 */
@org.idempiere.ui.zk.annotation.Form(name = "org.compiere.apps.form.VFileImport")
public class WFileImport extends ADForm implements EventListener<Event>
{
	/**
	 * generated serial id
	 */
	private static final long serialVersionUID = -7462842139127270429L;
	private static final int MAX_LOADED_LINES = 100;
	private static final int MAX_SHOWN_LINES = 10;
	
	/**	Logger */
	private static final CLogger log = CLogger.getCLogger(WFileImport.class);
	
	/** Current index pointer for {@link #m_data} */
	private int	m_record = -1;
	
	/** Lines of loaded text file */
	private ArrayList<String> m_data = new ArrayList<String>();
	private static final String s_none = "----";	//	no format indicator

	/** Import format helper */
	private ImpFormat m_format;
	
	/** Parameter fields, child of {@link #northPanel} */
	
	/** Button to load import file */ 
	private Button bFile = new Button();
	/** Character set of import file */
	private Listbox fCharset = new Listbox();
	/** Info text for loaded file */
	private Label info = new Label();
	/** Label for {@link #pickFormat} */
	private Label labelFormat = new Label();
	/**  List of import format (AD_ImpFormat) */
	private Listbox pickFormat = new Listbox();
	/** Button to decrease {@link #m_record} by 1 */
	private Button bPrevious = new Button();
	/** Info text for {@link #m_record} */
	private Label record = new Label();
	/** Button to increase {@link #m_record} by 1 */
	private Button bNext = new Button();
	/** Raw text from import file */
	private Textbox rawData = new Textbox();

	/** Input file stream */
	private InputStream m_file_istream;
	
	/** Array of column/field. Child of {@link #previewPanel}. */
	private Textbox[] m_fields;
	
	/** Array of label for {@link #m_fields}. Child of {@link #previewPanel}. */
	private Label[] m_labels;
		
	/** Preview panel, child of {@link #centerPanel} */
	private Div previewPanel = new Div();

	/** North part of form */
	private FlexVlayout northPanel = new FlexVlayout();

	/** Center part of form */
	private Div centerPanel = new Div();

	/** Action buttons panel. South of form */
	private ConfirmPanel confirmPanel = new ConfirmPanel(true);
	
	/** 
	 * Default constructor
	 */
	public WFileImport()
	{
	}
	
	/**
	 *	Initialize form
	 */
	protected void initForm()
	{
		if (log.isLoggable(Level.INFO)) log.info("");
		try
		{
			zkInit();
			dynInit();
			
			ZKUpdateUtil.setWidth(this, "100%");
			this.setClosable(true);
			this.setTitle("Import File Loader");
			this.setBorder("normal");
			
			Borderlayout layout = new Borderlayout();
			ZKUpdateUtil.setHeight(layout, "100%");
			ZKUpdateUtil.setWidth(layout, "100%");
			this.appendChild(layout);
			North north = new North();
			layout.appendChild(north);
			north.appendChild(northPanel);
			Center center = new Center();
			layout.appendChild(center);
			center.appendChild(centerPanel);
			ZKUpdateUtil.setVflex(centerPanel, "1");
			ZKUpdateUtil.setHflex(centerPanel, "1");
			South south = new South();
			layout.appendChild(south);
			south.appendChild(confirmPanel);
		}
		catch(Exception e)
		{
			log.log(Level.SEVERE, "init", e);
		}
	}	//	init

	/**
	 *	Layout form
	 *  @throws Exception
	 */	
	private void zkInit() throws Exception
	{
		Charset[] charsets = Ini.getAvailableCharsets();
		
		for (int i = 0; i < charsets.length; i++)
			fCharset.appendItem(charsets[i].displayName(), charsets[i]);
		
		bFile.setLabel(Msg.getMsg(Env.getCtx(), "FileImportFile"));
		bFile.setSclass("txt-btn");
		bFile.setTooltiptext(Msg.getMsg(Env.getCtx(), "FileImportFileInfo"));
		bFile.setUpload(AdempiereWebUI.getUploadSetting());
		bFile.addEventListener(Events.ON_UPLOAD, this);
		
		fCharset.setMold("select");
		fCharset.setRows(0);
		fCharset.setTooltiptext(Msg.getMsg(Env.getCtx(), "Charset", false));
		
		info.setValue("   ");
		
		labelFormat.setValue(Msg.translate(Env.getCtx(), "AD_ImpFormat_ID"));
		
		pickFormat.setMold("select");
		pickFormat.setRows(0);
		
		bNext.setTooltiptext(Msg.getMsg(Env.getCtx(), "Next"));
		bNext.setLabel(">");
		bNext.addEventListener(Events.ON_CLICK, this);
		
		record.setValue("------");
		
		bPrevious.setTooltiptext(Msg.getMsg(Env.getCtx(), "Previous"));
		bPrevious.setLabel("<");
		bPrevious.addEventListener(Events.ON_CLICK, this);
				
		FlexHlayout hbox = new FlexHlayout();
		hbox.setAlign(FlexHlayout.AlignType.CENTER);
		hbox.appendChild(bFile);
		hbox.appendChild(fCharset);
		hbox.appendChild(info);
		hbox.appendChild(labelFormat);
		hbox.appendChild(pickFormat);
		hbox.appendChild(bPrevious);
		hbox.appendChild(record);
		hbox.appendChild(bNext);
				
		ZKUpdateUtil.setHflex(rawData, "1");
		rawData.setRows(MAX_SHOWN_LINES);
		
		ZKUpdateUtil.setHflex(northPanel, "1");
		ZKUpdateUtil.setVflex(northPanel, "0");
		northPanel.appendChild(hbox);
		northPanel.appendChild(rawData);
		northPanel.appendChild(new Separator());
		
		ZKUpdateUtil.setHflex(previewPanel, "1");
		ZKUpdateUtil.setVflex(previewPanel, "1");
		previewPanel.setStyle("overflow: auto");
		
		ZKUpdateUtil.setHflex(centerPanel, "1");
		ZKUpdateUtil.setVflex(centerPanel, "1");
		centerPanel.appendChild(previewPanel);
		
		confirmPanel.addActionListener(Events.ON_CLICK, this);
	}
	
	/**
	 *	Dynamic Init
	 */	
	private void dynInit()
	{
		//	Load Formats
		pickFormat.appendItem(s_none, s_none);
		
		String sql = MRole.getDefault().addAccessSQL("SELECT Name, AD_Impformat_ID FROM AD_ImpFormat WHERE IsActive='Y' ORDER BY Name", "AD_ImpFormat",
				MRole.SQL_FULLYQUALIFIED, MRole.SQL_RO);
		PreparedStatement pstmt = null;
		ResultSet rs = null;
		try
		{
			pstmt = DB.prepareStatement(sql, null);
			rs = pstmt.executeQuery();
		
			while (rs.next())
				pickFormat.appendItem(rs.getString(1), rs.getInt(2));
		}
		catch (SQLException e)
		{
			log.log(Level.SEVERE, sql, e);
		}
		finally
		{
			DB.close(rs, pstmt);
			rs = null;
			pstmt = null;
		}
		
		pickFormat.setSelectedIndex(0);
		pickFormat.addEventListener(Events.ON_SELECT, this);

		Charset charset = Ini.getCharset();
		
		for (int i = 0; i < fCharset.getItemCount(); i++)
		{
			ListItem listitem = fCharset.getItemAtIndex(i);
			Charset compare = (Charset)listitem.getValue();
			
			if (charset == compare)
			{
				fCharset.setSelectedIndex(i);
				Executions.getCurrent().getDesktop().getWebApp().getConfiguration().setUploadCharset(compare.name());
				break;
			}
		}
		
		fCharset.addEventListener(Events.ON_SELECT, this);
		
		confirmPanel.setEnabled("Ok", false);
	}	//	dynInit

	@Override
	public void onEvent(Event e) throws Exception 
	{
		if (e instanceof UploadEvent) 
		{
			UploadEvent ue = (UploadEvent) e;
			processUploadMedia(ue.getMedia());
			invalidate();
		}
		else if (e.getTarget() == fCharset) 
		{
			if (m_file_istream != null) {
				m_file_istream.close();
				m_file_istream = null;
			}
			clearAll();
			ListItem listitem = fCharset.getSelectedItem();
			if (listitem == null)
				return;
			Charset charset = (Charset)listitem.getValue();
			Executions.getCurrent().getDesktop().getWebApp().getConfiguration().setUploadCharset(charset.name());
			bFile.setLabel(Msg.getMsg(Env.getCtx(), "FileImportFile"));
		}
		else if (e.getTarget() == pickFormat)
		{
			cmd_loadFormat();
			invalidate();
		}
		else if (e.getTarget() == bNext )
			cmd_applyFormat(true);
		else if (e.getTarget() == bPrevious )
			cmd_applyFormat(false);
		
		else if (e.getTarget() == confirmPanel.getButton("Ok"))
		{
			confirmPanel.setEnabled("Ok", false);

			cmd_process();			
		}
		else if (e.getTarget() == confirmPanel.getButton("Cancel"))
		{
			SessionManager.getAppDesktop().closeActiveWindow();
			return;			
		}
		else
		{
			super.onEvent(e);
		}
		
		if (m_data != null && m_data.size()	> 0					//	file loaded
			&& m_format != null && m_format.getRowCount() > 0)	//	format loaded
			confirmPanel.getButton("Ok").setEnabled(true);
		else
			confirmPanel.getButton("Ok").setEnabled(false);
	}
	
	private void clearAll() {
		m_record = -1;
		record.setValue("------");
		info.setValue("   ");
		rawData.setText(null);
		m_data.clear();
		if (m_fields != null) {
			for (Textbox field : m_fields)
			{
				field.setText(null);
			}
		}
	}

	private void processUploadMedia(Media media) {
		if (media == null)
			return;
		
		if (media.isBinary()) {
			m_file_istream = media.getStreamData();
		}
		else {
			ListItem listitem = fCharset.getSelectedItem();
			if (listitem == null) {
				m_file_istream = new ReaderInputStream(media.getReaderData());
			} else {
				Charset charset = (Charset)listitem.getValue();
				m_file_istream = new ReaderInputStream(media.getReaderData(), charset.name());
			}
		}
		
		if (log.isLoggable(Level.CONFIG)) log.config(media.getName());
		bFile.setLabel(media.getName());
	
		cmd_reloadFile();
	}
	
	/**
	 * Reload/Load file
	 */	
	private void cmd_reloadFile()
	{
		if (m_file_istream == null)
			return;
		
		m_data.clear();
		rawData .setText("");
		
		try
		{
			//  see NaturalAccountMap
			
			ListItem listitem = fCharset.getSelectedItem();
			Charset charset = null;
			
			if (listitem == null)
				return;
			
			charset = (Charset)listitem.getValue();
			BufferedReader in = new BufferedReader(new InputStreamReader(m_file_istream, charset), 10240);
						
			//	not safe see p108 Network pgm
			String s = null;
			StringBuilder concat = new StringBuilder();
			
			while ((s = in.readLine()) != null)
			{
				m_data.add(s);
				
				concat.append(s);
				concat.append("\n");
				
				if (m_data.size() < MAX_LOADED_LINES)
				{
					rawData.setValue(concat.toString());
				}
			}
			in.close();
		}
		catch (Exception e)
		{
			log.log(Level.SEVERE, "", e);
			bFile.setLabel(Msg.getMsg(Env.getCtx(), "FileImportFile"));
		}
		
		int index = 1;	//	second line as first may be heading
		
		if (m_data.size() == 1)
			index = 0;
		
		int length = 0;
		
		if (m_data.size() > 0)
			length = m_data.get(index).toString().length();
		
		StringBuilder msginfo = new StringBuilder(Msg.getMsg(Env.getCtx(), "Records")).append("=").append(m_data.size()).append(", ")
				.append(Msg.getMsg(Env.getCtx(), "Length")).append("=").append(length).append("   ");
		info.setValue(msginfo.toString());
		
		//setCursor (Cursor.getDefaultCursor());
		StringBuilder msglog = new StringBuilder("Records=").append(m_data.size()).append(", Length=").append(length);
		if (log.isLoggable(Level.CONFIG)) log.config(msglog.toString());
	}	//	cmd_loadFile

	/**
	 *	Load Format
	 */	
	private void cmd_loadFormat()
	{
		//	clear panel
		previewPanel.getChildren().clear();
		
		ListItem listitem = pickFormat.getSelectedItem();
		
		String formatName = (String)listitem.getLabel();
		
		if (formatName.equals(s_none)) {
			confirmPanel.getButton("Ok").setEnabled(false);
			m_format=null;
			return;
		}
			

		int formatId = (Integer)listitem.getValue();
		m_format = ImpFormat.load (formatId);
		
		if (m_format == null)
		{
			Dialog.error(m_WindowNo, formatName);
			return;
		}

		//	pointers
		
		int size = m_format.getRowCount();
		m_labels = new Label[size];
		m_fields = new Textbox[size];
		
		for (int i = 0; i < size; i++)
		{
			ImpFormatRow row = m_format.getRow(i);
			
			m_labels[i] = new Label(row.getName());
			
			@SuppressWarnings("deprecation")
			org.zkoss.zul.Hbox hbox = new org.zkoss.zul.Hbox();
			hbox.setAlign("center");
			ZKUpdateUtil.setWidth(hbox, "100%");
			hbox.setStyle("padding-bottom: 3px");
			Cell cell = new Cell();
			ZKUpdateUtil.setWidth(cell, "30%");
			cell.appendChild(m_labels[i].rightAlign());
			hbox.appendChild(cell);
			cell = new Cell();
			ZKUpdateUtil.setWidth(cell, "70%");
			
			int length = row.getEndNo() - row.getStartNo();
			
			if (length <= 5)
				length = 5;
			else if (length > 20)
				length = 20;
			
			m_fields[i] = new Textbox();
			m_fields[i].setStyle("margin-left: 2px");
			ZKUpdateUtil.setWidth(m_fields[i], "300px");
			
			cell.appendChild(m_fields[i]);
			hbox.appendChild(cell);
			
			previewPanel.appendChild(hbox);
		}
		m_record = -1;
		record.setValue("------");
		previewPanel.invalidate();
	}	//	cmd_format

	/**
	 *	Apply Current Pattern
	 *  @param next next
	 */	
	private void cmd_applyFormat (boolean next)
	{
		if (m_format == null || m_data.size() == 0)
			return;

		//	set position
		if (next)
			m_record++;
		else
			m_record--;
	
		if (m_record < 0)
			m_record = 0;
		else if (m_record >= m_data.size())
			m_record = m_data.size() - 1;
		
		record.setValue(" " + String.valueOf(m_record+1) + " ");

		//	Line Info
		
		String[] lInfo = m_format.parseLine(m_data.get(m_record).toString(), false, true, false);	//	no label, trace, no ignore
		
		int size = m_format.getRowCount();
		
		if (lInfo.length != size)
			log.log(Level.SEVERE, "FormatElements=" + size + " != Fields=" + lInfo.length);
		
		for (int i = 0; i < size; i++)
		{
			lInfo[i] = lInfo[i].replace("''", "'");
			m_fields[i].setText(lInfo[i]);
			//m_fields[i].setCaretPosition(0);
		}
	}	//	cmd_applyFormat

	/**
	 *	Process File
	 */	
	private void cmd_process()
	{
		if (m_format == null)
		{
			Dialog.error(m_WindowNo, "FileImportNoFormat");
			return;
		}
		
		if (log.isLoggable(Level.CONFIG)) log.config(m_format.getName());

		//	For all rows - update/insert DB table
		
		int processed = 0;
		int imported = 0;
		int error = 0;
		String baseName = bFile.getLabel();
		String safePrefix = Util.isEmpty(baseName, true) ? "import" : baseName.replaceAll("[^A-Za-z0-9._-]", "_");
		if (safePrefix.length() < 3)
			safePrefix = "import_" + safePrefix;
		File logFile = null;
		try
		{
			logFile = Files.createTempFile(safePrefix + "_log_", ".csv").toFile();
			logFile.deleteOnExit();
			try (BufferedWriter writer = Files.newBufferedWriter(logFile.toPath(), StandardCharsets.UTF_8))
			{
				for (int row = 0; row < m_data.size(); row++)
				{
					String rowData = m_data.get(row).toString();
					StringBuilder line = new StringBuilder();
					line.append(row + 1).append(",").append(escapeCsvValue(rowData)).append(",");
					try
					{
						String errorMsg = m_format.updateDBWithError(Env.getCtx(), rowData, null);
						if (Util.isEmpty(errorMsg))
						{
							imported++;
							line.append("Success");
						}
						else
						{
							error++;
							line.append(escapeCsvValue(errorMsg));
						}
					}
					catch (Exception e)
					{
						log.log(Level.SEVERE, e.getLocalizedMessage(), e);
						error++;
						String errorMsg = e.getLocalizedMessage();
						line.append(escapeCsvValue(errorMsg != null ? errorMsg : e.toString()));
					}
					processed++;
					writer.write(line.toString());
					writer.newLine();
				}
			}
		}
		catch (IOException e)
		{
			log.log(Level.SEVERE, e.getLocalizedMessage(), e);
			deleteQuietly(logFile);
			String errorText = e.getLocalizedMessage();
			if (imported > 0)
			{
				String partialSummary = Msg.getMsg(Env.getCtx(), "FileImportR/I") + " " + processed + " / " + imported;
				errorText = Util.isEmpty(errorText, true) ? partialSummary : errorText + "\n" + partialSummary;
			}
			Dialog.error(m_WindowNo, "Error", errorText);
			return;
		}

		final int importedFinal = imported;
		Dialog.info(m_WindowNo, "FileImportR/I", processed + " / " + imported + "#", Msg.getMsg(Env.getCtx(), "FileImport"),
			    result -> {
			        if (importedFinal > 0) {
			            MQuery query = new MQuery(m_format.getAD_Table_ID());
			            query.addRestriction(new SQLFragment("I_IsImported=?", List.of("N")));
			            AEnv.zoom(m_format.getAD_Table_ID(), 0, query);
			        }
			    });

		if (error > 0 && logFile != null)
		{
			final File fileToCleanup = logFile;
			try
			{
				Filedownload.save(new AMedia(safePrefix + "_log.csv", "csv", "text/csv", fileToCleanup, true));
				Desktop desktop = getDesktop();
				if (desktop == null && Executions.getCurrent() != null)
					desktop = Executions.getCurrent().getDesktop();
				if (desktop != null)
					desktop.addListener((DesktopCleanup) d -> deleteQuietly(fileToCleanup));
			}
			catch (IOException e)
			{
				log.log(Level.SEVERE, e.getLocalizedMessage(), e);
				deleteQuietly(fileToCleanup);
			}
		}
		else if (logFile != null)
		{
			deleteQuietly(logFile);
		}

		if (imported > 0)
			SessionManager.getAppDesktop().closeActiveWindow();
	}	//	cmd_process

	private static void deleteQuietly(File file)
	{
		if (file == null)
			return;
		try
		{
			Files.deleteIfExists(file.toPath());
		}
		catch (IOException e)
		{
			log.log(Level.WARNING, e.getLocalizedMessage(), e);
		}
	}

	private static String escapeCsvValue(String value)
	{
		if (value == null || value.isEmpty())
			return "";
		char first = value.charAt(0);
		if (first == '=' || first == '+' || first == '-' || first == '@' || first == '\t' || first == '\r')
			value = "'" + value;
		if (value.indexOf(',') >= 0 || value.indexOf('"') >= 0 || value.indexOf('\n') >= 0 || value.indexOf('\r') >= 0)
			return "\"" + value.replace("\"", "\"\"") + "\"";
		return value;
	}
}
