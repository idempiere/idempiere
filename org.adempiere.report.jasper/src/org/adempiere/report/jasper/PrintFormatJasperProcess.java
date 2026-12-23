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
 **********************************************************************/
package org.adempiere.report.jasper;

import java.io.File;
import java.nio.file.Files;
import java.util.logging.Level;

import org.adempiere.exceptions.AdempiereException;
import org.adempiere.report.jasper.PrintFormatToJasperConverter.ConversionResult;
import org.compiere.model.MProcessPara;
import org.compiere.print.MPrintFormat;
import org.compiere.process.ProcessInfoParameter;
import org.compiere.process.SvrProcess;
import org.compiere.util.Msg;

/**
 * Process to generate JasperReports JRXML design file(s) from an {@link MPrintFormat}.
 * Can be invoked from the Print Format window toolbar (using {@code Record_ID})
 * or as a standalone menu process (using {@code AD_PrintFormat_ID} parameter).
 */
public class PrintFormatJasperProcess extends SvrProcess {

	private int p_AD_PrintFormat_ID = 0;

	@Override
	protected void prepare() {
		ProcessInfoParameter[] params = getParameter();
		for (ProcessInfoParameter para : params) {
			String name = para.getParameterName();
			if (para.getParameter() == null) {
				continue;
			}
			if (MPrintFormat.COLUMNNAME_AD_PrintFormat_ID.equals(name)) {
				p_AD_PrintFormat_ID = para.getParameterAsInt();
			} else {
				MProcessPara.validateUnknownParameter(getProcessInfo().getAD_Process_ID(), para);
			}
		}
	}

	@Override
	protected String doIt() throws Exception {
		int printFormatId = p_AD_PrintFormat_ID > 0 ? p_AD_PrintFormat_ID : getRecord_ID();
		if (printFormatId <= 0) {
			throw new AdempiereException(getMessageOrDefault("PrintFormatRequired", "Print Format is required"));
		}

		MPrintFormat printFormat = new MPrintFormat(getCtx(), printFormatId, get_TrxName());
		if (printFormat.get_ID() <= 0) {
			throw new AdempiereException(getMessageOrDefault("PrintFormatRequired", "Print Format is required")
					+ " (AD_PrintFormat_ID=" + printFormatId + ")");
		}

		if (log.isLoggable(Level.INFO)) {
			log.info("Generating JasperReports design for Print Format: " + printFormat.getName());
		}

		PrintFormatToJasperConverter converter = new PrintFormatToJasperConverter();
		ConversionResult result = converter.convert(getCtx(), printFormat, get_TrxName());

		File tempDir = Files.createTempDirectory("pf_jasper_" + printFormat.get_ID() + "_").toFile();
		File outputFile = result.writeOutputFile(tempDir);

		getProcessInfo().setExportFile(outputFile);
		if (processUI != null) {
			processUI.download(outputFile);
		}

		String msg = Msg.getMsg(getCtx(), "JasperDesignCreated", new Object[] { outputFile.getName() });
		if (msg == null || msg.equals("JasperDesignCreated")) {
			return "Jasper report design created: " + outputFile.getName();
		}
		return msg;
	}

	private String getMessageOrDefault(String key, String fallback) {
		String msg = Msg.getMsg(getCtx(), key);
		return (msg == null || msg.equals(key)) ? fallback : msg;
	}
}
