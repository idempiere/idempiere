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
 * - Carlos Ruiz - globalqss - bxservice                               *
 **********************************************************************/
package org.idempiere.test.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.List;
import java.util.Properties;
import java.util.UUID;

import org.adempiere.exceptions.AdempiereException;
import org.adempiere.util.ProcessUtil;
import org.compiere.model.MAcctSchema;
import org.compiere.model.MAcctSchemaGL;
import org.compiere.model.MAsset;
import org.compiere.model.MAssetAcct;
import org.compiere.model.MAssetAddition;
import org.compiere.model.MAssetGroupAcct;
import org.compiere.model.MDepreciationEntry;
import org.compiere.model.MDepreciationExp;
import org.compiere.model.MDepreciationWorkfile;
import org.compiere.model.MFactAcct;
import org.compiere.model.MProcess;
import org.compiere.model.PO;
import org.compiere.model.Query;
import org.compiere.process.DocAction;
import org.compiere.process.DocumentEngine;
import org.compiere.process.ProcessInfo;
import org.compiere.util.DB;
import org.compiere.util.Env;
import org.compiere.util.Msg;
import org.compiere.wf.MWorkflow;
import org.idempiere.test.AbstractTestCase;
import org.idempiere.test.DictionaryIDs;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

public class FixedAssetsTest extends AbstractTestCase {

	public FixedAssetsTest() {
	}

	@Test
	public void testEarlierDepreciationExpensesAreCheckedWithinTheirAccountingSchema() {
		Properties ctx = Env.getCtx();
		String trxName = getTrxName();
		Timestamp january = Timestamp.valueOf("2025-01-31 00:00:00");
		Timestamp february = Timestamp.valueOf("2025-02-28 00:00:00");

		MAsset asset = new MAsset(ctx, 0, trxName);
		asset.setValue(UUID.randomUUID().toString());
		asset.setName("Depreciation schema test");
		asset.setA_Asset_Group_ID(DictionaryIDs.A_Asset_Group.EQUIPMENT.id);
		asset.setM_Product_ID(DictionaryIDs.M_Product.ASSET_VEHICLE.id);
		asset.setAssetServiceDate(january);
		asset.saveEx();

		int primarySchemaId = DictionaryIDs.C_AcctSchema.DOLLAR.id;
		String postingType = MDepreciationExp.POSTINGTYPE_Actual;
		MDepreciationWorkfile primary = MDepreciationWorkfile.get(ctx, asset.get_ID(), postingType, trxName, primarySchemaId);
		assertNotNull(primary, "Equipment must have a primary workfile");
		MDepreciationWorkfile secondary = MDepreciationWorkfile.forA_Asset_ID(ctx, asset.get_ID(), trxName).stream()
				.filter(workfile -> workfile.getC_AcctSchema_ID() != primarySchemaId && postingType.equals(workfile.getPostingType()))
				.findFirst().orElseThrow();
		for (MDepreciationWorkfile workfile : new MDepreciationWorkfile[] {primary, secondary}) {
			workfile.setA_Asset_Cost(new BigDecimal("1200"));
			workfile.setDateAcct(january);
			workfile.saveEx();
		}
		asset.changeStatus(MAsset.A_ASSET_STATUS_Activated, january);
		asset.saveEx();

		MDepreciationExp januaryPrimary = createDepreciationExpense(primary, january, 1);
		MDepreciationExp januarySecondary = createDepreciationExpense(secondary, january, 1);
		MDepreciationExp februaryPrimary = createDepreciationExpense(primary, february, 2);
		AdempiereException blocked = assertThrows(AdempiereException.class, februaryPrimary::process);
		assertEquals("There are unprocessed records to date", blocked.getMessage());
		assertFalse(februaryPrimary.isProcessed());

		januaryPrimary.process();
		assertThrows(AdempiereException.class,
				() -> MDepreciationExp.checkExistsNotProcessedEntries(ctx, asset.get_ID(), february, postingType, trxName),
				"The shared check must still detect pending expenses across schemas");

		februaryPrimary.process();
		februaryPrimary.load(trxName);
		januarySecondary.load(trxName);
		primary.load(trxName);
		assertTrue(februaryPrimary.isProcessed(), "Only the primary schema should advance");
		assertFalse(januarySecondary.isProcessed(), "The secondary schema expense must remain pending");
		assertEquals(0, new BigDecimal("40").compareTo(primary.getA_Accumulated_Depr()));
		secondary.load(trxName);
		assertEquals(0, secondary.getA_Accumulated_Depr().signum());

		MAcctSchema inactive = createInactiveAccountingSchema();
		moveToAccountingSchema(secondary, januarySecondary, inactive);
		MDepreciationExp marchPrimary = createDepreciationExpense(primary, Timestamp.valueOf("2025-03-31 00:00:00"), 3);
		marchPrimary.process();
		marchPrimary.load(trxName);
		januarySecondary.load(trxName);
		primary.load(trxName);
		assertTrue(marchPrimary.isProcessed(), "An inactive schema's earlier expense must not block the active schema");
		assertFalse(januarySecondary.isProcessed());
		assertEquals(0, new BigDecimal("60").compareTo(primary.getA_Accumulated_Depr()));
	}

	@Test
	public void testDepreciationEntryCannotCompleteInAnInactiveAccountingSchema() {
		MAcctSchema inactive = createInactiveAccountingSchema();
		Timestamp date = Timestamp.valueOf("2025-01-31 00:00:00");
		MDepreciationWorkfile workfile = createPrimaryDepreciationWorkfile(date);
		MDepreciationExp expense = createDepreciationExpense(workfile, date, 1);
		moveToAccountingSchema(workfile, expense, inactive);

		MDepreciationEntry entry = createDepreciationEntry(workfile, date);
		assertEquals(DocAction.STATUS_Drafted, entry.getDocStatus());
		assertTrue(expense.load(getTrxName()));
		assertEquals(entry.get_ID(), expense.getA_Depreciation_Entry_ID());

		ProcessInfo info = assertDepreciationCompletionRejected(entry, "NotActive");
		assertTrue(info.getSummary().contains(inactive.getName()), info.getSummary());
		assertTrue(expense.load(getTrxName()));
		assertFalse(expense.isProcessed());
	}

	@Test
	public void testIndividualExpenseCannotProcessInAnInactiveAccountingSchema() {
		MAcctSchema inactive = createInactiveAccountingSchema();
		Timestamp january = Timestamp.valueOf("2025-01-31 00:00:00");
		MDepreciationWorkfile workfile = createPrimaryDepreciationWorkfile(january);
		MDepreciationExp expense = createDepreciationExpense(workfile, january, 1);
		moveToAccountingSchema(workfile, expense, inactive);

		AdempiereException error = assertThrows(AdempiereException.class, expense::process);
		assertTrue(error.getMessage().contains(inactive.getName()));
		expense.load(getTrxName());
		workfile.load(getTrxName());
		assertFalse(expense.isProcessed());
		assertEquals(0, workfile.getA_Accumulated_Depr().signum());
	}

	@Test
	public void testIndividualExpenseUsesAccountingSchemaStateFromItsTransaction() {
		MAcctSchema schema = createInactiveAccountingSchema();
		schema.setIsActive(true);
		schema.saveEx();
		Timestamp january = Timestamp.valueOf("2025-01-31 00:00:00");
		MDepreciationWorkfile workfile = createPrimaryDepreciationWorkfile(january);
		MDepreciationExp expense = createDepreciationExpense(workfile, january, 1);
		moveToAccountingSchema(workfile, expense, schema);
		assertTrue(MAcctSchema.get(workfile.getCtx(), schema.get_ID(), getTrxName()).isActive());

		schema.setIsActive(false);
		schema.saveEx();

		AdempiereException error = assertThrows(AdempiereException.class, expense::process);
		assertTrue(error.getMessage().contains(schema.getName()));
		expense.load(getTrxName());
		workfile.load(getTrxName());
		assertFalse(expense.isProcessed());
		assertEquals(0, workfile.getA_Accumulated_Depr().signum());
	}

	@Test
	public void testRebuildingDepreciationPreservesPendingExpensesInAnInactiveAccountingSchema() {
		MAcctSchema inactive = createInactiveAccountingSchema();
		Timestamp january = Timestamp.valueOf("2025-01-31 00:00:00");
		MDepreciationWorkfile workfile = createPrimaryDepreciationWorkfile(january);
		MDepreciationExp pending = createDepreciationExpense(workfile, january, 1);
		moveToAccountingSchema(workfile, pending, inactive);
		workfile.setA_Current_Period(1);
		workfile.setUseLifeMonths(12);
		workfile.setUseLifeMonths_F(12);
		workfile.saveEx();
		assertTrue(workfile.isDepreciated(), "The workfile must be eligible for depreciation");

		ProcessInfo info = rebuildDepreciation(workfile);
		assertFalse(info.isError(), info.getSummary());
		assertTrue(info.getSummary().contains(Msg.getMsg(workfile.getCtx(), "NotActive")), info.getSummary());

		assertTrue(pending.load(getTrxName()), "Rebuilding must preserve the original pending expense");
		assertTrue(pending.isActive(), "A rebuild request alone must not invalidate the existing schedule");
		assertFalse(pending.isProcessed());
		assertEquals(1, DB.getSQLValueEx(getTrxName(),
				"SELECT COUNT(*) FROM A_Depreciation_Exp WHERE A_Asset_ID=? AND C_AcctSchema_ID=?",
				workfile.getA_Asset_ID(), inactive.get_ID()));

		inactive.setIsActive(true);
		inactive.saveEx();
		info = rebuildDepreciation(workfile);
		assertFalse(info.isError(), info.getSummary());
		assertTrue(info.getSummary().endsWith("#1"), info.getSummary());
	}


	@Test
	public void testReactivatedSchemaRequiresRebuildingExpensesAfterCapitalAddition() {
		Properties ctx = Env.getCtx();
		String trxName = getTrxName();
		Timestamp additionDate = Timestamp.valueOf("2025-01-15 00:00:00");
		Timestamp expenseDate = Timestamp.valueOf("2025-01-31 00:00:00");
		MDepreciationWorkfile primary = createPrimaryDepreciationWorkfile(additionDate);
		MDepreciationWorkfile secondary = MDepreciationWorkfile.forA_Asset_ID(ctx, primary.getA_Asset_ID(), trxName).stream()
				.filter(workfile -> workfile.getC_AcctSchema_ID() != primary.getC_AcctSchema_ID()
						&& primary.getPostingType().equals(workfile.getPostingType()))
				.findFirst().orElseThrow();
		secondary.setA_Asset_Cost(new BigDecimal("1200"));
		secondary.setA_Current_Period(1);
		secondary.setDateAcct(expenseDate);
		secondary.setUseLifeMonths(12);
		secondary.setUseLifeMonths_F(12);
		secondary.saveEx();

		MDepreciationExp pending = createDepreciationExpense(secondary, expenseDate, 1);
		MAcctSchema schema = createInactiveAccountingSchema();
		moveToAccountingSchema(secondary, pending, schema);
		MDepreciationExp loadedBeforeAddition = new MDepreciationExp(ctx, pending.get_ID(), trxName);
		MDepreciationExp laterPending = createDepreciationExpense(secondary, Timestamp.valueOf("2025-02-28 00:00:00"), 2);

		MAssetAddition addition = new MAssetAddition(ctx, 0, trxName);
		addition.setA_Asset_ID(primary.getA_Asset_ID());
		addition.setAD_Org_ID(primary.getAD_Org_ID());
		addition.setDateDoc(additionDate);
		addition.setDateAcct(additionDate);
		addition.setC_DocType_ID(DictionaryIDs.C_DocType.ASSET_ADDITION.id);
		addition.setPostingType(primary.getPostingType());
		addition.setA_SourceType(MAssetAddition.A_SOURCETYPE_Manual);
		addition.setA_CapvsExp(MAssetAddition.A_CAPVSEXP_Capital);
		addition.setAssetAmtEntered(new BigDecimal("120"));
		addition.setAssetSourceAmt(addition.getAssetAmtEntered());
		addition.set_Attribute(DocumentEngine.DOCUMENT_POST_IMMEDIATE_AFTER_COMPLETE, false);
		// The original addition lookup and currency cache use a connection outside this test transaction.
		try (MockedStatic<DB> db = Mockito.mockStatic(DB.class, invocation -> {
			if ("getSQLValueEx".equals(invocation.getMethod().getName())
					&& invocation.getArguments().length > 1 && invocation.getArgument(1) instanceof String sql
					&& sql.startsWith("SELECT COUNT(*) FROM A_Asset_Addition WHERE A_Asset_ID=? AND A_CreateAsset='Y'"))
				return 1;
			return invocation.callRealMethod();
		}); MockedStatic<MAcctSchema> schemas = Mockito.mockStatic(MAcctSchema.class, invocation -> {
			if ("get".equals(invocation.getMethod().getName()) && invocation.getArguments().length == 1
					&& Integer.valueOf(schema.get_ID()).equals(invocation.getArgument(0)))
				return schema;
			return invocation.callRealMethod();
		})) {
			addition.saveEx();
			assertFalse(addition.isA_CreateAsset());
			ProcessInfo info = MWorkflow.runDocumentActionWorkflow(addition, DocAction.ACTION_Complete);
			assertFalse(info.isError(), info.getSummary());
		}
		addition.load(trxName);
		assertEquals(DocAction.STATUS_Completed, addition.getDocStatus());
		secondary.load(trxName);
		assertEquals(0, new BigDecimal("1320").compareTo(secondary.getA_Asset_Cost()));
		assertTrue(pending.load(trxName), "The old expense must be preserved while the schema is inactive");
		assertEquals(0, new BigDecimal("20").compareTo(pending.getExpense()));
		assertFalse(pending.isProcessed());
		assertFalse(pending.isActive(), "The preserved expense must be excluded from processing");
		assertTrue(laterPending.load(trxName));
		assertFalse(laterPending.isActive(), "The batch must invalidate the remaining schedule");
		assertFalse(laterPending.isProcessed());

		schema.setIsActive(true);
		schema.saveEx();
		assertThrows(AdempiereException.class, pending::process, "Reactivating the schema alone must not allow the old amount to post");
		assertTrue(loadedBeforeAddition.isActive());
		assertThrows(AdempiereException.class, loadedBeforeAddition::process, "An already-loaded expense must also be rejected");

		MDepreciationEntry depreciation = createDepreciationEntry(secondary, expenseDate);
		assertTrue(pending.load(trxName));
		assertEquals(depreciation.get_ID(), pending.getA_Depreciation_Entry_ID());
		assertDepreciationCompletionRejected(depreciation, "NotActive");
		pending.load(trxName);
		assertFalse(pending.isProcessed());
		secondary.load(trxName);
		assertEquals(0, secondary.getA_Accumulated_Depr().signum());

		ProcessInfo rebuild = rebuildDepreciation(secondary);
		assertFalse(rebuild.isError(), rebuild.getSummary());
		assertTrue(rebuild.getSummary().endsWith("#1"), rebuild.getSummary());
		MDepreciationExp rebuilt = new Query(ctx, MDepreciationExp.Table_Name,
				"A_Asset_ID=? AND C_AcctSchema_ID=? AND PostingType=? AND A_Period=? AND Processed=?", trxName)
				.setParameters(secondary.getA_Asset_ID(), schema.get_ID(), secondary.getPostingType(), 1, false)
				.firstOnly();
		assertNotNull(rebuilt);
		assertNotEquals(pending.get_ID(), rebuilt.get_ID());
		assertTrue(rebuilt.isActive());
		assertEquals(0, new BigDecimal("1320").compareTo(rebuilt.getA_Asset_Cost()));
		assertNotEquals(0, pending.getExpense().compareTo(rebuilt.getExpense()));

		assertDepreciationCompletionRejected(depreciation, "NoLines");
		assertTrue(rebuilt.load(trxName));
		assertFalse(rebuilt.isProcessed());
		assertEquals(0, rebuilt.getA_Depreciation_Entry_ID());

		MDepreciationEntry replacement = createDepreciationEntry(secondary, expenseDate);
		assertDepreciationCompletedAndPosted(replacement, schema, rebuilt.getExpense());
		rebuilt.load(trxName);
		assertEquals(replacement.get_ID(), rebuilt.getA_Depreciation_Entry_ID());
		secondary.load(trxName);
		assertTrue(rebuilt.isProcessed());
		assertEquals(0, rebuilt.getExpense().compareTo(secondary.getA_Accumulated_Depr()));
	}

	@Test
	public void testDepreciationEntryCompletesWithAnAlreadyProcessedExpense() {
		Timestamp date = Timestamp.valueOf("2025-01-31 00:00:00");
		MDepreciationWorkfile workfile = createPrimaryDepreciationWorkfile(date);
		MDepreciationExp expense = createDepreciationExpense(workfile, date, 1);
		MAcctSchema schema = createInactiveAccountingSchema();
		moveToAccountingSchema(workfile, expense, schema);
		schema.setIsActive(true);
		schema.saveEx();

		MDepreciationEntry entry = createDepreciationEntry(workfile, date);
		assertTrue(expense.load(getTrxName()));
		assertEquals(entry.get_ID(), expense.getA_Depreciation_Entry_ID());
		expense.process();

		assertDepreciationCompletedAndPosted(entry, schema, expense.getExpense());
		assertTrue(workfile.load(getTrxName()));
		assertEquals(0, expense.getExpense().compareTo(workfile.getA_Accumulated_Depr()));
	}

	private ProcessInfo assertDepreciationCompletionRejected(MDepreciationEntry entry, String messageKey) {
		ProcessInfo info = completeDepreciationEntry(entry);
		assertTrue(info.isError(), info.getSummary());
		assertTrue(Msg.parseTranslation(entry.getCtx(), info.getSummary()).contains(Msg.getMsg(entry.getCtx(), messageKey)), info.getSummary());
		assertTrue(entry.load(getTrxName()));
		assertNotEquals(DocAction.STATUS_Completed, entry.getDocStatus());
		assertFalse(entry.isProcessed());
		assertFalse(entry.isPosted());
		assertTrue(getDepreciationFacts(entry).isEmpty());
		return info;
	}

	private void assertDepreciationCompletedAndPosted(MDepreciationEntry entry, MAcctSchema schema, BigDecimal amount) {
		ProcessInfo info;
		// Register the temporary schema and use the source schema's GL settings for posting.
		Properties ctx = entry.getCtx();
		MAcctSchemaGL ledger = MAcctSchemaGL.get(ctx, DictionaryIDs.C_AcctSchema.DOLLAR.id);
		try (MockedStatic<MAcctSchema> schemas = Mockito.mockStatic(MAcctSchema.class, Mockito.CALLS_REAL_METHODS);
				MockedStatic<MAcctSchemaGL> ledgers = Mockito.mockStatic(MAcctSchemaGL.class, Mockito.CALLS_REAL_METHODS)) {
			schemas.when(() -> MAcctSchema.getClientAcctSchema(ctx, entry.getAD_Client_ID()))
					.thenReturn(new MAcctSchema[] {schema});
			ledgers.when(() -> MAcctSchemaGL.get(ctx, schema.get_ID())).thenReturn(ledger);
			info = completeDepreciationEntry(entry);
		}
		assertFalse(info.isError(), info.getSummary());
		assertTrue(entry.load(getTrxName()));
		assertEquals(DocAction.STATUS_Completed, entry.getDocStatus());
		assertTrue(entry.isProcessed());
		assertTrue(entry.isPosted());
		List<MFactAcct> facts = getDepreciationFacts(entry);
		assertEquals(2, facts.size());
		assertTrue(facts.stream().allMatch(fact -> fact.getC_AcctSchema_ID() == schema.get_ID()
				&& entry.getPostingType().equals(fact.getPostingType())));
		assertEquals(0, amount.compareTo(facts.stream().map(MFactAcct::getAmtAcctDr).reduce(Env.ZERO, BigDecimal::add)));
		assertEquals(0, amount.compareTo(facts.stream().map(MFactAcct::getAmtAcctCr).reduce(Env.ZERO, BigDecimal::add)));
	}

	private ProcessInfo completeDepreciationEntry(MDepreciationEntry entry) {
		// Model each Complete action as a separate workflow within the rollback-only test.
		getTrx().setLastWFSavepoint(null);
		return MWorkflow.runDocumentActionWorkflow(entry, DocAction.ACTION_Complete);
	}

	private List<MFactAcct> getDepreciationFacts(MDepreciationEntry entry) {
		return new Query(entry.getCtx(), MFactAcct.Table_Name, "AD_Table_ID=? AND Record_ID=?", getTrxName())
				.setParameters(MDepreciationEntry.Table_ID, entry.get_ID()).list();
	}

	private MDepreciationEntry createDepreciationEntry(MDepreciationWorkfile workfile, Timestamp date) {
		MDepreciationEntry entry = new MDepreciationEntry(workfile.getCtx(), 0, getTrxName());
		entry.setAD_Org_ID(workfile.getAD_Org_ID());
		entry.setC_DocType_ID(DictionaryIDs.C_DocType.ASSET_DEPRECIATION.id);
		entry.setC_AcctSchema_ID(workfile.getC_AcctSchema_ID());
		entry.setDateDoc(date);
		entry.setDateAcct(date);
		entry.setPostingType(workfile.getPostingType());
		entry.setIsApproved(false);
		entry.saveEx();
		return entry;
	}

	private ProcessInfo rebuildDepreciation(MDepreciationWorkfile workfile) {
		MProcess process = new Query(workfile.getCtx(), MProcess.Table_Name, MProcess.COLUMNNAME_Classname + "=?", getTrxName())
				.setParameters("org.idempiere.fa.process.A_Depreciation_Workfile_Build").firstOnly();
		assertNotNull(process);
		ProcessInfo info = new ProcessInfo(process.getName(), process.get_ID(), MDepreciationWorkfile.Table_ID, workfile.get_ID());
		info.setClassName(process.getClassname());
		info.setAD_Client_ID(getAD_Client_ID());
		info.setAD_User_ID(getAD_User_ID());
		ProcessUtil.startJavaProcessWithoutTrxClose(workfile.getCtx(), info, getTrx());
		return info;
	}

	private MAcctSchema createInactiveAccountingSchema() {
		Properties ctx = Env.getCtx();
		String trxName = getTrxName();
		MAcctSchema primary = new MAcctSchema(ctx, DictionaryIDs.C_AcctSchema.DOLLAR.id, trxName);
		MAcctSchema inactive = new MAcctSchema(ctx, 0, trxName);
		PO.copyValues(primary, inactive);
		inactive.setName("Inactive depreciation schema " + UUID.randomUUID());
		inactive.setIsActive(false);
		inactive.saveEx();
		assertNotEquals(primary.get_ID(), inactive.get_ID());
		return inactive;
	}

	private MDepreciationWorkfile createPrimaryDepreciationWorkfile(Timestamp date) {
		Properties ctx = Env.getCtx();
		String trxName = getTrxName();
		MAsset asset = new MAsset(ctx, 0, trxName);
		asset.setValue(UUID.randomUUID().toString());
		asset.setName("Depreciation schema test");
		asset.setA_Asset_Group_ID(DictionaryIDs.A_Asset_Group.EQUIPMENT.id);
		asset.setM_Product_ID(DictionaryIDs.M_Product.ASSET_VEHICLE.id);
		asset.setAssetServiceDate(date);
		asset.saveEx();

		MDepreciationWorkfile workfile = MDepreciationWorkfile.get(ctx, asset.get_ID(), MDepreciationExp.POSTINGTYPE_Actual,
				trxName, DictionaryIDs.C_AcctSchema.DOLLAR.id);
		assertNotNull(workfile);
		workfile.setA_Asset_Cost(new BigDecimal("1200"));
		workfile.setDateAcct(date);
		workfile.saveEx();
		asset.changeStatus(MAsset.A_ASSET_STATUS_Activated, date);
		asset.saveEx();
		return workfile;
	}

	private void moveToAccountingSchema(MDepreciationWorkfile workfile, MDepreciationExp expense, MAcctSchema schema) {
		int accountId = MAssetAcct.forA_Asset_ID(workfile.getCtx(), workfile.getC_AcctSchema_ID(),
				workfile.getA_Asset_ID(), workfile.getPostingType(), expense.getDateAcct(), getTrxName()).get_ID();
		MAssetAcct accounts = new MAssetAcct(workfile.getCtx(), accountId, getTrxName());
		accounts.setC_AcctSchema_ID(schema.get_ID());
		accounts.saveEx();
		workfile.setC_AcctSchema_ID(schema.get_ID());
		workfile.saveEx();
		expense.setC_AcctSchema_ID(schema.get_ID());
		expense.saveEx();
	}

	private MDepreciationExp createDepreciationExpense(MDepreciationWorkfile workfile, Timestamp date, int period) {
		MAssetAcct accounts = MAssetAcct.forA_Asset_ID(workfile.getCtx(), workfile.getC_AcctSchema_ID(),
				workfile.getA_Asset_ID(), workfile.getPostingType(), date, getTrxName());
		MDepreciationExp expense = MDepreciationExp.createEntry(workfile.getCtx(), MDepreciationExp.A_ENTRY_TYPE_Depreciation,
				workfile.getA_Asset_ID(), period, date, workfile.getPostingType(), accounts.getA_Depreciation_Acct(),
				accounts.getA_Accumdepreciation_Acct(), new BigDecimal("20"), "Depreciation schema test", workfile);
		expense.setAD_Org_ID(workfile.getAD_Org_ID());
		expense.saveEx(getTrxName());
		return expense;
	}

	/**
	 * IDEMPIERE-5474 - depreciation on 18 months
	 */
	@Test
	public void test18MonthsDepreciation() {
		Properties ctx = Env.getCtx();
		String trxName = getTrxName();

		MAssetGroupAcct aga = new MAssetGroupAcct(ctx, DictionaryIDs.A_Asset_Group_Acct.EQUIPMENT_DOLLAR.id, trxName);
		aga.setUseLifeMonths(18);
		aga.setUseLifeYears(Env.ZERO);
		aga.setUseLifeMonths_F(18);
		aga.setUseLifeYears_F(Env.ZERO);
		aga.saveEx();
		aga.load(trxName);
		assertTrue( ( new BigDecimal("1.5").compareTo(aga.getUseLifeYears()) == 0 ) );
		assertTrue( ( new BigDecimal("1.5").compareTo(aga.getUseLifeYears_F()) == 0 ) );

		MAsset a = new MAsset(ctx, 0, trxName);
		a.setValue("test_18_m");
		a.setName("test_18_m");
		a.setA_Asset_Group_ID(DictionaryIDs.A_Asset_Group.EQUIPMENT.id);
		a.setM_Product_ID(DictionaryIDs.M_Product.ASSET_VEHICLE.id);
		a.setIsOwned(true);
		a.setIsDepreciated(true);
		a.saveEx();

		MAssetAddition aa = new MAssetAddition(ctx, 0, trxName);
		aa.setA_Asset_ID(a.getA_Asset_ID());
		aa.setDateDoc(new Timestamp(System.currentTimeMillis()));
		aa.setA_SourceType(MAssetAddition.A_SOURCETYPE_Manual);
		aa.setAssetAmtEntered(new BigDecimal("12000.0"));
		aa.setAssetSourceAmt(aa.getAssetAmtEntered());
		aa.setA_Salvage_Value(new BigDecimal("2000.0"));
		aa.setC_DocType_ID(DictionaryIDs.C_DocType.ASSET_ADDITION.id);
		aa.saveEx();

		ProcessInfo info = MWorkflow.runDocumentActionWorkflow(aa, DocAction.ACTION_Complete);
		aa.load(getTrxName());
		assertFalse(info.isError(), "Error processing asset addition: " + info.getSummary());
		assertEquals(DocAction.STATUS_Completed, aa.getDocStatus(), "Asset addition status is not completed: " + aa.getDocStatus());
		assertTrue(aa.isPosted(), "Asset addition not posted");

		final String sqlCnt = ""
				+ "SELECT COUNT(*) "
				+ "FROM A_Depreciation_Exp "
				+ "WHERE A_Asset_ID=? AND C_AcctSchema_ID=?";
		int cnt = DB.getSQLValueEx(trxName, sqlCnt, a.getA_Asset_ID(), DictionaryIDs.C_AcctSchema.DOLLAR.id);
		assertEquals(18, cnt);

		final String sqlSumExp = ""
				+ "SELECT SUM(Expense) "
				+ "FROM A_Depreciation_Exp "
				+ "WHERE A_Asset_ID=? AND C_AcctSchema_ID=?";
		BigDecimal sumExp = DB.getSQLValueBDEx(trxName, sqlSumExp, a.getA_Asset_ID(), DictionaryIDs.C_AcctSchema.DOLLAR.id);
		assertTrue( ( new BigDecimal("10000.0").compareTo(sumExp) == 0 ) );

	}

	/**
	 * IDEMPIERE-7049 - document type is mandatory on asset addition
	 */
	@Test
	public void testAssetAdditionRequiresDocType() {
		Properties ctx = Env.getCtx();
		String trxName = getTrxName();

		MAsset a = new MAsset(ctx, 0, trxName);
		a.setValue("test_no_doctype");
		a.setName("test_no_doctype");
		a.setA_Asset_Group_ID(DictionaryIDs.A_Asset_Group.EQUIPMENT.id);
		a.setM_Product_ID(DictionaryIDs.M_Product.ASSET_VEHICLE.id);
		a.setIsOwned(true);
		a.setIsDepreciated(true);
		assertTrue(a.save(trxName), "Asset must save");

		MAssetAddition aa = new MAssetAddition(ctx, 0, trxName);
		aa.setA_Asset_ID(a.getA_Asset_ID());
		aa.setDateDoc(new Timestamp(System.currentTimeMillis()));
		aa.setA_SourceType(MAssetAddition.A_SOURCETYPE_Manual);
		aa.setAssetAmtEntered(new BigDecimal("1000.0"));
		aa.setAssetSourceAmt(aa.getAssetAmtEntered());
		aa.setA_Salvage_Value(Env.ZERO);
		assertTrue(aa.save(trxName), "Asset addition must save");

		ProcessInfo info = MWorkflow.runDocumentActionWorkflow(aa, DocAction.ACTION_Complete);
		aa.load(trxName);
		assertTrue(info.isError(), "Asset addition without document type should not complete");
		assertEquals(DocAction.STATUS_Drafted, aa.getDocStatus(), "Asset addition status should remain drafted");
	}

}
