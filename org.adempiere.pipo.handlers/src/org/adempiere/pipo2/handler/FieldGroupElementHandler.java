/******************************************************************************
 * Product: Adempiere ERP & CRM Smart Business Solution                       *
 * Copyright (C) 1999-2006 Adempiere, Inc. All Rights Reserved.                *
 * This program is free software; you can redistribute it and/or modify it    *
 * under the terms version 2 of the GNU General Public License as published   *
 * by the Free Software Foundation. This program is distributed in the hope   *
 * that it will be useful, but WITHOUT ANY WARRANTY; without even the implied *
 * warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.           *
 * See the GNU General Public License for more details.                       *
 * You should have received a copy of the GNU General Public License along    *
 * with this program; if not, write to the Free Software Foundation, Inc.,    *
 * 59 Temple Place, Suite 330, Boston, MA 02111-1307 USA.                     *
 *
 * Copyright (C) 2005 Robert Klein. robeklein@hotmail.com
 * Contributor(s): Igor G. - progerpro@gmail.com
 *****************************************************************************/
package org.adempiere.pipo2.handler;


import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;

import javax.xml.transform.sax.TransformerHandler;
import org.adempiere.pipo2.IPackSerializer;

import org.adempiere.pipo2.AbstractElementHandler;
import org.adempiere.pipo2.Element;
import org.adempiere.pipo2.PIPOContext;
import org.adempiere.pipo2.PackOut;
import org.adempiere.pipo2.PoExporter;
import org.adempiere.pipo2.PoFiller;
import org.adempiere.pipo2.exception.POSaveFailedException;
import org.compiere.model.MFieldGroup;
import org.compiere.model.MPackageImpDetail;
import org.compiere.model.X_AD_Package_Imp_Detail;
import org.compiere.util.Env;
import org.xml.sax.SAXException;
import org.xml.sax.helpers.AttributesImpl;

public class FieldGroupElementHandler extends AbstractElementHandler {


	private List<Integer> processedFieldGroups = new ArrayList<Integer>();


	public void startElement(PIPOContext ctx, Element element)
			throws SAXException {
		String elementValue = element.getElementValue();
		String action = null;

		if (log.isLoggable(Level.INFO)) log.info(elementValue + " " + getStringValue(element, "Name"));

		String entitytype = getStringValue(element, "EntityType");

		if (isProcessElement(ctx.ctx, entitytype)) {

			MFieldGroup fieldGroup = findPO(ctx, element);
			if (fieldGroup == null)
			{
				fieldGroup = new MFieldGroup(ctx.ctx, 0, getTrxName(ctx));
			}
			PoFiller pf = new PoFiller(ctx, fieldGroup, element, this);
			List<String> excludes = defaultExcludeList(MFieldGroup.Table_Name);
			if (processedFieldGroups.contains(fieldGroup.getAD_FieldGroup_ID())) {
				element.skip = true;
				return;
			}
			
			List<String> notfounds = pf.autoFill(excludes);
			if (notfounds.size() > 0) {
				element.defer = true;
				element.unresolved = notfounds.toString();
				return;
			}

			element.recordId = fieldGroup.getAD_FieldGroup_ID();

			if (fieldGroup.is_new() || fieldGroup.is_Changed()) {
				X_AD_Package_Imp_Detail impDetail = createImportDetail(ctx, element.qName, MFieldGroup.Table_Name,
						MFieldGroup.Table_ID);
				if (!fieldGroup.is_new()) {				
					backupRecord(ctx, impDetail.getAD_Package_Imp_Detail_ID(), MFieldGroup.Table_Name, fieldGroup);
					action = MPackageImpDetail.ACTION_UPDATE;				
				} else {
					action = MPackageImpDetail.ACTION_INSERT;
				}
				
				if (fieldGroup.save(getTrxName(ctx)) == true) {
					logImportDetail(ctx, impDetail, 1, fieldGroup.getName(),
							fieldGroup.get_ID(), fieldGroup.get_UUID(), action);
					processedFieldGroups.add(fieldGroup.getAD_FieldGroup_ID());
					element.recordId = fieldGroup.getAD_FieldGroup_ID();
	
				} else {
					logImportDetail(ctx, impDetail, 0, fieldGroup.getName(),
							fieldGroup.get_ID(), fieldGroup.get_UUID(), action);
					throw new POSaveFailedException("Failed to save Field Group " + fieldGroup.getName());
				}
			}
		} else {
			element.skip = true;
		}
	}

	public void endElement(PIPOContext ctx, Element element) throws SAXException {
	}

	protected void create(PIPOContext ctx, IPackSerializer document)
			throws Exception {


		int fieldGroup_id = Env.getContextAsInt(ctx.ctx,
				MFieldGroup.COLUMNNAME_AD_FieldGroup_ID);
		if (ctx.packOut.isExported(MFieldGroup.COLUMNNAME_AD_FieldGroup_ID+"|"+fieldGroup_id))
			return;

		MFieldGroup fieldGroup = new MFieldGroup(ctx.ctx, fieldGroup_id, null);

		if (!isPackOutElement(ctx, fieldGroup))
			return;

		verifyPackOutRequirement(fieldGroup);
		
		AttributesImpl atts = new AttributesImpl();
		addTypeName(atts, "table");
		document.startElement(MFieldGroup.Table_Name, atts);
		createAdElementBinding(ctx, document, fieldGroup);

		PackOut packOut = ctx.packOut;
		packOut.getCtx().ctx.put("Table_Name",MFieldGroup.Table_Name);
		try {
			new CommonTranslationHandler().packOut(packOut,document,null,fieldGroup.get_ID());
		} catch(Exception e) {
			if (log.isLoggable(Level.INFO)) log.info(e.toString());
		}
		document.endElement(MFieldGroup.Table_Name);
	}


	private void createAdElementBinding(PIPOContext ctx, IPackSerializer document,
			MFieldGroup fieldGroup) {

		PoExporter filler = new PoExporter(ctx, document, fieldGroup);
		List<String> excludes = defaultExcludeList(MFieldGroup.Table_Name);
		if (fieldGroup.getAD_FieldGroup_ID() <= PackOut.MAX_OFFICIAL_ID) {
			filler.add(MFieldGroup.COLUMNNAME_AD_FieldGroup_ID, new AttributesImpl());
		}

		filler.export(excludes);
	}

	public void packOut(PackOut packout, IPackSerializer packoutSerializer, TransformerHandler docHandler,int recordId) throws Exception
	{
		Env.setContext(packout.getCtx().ctx, MFieldGroup.COLUMNNAME_AD_FieldGroup_ID, recordId);
		this.create(packout.getCtx(), packoutSerializer);
		packout.getCtx().ctx.remove(MFieldGroup.COLUMNNAME_AD_FieldGroup_ID);
	}
}