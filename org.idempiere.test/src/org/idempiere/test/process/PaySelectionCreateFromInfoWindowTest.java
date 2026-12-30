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
 * - Logilite Technologies                                             *
 **********************************************************************/
package org.idempiere.test.process;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.List;

import org.compiere.model.MBankAccount;
import org.compiere.model.MBPartner;
import org.compiere.model.MInvoice;
import org.compiere.model.MInvoiceLine;
import org.compiere.model.MInvoicePaySchedule;
import org.compiere.model.MPInstance;
import org.compiere.model.MPaySelection;
import org.compiere.model.MPaySelectionCheck;
import org.compiere.model.MPaySelectionLine;
import org.compiere.model.MPayment;
import org.compiere.model.MProcess;
import org.compiere.model.MRole;
import org.compiere.model.MSequence;
import org.compiere.model.MSysConfig;
import org.compiere.model.Query;
import org.compiere.model.SystemIDs;
import org.compiere.model.X_C_BankAccountDoc;
import org.compiere.process.DocAction;
import org.compiere.process.ProcessInfo;
import org.compiere.process.ProcessInfoParameter;
import org.compiere.process.ServerProcessCtl;
import org.compiere.util.DB;
import org.compiere.util.Env;
import org.compiere.util.Msg;
import org.compiere.util.TimeUtil;
import org.compiere.wf.MWorkflow;
import org.idempiere.test.AbstractTestCase;
import org.idempiere.test.DictionaryIDs;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

/**
 * IDEMPIERE-7188 Tests for {@link org.compiere.process.PaySelectionCreateFromInfoWindow}
 */
public class PaySelectionCreateFromInfoWindowTest extends AbstractTestCase {

	private static final String PROCESS_VALUE = "PaySelectionCreateFromInfoWindow";

	/**
	 * Only the selected invoice gets a payment selection line.
	 */
	@Test
	public void testCreateLinesForSelectedInvoiceOnly() {
		MInvoice selected = createCompletedVendorInvoice(new BigDecimal("10"));
		MInvoice notSelected = createCompletedVendorInvoice(new BigDecimal("20"));

		ProcessInfo pi = runProcess(List.of(-selected.getC_Invoice_ID()), MInvoice.PAYMENTRULE_Check);
		assertFalse(pi.isError(), pi.getSummary());

		int paySelectionID = DB.getSQLValueEx(getTrxName(),
				"SELECT MAX(C_PaySelection_ID) FROM C_PaySelectionLine WHERE C_Invoice_ID=?", selected.getC_Invoice_ID());
		assertTrue(paySelectionID > 0, "Payment selection line not created for selected invoice");

		List<MPaySelectionLine> lines = new Query(Env.getCtx(), MPaySelectionLine.Table_Name, MPaySelection.COLUMNNAME_C_PaySelection_ID + "=?", getTrxName())
				.setParameters(paySelectionID)
				.list();
		assertEquals(1, lines.size(), "Unexpected number of payment selection lines");
		assertEquals(selected.getC_Invoice_ID(), lines.get(0).getC_Invoice_ID());
		assertFalse(lines.get(0).isSOTrx(), "Vendor invoice line must not be a sales transaction");
		assertTrue(lines.stream().noneMatch(l -> l.getC_Invoice_ID() == notSelected.getC_Invoice_ID()));
	}

	/**
	 * Direct Debit only applies to customer invoices; a vendor invoice must be rejected.
	 */
	@Test
	public void testDirectDebitRejectsVendorInvoice() {
		MInvoice invoice = createCompletedVendorInvoice(new BigDecimal("10"));

		ProcessInfo pi = runProcess(List.of(-invoice.getC_Invoice_ID()), MInvoice.PAYMENTRULE_DirectDebit);
		assertTrue(pi.isError(), "Direct Debit must not accept a vendor invoice");
	}

	/**
	 * For an invoice with multi-installment payment schedule (using built-in 50% Immediate / 50% in 30 days),
	 * selecting only the 1st scheduled installment creates a payment selection line for that installment amount only.
	 */
	@Test
	public void testPayFirstScheduledPayment() {
		// Invoice of 100 USD (Schedule 1 = 50 USD, Schedule 2 = 50 USD)
		MInvoice invoice = createCompletedVendorInvoice(new BigDecimal("100"), DictionaryIDs.C_PaymentTerm.FIFTY_IMMEDIATE_FIFTY_30DAYS.id);

		// Verify 2 payment schedule lines were generated on completion
		List<MInvoicePaySchedule> schedules = new Query(Env.getCtx(), MInvoicePaySchedule.Table_Name,
				"C_Invoice_ID = ?", getTrxName())
				.setParameters(invoice.getC_Invoice_ID())
				.setOrderBy(MInvoicePaySchedule.COLUMNNAME_C_InvoicePaySchedule_ID)
				.list();
		assertEquals(2, schedules.size(), "Expected 2 invoice pay schedule lines");
		MInvoicePaySchedule schedule1 = schedules.get(0);
		MInvoicePaySchedule schedule2 = schedules.get(1);

		assertEquals(0, new BigDecimal("50.00").compareTo(schedule1.getDueAmt()), "Schedule 1 due amount must be 50.00");
		assertEquals(0, new BigDecimal("50.00").compareTo(schedule2.getDueAmt()), "Schedule 2 due amount must be 50.00");

		// Select ONLY the 1st scheduled payment (positive C_InvoicePaySchedule_ID in Info Window key)
		ProcessInfo pi = runProcess(List.of(schedule1.getC_InvoicePaySchedule_ID()), MInvoice.PAYMENTRULE_Check);
		assertFalse(pi.isError(), pi.getSummary());

		int paySelectionID = DB.getSQLValueEx(getTrxName(),
				"SELECT MAX(C_PaySelection_ID) FROM C_PaySelectionLine WHERE C_Invoice_ID=?", invoice.getC_Invoice_ID());
		assertTrue(paySelectionID > 0, "Payment selection line not created for selected schedule");

		List<MPaySelectionLine> lines = new Query(Env.getCtx(), MPaySelectionLine.Table_Name,
				MPaySelection.COLUMNNAME_C_PaySelection_ID + "=?", getTrxName())
				.setParameters(paySelectionID)
				.list();
		assertEquals(1, lines.size(), "Only 1 payment selection line should be created for the selected schedule");

		MPaySelectionLine line = lines.get(0);
		assertEquals(invoice.getC_Invoice_ID(), line.getC_Invoice_ID());
		// Open amount for schedule 1 is 50.00 (not the entire invoice total 100.00)
		assertEquals(0, new BigDecimal("50.00").compareTo(line.getOpenAmt()), "Expected open amount 50.00");
		assertEquals(0, schedule1.getDiscountAmt().compareTo(line.getDiscountAmt()), "Discount amount must match schedule discount");
		assertEquals(0, schedule1.getDueAmt().subtract(schedule1.getDiscountAmt()).compareTo(line.getPayAmt()), "Expected pay amount matching schedule");
		assertEquals(0, BigDecimal.ZERO.compareTo(line.getDifferenceAmt()), "Expected difference amount 0.00");
	}

	/**
	 * When multiple payment schedule installments of the same invoice are selected alongside a nonzero
	 * custom invoice write-off, the write-off is applied once per invoice in lines and generated checks,
	 * while write-off on another invoice is still retained.
	 */
	@Test
	public void testWriteOffAppliedOncePerInvoiceAcrossSchedules() {
		String writeOffSysConfigName = "PAYSELECTION_CUSTOM_INVOICEWRITEOFF_FUNCTION";
		MSysConfig writeOffConfig = new Query(Env.getCtx(), MSysConfig.Table_Name,
				"Name=? AND AD_Client_ID=? AND AD_Org_ID=0", getTrxName())
				.setParameters(writeOffSysConfigName, getAD_Client_ID())
				.setOnlyActiveRecords(true)
				.first();
		if (writeOffConfig == null) {
			writeOffConfig = new MSysConfig(Env.getCtx(), 0, getTrxName());
			writeOffConfig.setAD_Org_ID(0);
			writeOffConfig.setName(writeOffSysConfigName);
			writeOffConfig.setEntityType("U");
			writeOffConfig.setConfigurationLevel(MSysConfig.CONFIGURATIONLEVEL_Client);
		}
		// SIGN(C_Invoice_ID) returns 1 on both PostgreSQL and Oracle without requiring DDL
		writeOffConfig.setValue("SIGN");
		writeOffConfig.saveEx();

		MInvoice invoice1 = createCompletedVendorInvoice(new BigDecimal("100"), DictionaryIDs.C_PaymentTerm.FIFTY_IMMEDIATE_FIFTY_30DAYS.id);
		List<MInvoicePaySchedule> schedules = new Query(Env.getCtx(), MInvoicePaySchedule.Table_Name,
				"C_Invoice_ID=?", getTrxName())
				.setParameters(invoice1.getC_Invoice_ID())
				.setOrderBy(MInvoicePaySchedule.COLUMNNAME_C_InvoicePaySchedule_ID)
				.list();
		assertEquals(2, schedules.size(), "Expected 2 invoice pay schedule lines");
		MInvoicePaySchedule schedule1 = schedules.get(0);
		MInvoicePaySchedule schedule2 = schedules.get(1);

		MInvoice invoice2 = createCompletedVendorInvoice(new BigDecimal("40"));

		ProcessInfo pi = runProcess(
				List.of(schedule1.getC_InvoicePaySchedule_ID(), schedule2.getC_InvoicePaySchedule_ID(), -invoice2.getC_Invoice_ID()),
				MInvoice.PAYMENTRULE_Check, "Y", "Y");
		assertFalse(pi.isError(), pi.getSummary());

		int paySelectionID = DB.getSQLValueEx(getTrxName(),
				"SELECT MAX(C_PaySelection_ID) FROM C_PaySelectionLine WHERE C_Invoice_ID=?", invoice1.getC_Invoice_ID());
		assertTrue(paySelectionID > 0, "Payment selection lines not created");

		List<MPaySelectionLine> lines = new Query(Env.getCtx(), MPaySelectionLine.Table_Name,
				MPaySelection.COLUMNNAME_C_PaySelection_ID + "=?", getTrxName())
				.setParameters(paySelectionID)
				.setOrderBy(MPaySelectionLine.COLUMNNAME_Line)
				.list();
		assertEquals(3, lines.size(), "Expected 3 payment selection lines (2 schedules + 1 second invoice)");

		List<MPaySelectionCheck> checks = new Query(Env.getCtx(), MPaySelectionCheck.Table_Name,
				MPaySelection.COLUMNNAME_C_PaySelection_ID + "=?", getTrxName())
				.setParameters(paySelectionID)
				.setOrderBy(MPaySelectionCheck.COLUMNNAME_C_PaySelectionCheck_ID)
				.list();
		assertEquals(3, checks.size(), "Expected 3 payment selection checks when IsOnePaymentPerInvoice=Y");

		BigDecimal expectedOneWriteOff = new BigDecimal("1.00");
		int inv1Count = 0;
		int inv1NonZeroWriteOffCount = 0;
		int inv1ZeroWriteOffCount = 0;
		BigDecimal inv1LineWriteOffTotal = BigDecimal.ZERO;
		BigDecimal inv1CheckWriteOffTotal = BigDecimal.ZERO;

		int inv2Count = 0;
		for (MPaySelectionLine line : lines) {
			assertTrue(line.getC_PaySelectionCheck_ID() > 0, "Selection line must link to a generated check");
			MPaySelectionCheck check = new MPaySelectionCheck(Env.getCtx(), line.getC_PaySelectionCheck_ID(), getTrxName());
			assertTrue(check.get_ID() > 0, "Generated check must exist");

			if (line.getC_Invoice_ID() == invoice1.getC_Invoice_ID()) {
				inv1Count++;
				assertEquals(0, new BigDecimal("50.00").compareTo(line.getPayAmt()), "Schedule PayAmt must remain 50.00");
				inv1LineWriteOffTotal = inv1LineWriteOffTotal.add(line.getWriteOffAmt());
				inv1CheckWriteOffTotal = inv1CheckWriteOffTotal.add(check.getWriteOffAmt());
				if (line.getWriteOffAmt().compareTo(expectedOneWriteOff) == 0) {
					inv1NonZeroWriteOffCount++;
					assertEquals(0, expectedOneWriteOff.compareTo(check.getWriteOffAmt()),
							"First check for invoice1 must carry the 1.00 write-off");
				} else if (line.getWriteOffAmt().compareTo(BigDecimal.ZERO) == 0) {
					inv1ZeroWriteOffCount++;
					assertEquals(0, BigDecimal.ZERO.compareTo(check.getWriteOffAmt()),
							"Subsequent check for invoice1 must have 0.00 write-off");
				}
			} else if (line.getC_Invoice_ID() == invoice2.getC_Invoice_ID()) {
				inv2Count++;
				assertEquals(0, new BigDecimal("40.00").compareTo(line.getPayAmt()), "Invoice2 PayAmt must remain 40.00");
				assertEquals(0, expectedOneWriteOff.compareTo(line.getWriteOffAmt()),
						"Invoice2 line must retain its 1.00 write-off");
				assertEquals(0, expectedOneWriteOff.compareTo(check.getWriteOffAmt()),
						"Invoice2 check must retain its 1.00 write-off");
			}
		}

		assertEquals(2, inv1Count, "Expected 2 lines for invoice1");
		assertEquals(1, inv1NonZeroWriteOffCount, "Expected exactly 1 line with 1.00 write-off for invoice1");
		assertEquals(1, inv1ZeroWriteOffCount, "Expected exactly 1 line with 0.00 write-off for invoice1");
		assertEquals(0, expectedOneWriteOff.compareTo(inv1LineWriteOffTotal),
				"Total line write-off for invoice1 must equal 1.00");
		assertEquals(0, expectedOneWriteOff.compareTo(inv1CheckWriteOffTotal),
				"Total check write-off for invoice1 must equal 1.00");
		assertEquals(1, inv2Count, "Expected 1 line for invoice2");
	}

	/**
	 * Creating payments immediately for Check assigns bank account check numbers,
	 * advances CurrentNext, and creates a C_Payment.
	 */
	@Test
	public void testCreatePaymentsImmediatelyWithCheck() {
		X_C_BankAccountDoc bankAccountDoc = new Query(Env.getCtx(), X_C_BankAccountDoc.Table_Name,
				"C_BankAccount_ID=? AND PaymentRule=? AND CurrentNext > 0", getTrxName())
				.setParameters(DictionaryIDs.C_BankAccount.ACCOUNT_1234.id, MInvoice.PAYMENTRULE_Check)
				.setOnlyActiveRecords(true)
				.setOrderBy(X_C_BankAccountDoc.COLUMNNAME_C_BankAccountDoc_ID)
				.first();
		assertTrue(bankAccountDoc != null && bankAccountDoc.get_ID() > 0, "Expected active Check C_BankAccountDoc");
		int expectedDocNo = bankAccountDoc.getCurrentNext();

		MInvoice invoice = createCompletedVendorInvoice(new BigDecimal("25"));
		ProcessInfo pi = runProcess(List.of(-invoice.getC_Invoice_ID()), MInvoice.PAYMENTRULE_Check, "Y");
		assertFalse(pi.isError(), pi.getSummary());

		int paySelectionID = DB.getSQLValueEx(getTrxName(),
				"SELECT MAX(C_PaySelection_ID) FROM C_PaySelectionLine WHERE C_Invoice_ID=?", invoice.getC_Invoice_ID());
		assertTrue(paySelectionID > 0, "Payment selection line not created");

		List<MPaySelectionCheck> checks = new Query(Env.getCtx(), MPaySelectionCheck.Table_Name,
				MPaySelection.COLUMNNAME_C_PaySelection_ID + "=?", getTrxName())
				.setParameters(paySelectionID)
				.list();
		assertEquals(1, checks.size(), "Expected 1 payment selection check");
		MPaySelectionCheck check = checks.get(0);
		assertEquals(String.valueOf(expectedDocNo), check.getDocumentNo(), "Check DocumentNo must come from C_BankAccountDoc");
		assertTrue(check.getC_Payment_ID() > 0, "Payment must be created when IsCreatePayments=Y");

		bankAccountDoc.load(getTrxName());
		assertEquals(expectedDocNo + 1, bankAccountDoc.getCurrentNext(), "C_BankAccountDoc.CurrentNext must advance by 1");
	}

	/**
	 * Unsupported payment rules (such as Cash) are rejected when IsCreatePayments=Y,
	 * while selection-only creation (IsCreatePayments=N) remains allowed.
	 */
	@Test
	public void testCreatePaymentsRejectsUnsupportedPaymentRule() {
		MInvoice invoice = createCompletedVendorInvoice(new BigDecimal("15"));

		ProcessInfo rejected = runProcess(List.of(-invoice.getC_Invoice_ID()), MInvoice.PAYMENTRULE_Cash, "Y");
		assertTrue(rejected.isError(), "Cash payment rule must be rejected when IsCreatePayments=Y");
		assertFalse(rejected.getSummary().contains("@"), "Error message must not contain untranslated tokens: " + rejected.getSummary());

		ProcessInfo allowed = runProcess(List.of(-invoice.getC_Invoice_ID()), MInvoice.PAYMENTRULE_Cash, "N");
		assertFalse(allowed.isError(), allowed.getSummary());
	}

	/**
	 * Direct Debit on customer invoices: succeeds when invoice PaymentRule is DirectDebit,
	 * rejects customer invoice with OnCredit, and rejects Check on customer invoice.
	 */
	@Test
	public void testDirectDebitCustomerInvoiceValidation() {
		MInvoice ddCustomer = createCompletedInvoice(true, MInvoice.PAYMENTRULE_DirectDebit, new BigDecimal("40"), DictionaryIDs.C_PaymentTerm.IMMEDIATE.id);
		MInvoice creditCustomer = createCompletedInvoice(true, MInvoice.PAYMENTRULE_OnCredit, new BigDecimal("40"), DictionaryIDs.C_PaymentTerm.IMMEDIATE.id);

		// Customer invoice with OnCredit must be rejected by DirectDebit
		ProcessInfo wrongInvRule = runProcess(List.of(-creditCustomer.getC_Invoice_ID()), MInvoice.PAYMENTRULE_DirectDebit, "N");
		assertTrue(wrongInvRule.isError(), "Direct Debit must reject customer invoice with PaymentRule=OnCredit");

		// Customer invoice must be rejected by Check (non-DirectDebit rule)
		ProcessInfo checkOnCustomer = runProcess(List.of(-ddCustomer.getC_Invoice_ID()), MInvoice.PAYMENTRULE_Check, "N");
		assertTrue(checkOnCustomer.isError(), "Check payment rule must reject customer invoice");

		// Customer invoice with DirectDebit must succeed with DirectDebit
		ProcessInfo validDD = runProcess(List.of(-ddCustomer.getC_Invoice_ID()), MInvoice.PAYMENTRULE_DirectDebit, "N");
		assertFalse(validDD.isError(), validDD.getSummary());

		int paySelectionID = DB.getSQLValueEx(getTrxName(),
				"SELECT MAX(C_PaySelection_ID) FROM C_PaySelectionLine WHERE C_Invoice_ID=?", ddCustomer.getC_Invoice_ID());
		assertTrue(paySelectionID > 0, "Payment selection line not created for Direct Debit customer invoice");
		List<MPaySelectionLine> lines = new Query(Env.getCtx(), MPaySelectionLine.Table_Name,
				MPaySelection.COLUMNNAME_C_PaySelection_ID + "=?", getTrxName())
				.setParameters(paySelectionID)
				.list();
		assertEquals(1, lines.size());
		assertTrue(lines.get(0).isSOTrx(), "Customer invoice line must be a sales transaction");
	}

	/**
	 * With IsOnePaymentPerInvoice=Y and IsCreatePayments=Y for 2 invoices of the same BPartner,
	 * 2 checks with consecutive bank account check numbers and 2 payments are created.
	 */
	@Test
	public void testOnePaymentPerInvoiceCreatesConsecutiveChecks() {
		X_C_BankAccountDoc bankAccountDoc = new Query(Env.getCtx(), X_C_BankAccountDoc.Table_Name,
				"C_BankAccount_ID=? AND PaymentRule=? AND CurrentNext > 0", getTrxName())
				.setParameters(DictionaryIDs.C_BankAccount.ACCOUNT_1234.id, MInvoice.PAYMENTRULE_Check)
				.setOnlyActiveRecords(true)
				.setOrderBy(X_C_BankAccountDoc.COLUMNNAME_C_BankAccountDoc_ID)
				.first();
		assertTrue(bankAccountDoc != null && bankAccountDoc.get_ID() > 0, "Expected active Check C_BankAccountDoc");
		int expectedDocNo = bankAccountDoc.getCurrentNext();

		MInvoice inv1 = createCompletedVendorInvoice(new BigDecimal("10"));
		MInvoice inv2 = createCompletedVendorInvoice(new BigDecimal("20"));

		ProcessInfo pi = runProcess(List.of(-inv1.getC_Invoice_ID(), -inv2.getC_Invoice_ID()), MInvoice.PAYMENTRULE_Check, "Y", "Y");
		assertFalse(pi.isError(), pi.getSummary());

		int paySelectionID = DB.getSQLValueEx(getTrxName(),
				"SELECT MAX(C_PaySelection_ID) FROM C_PaySelectionLine WHERE C_Invoice_ID=?", inv1.getC_Invoice_ID());
		List<MPaySelectionCheck> checks = new Query(Env.getCtx(), MPaySelectionCheck.Table_Name,
				MPaySelection.COLUMNNAME_C_PaySelection_ID + "=?", getTrxName())
				.setParameters(paySelectionID)
				.setOrderBy(MPaySelectionCheck.COLUMNNAME_C_PaySelectionCheck_ID)
				.list();
		assertEquals(2, checks.size(), "IsOnePaymentPerInvoice=Y must create 1 check per invoice");
		assertEquals(String.valueOf(expectedDocNo), checks.get(0).getDocumentNo());
		assertEquals(String.valueOf(expectedDocNo + 1), checks.get(1).getDocumentNo());
		assertTrue(checks.get(0).getC_Payment_ID() > 0 && checks.get(1).getC_Payment_ID() > 0);

		bankAccountDoc.load(getTrxName());
		assertEquals(expectedDocNo + 2, bankAccountDoc.getCurrentNext(), "CurrentNext must advance by 2");
	}

	/**
	 * Duplicate check numbers already used on an active payment or pay selection check
	 * for the same bank account must be rejected before saving/committing the check.
	 */
	@Test
	public void testCreatePaymentsRejectsDuplicateCheckNumber() {
		X_C_BankAccountDoc bankAccountDoc = new Query(Env.getCtx(), X_C_BankAccountDoc.Table_Name,
				"C_BankAccount_ID=? AND PaymentRule=? AND CurrentNext > 0", getTrxName())
				.setParameters(DictionaryIDs.C_BankAccount.ACCOUNT_1234.id, MInvoice.PAYMENTRULE_Check)
				.setOnlyActiveRecords(true)
				.setOrderBy(X_C_BankAccountDoc.COLUMNNAME_C_BankAccountDoc_ID)
				.first();
		assertTrue(bankAccountDoc != null && bankAccountDoc.get_ID() > 0, "Expected active Check C_BankAccountDoc");
		int currentNext = bankAccountDoc.getCurrentNext();

		MPayment existingCheck = new MPayment(Env.getCtx(), 0, getTrxName());
		existingCheck.setC_BPartner_ID(DictionaryIDs.C_BPartner.PATIO.id);
		existingCheck.setBankCheck(DictionaryIDs.C_BankAccount.ACCOUNT_1234.id, false, String.valueOf(currentNext));
		existingCheck.setAmount(DictionaryIDs.C_Currency.USD.id, new BigDecimal("10"));
		existingCheck.saveEx();

		MInvoice invoice = createCompletedVendorInvoice(new BigDecimal("25"));
		ProcessInfo pi = runProcess(List.of(-invoice.getC_Invoice_ID()), MInvoice.PAYMENTRULE_Check, "Y");
		assertTrue(pi.isError(), "Duplicate check number must be rejected");
		assertFalse(pi.getSummary().contains("@"), "Error message must not contain untranslated tokens: " + pi.getSummary());

		bankAccountDoc.load(getTrxName());
		assertEquals(currentNext, bankAccountDoc.getCurrentNext(), "CurrentNext must not advance when duplicate check is rejected");
	}

	/**
	 * Empty selection (no rows in T_Selection) must fail with @NoSelection@.
	 */
	@Test
	public void testEmptySelectionThrowsError() {
		ProcessInfo pi = runProcess(List.of(), MInvoice.PAYMENTRULE_Check, "N", "N");
		assertTrue(pi.isError(), "Empty selection must fail");
		assertTrue(pi.getSummary().contains(Msg.getMsg(Env.getCtx(), "NoSelection")),
				"Expected NoSelection error, got: " + pi.getSummary());
	}

	/**
	 * When LAZY_GENERATE_DOCUMENTNO_FROM_SEQUENCE is enabled, committing the transaction
	 * must not overwrite the bank check number assigned to MPaySelectionCheck.
	 */
	@Test
	public void testCreatePaymentsWithLazyDocumentNoKeepsBankCheckNumber() {
		int expectedCheckNo = 5000;
		int testBankAccountID = 0;
		int testBankAccountDocID = 0;
		int paySelectionID = 0;
		int invoiceID = 0;
		int paymentID = 0;
		boolean bankSetupCommitted = false;
		boolean processCommitted = false;

		try (MockedStatic<MSysConfig> mockedSysConfig = Mockito.mockStatic(MSysConfig.class, Mockito.CALLS_REAL_METHODS)) {
			mockedSysConfig.when(() -> MSysConfig.getBooleanValue(MSysConfig.LAZY_GENERATE_DOCUMENTNO_FROM_SEQUENCE, false, getAD_Client_ID()))
					.thenReturn(true);

			int[] bankIds = createTestBankAccountWithCheckDoc(expectedCheckNo, "Test Lazy DocNo");
			testBankAccountID = bankIds[0];
			testBankAccountDocID = bankIds[1];
			bankSetupCommitted = true;

			MInvoice invoice = createCompletedVendorInvoice(new BigDecimal("25"));
			invoiceID = invoice.getC_Invoice_ID();

			ProcessInfo pi = runProcess(List.of(-invoiceID), testBankAccountID, MInvoice.PAYMENTRULE_Check, "Y", "N");
			assertFalse(pi.isError(), pi.getSummary());

			paySelectionID = DB.getSQLValueEx(getTrxName(),
					"SELECT MAX(C_PaySelection_ID) FROM C_PaySelectionLine WHERE C_Invoice_ID=?", invoiceID);
			assertTrue(paySelectionID > 0, "Payment selection line not created");

			List<MPaySelectionCheck> checks = new Query(Env.getCtx(), MPaySelectionCheck.Table_Name,
					MPaySelection.COLUMNNAME_C_PaySelection_ID + "=?", getTrxName())
					.setParameters(paySelectionID)
					.list();
			assertEquals(1, checks.size(), "Expected 1 payment selection check");
			paymentID = checks.get(0).getC_Payment_ID();
			assertTrue(paymentID > 0, "Payment must be created");

			commit();
			processCommitted = true;

			MPaySelectionCheck reloadedCheck = new MPaySelectionCheck(Env.getCtx(), checks.get(0).getC_PaySelectionCheck_ID(), null);
			MPayment reloadedPayment = new MPayment(Env.getCtx(), paymentID, null);
			assertEquals(String.valueOf(expectedCheckNo), reloadedCheck.getDocumentNo(),
					"Check DocumentNo must remain the bank check number after commit");
			assertEquals(reloadedCheck.getDocumentNo(), reloadedPayment.getCheckNo(),
					"Payment CheckNo must match Check DocumentNo after commit");
		} finally {
			if (!processCommitted) {
				rollback();
			}
			if (bankSetupCommitted) {
				boolean cleanupSucceeded = false;
				try {
					if (processCommitted) {
						if (paySelectionID > 0) {
							List<MPaySelectionLine> linesToDelete = new Query(Env.getCtx(), MPaySelectionLine.Table_Name,
									MPaySelection.COLUMNNAME_C_PaySelection_ID + "=?", getTrxName())
									.setParameters(paySelectionID).list();
							for (MPaySelectionLine psl : linesToDelete) {
								psl.deleteEx(true);
							}
							List<MPaySelectionCheck> checksToDelete = new Query(Env.getCtx(), MPaySelectionCheck.Table_Name,
									MPaySelection.COLUMNNAME_C_PaySelection_ID + "=?", getTrxName())
									.setParameters(paySelectionID).list();
							for (MPaySelectionCheck psc : checksToDelete) {
								psc.deleteEx(true);
							}
							MPaySelection ps = new MPaySelection(Env.getCtx(), paySelectionID, getTrxName());
							if (ps.get_ID() > 0) {
								ps.deleteEx(true);
							}
						}
						if (paymentID > 0) {
							MPayment payment = new MPayment(Env.getCtx(), paymentID, getTrxName());
							if (payment.get_ID() > 0 && !DocAction.STATUS_Voided.equals(payment.getDocStatus())
									&& !DocAction.STATUS_Reversed.equals(payment.getDocStatus())) {
								ProcessInfo voidInfo = MWorkflow.runDocumentActionWorkflow(payment, DocAction.ACTION_Void);
								assertFalse(voidInfo.isError(), voidInfo.getSummary());
								payment.load(getTrxName());
								assertTrue(DocAction.STATUS_Voided.equals(payment.getDocStatus())
										|| DocAction.STATUS_Reversed.equals(payment.getDocStatus()),
										"Expected voided or reversed payment status, got: " + payment.getDocStatus());
							}
						}
						if (invoiceID > 0) {
							MInvoice invoice = new MInvoice(Env.getCtx(), invoiceID, getTrxName());
							if (invoice.get_ID() > 0 && !DocAction.STATUS_Voided.equals(invoice.getDocStatus())
									&& !DocAction.STATUS_Reversed.equals(invoice.getDocStatus())) {
								ProcessInfo voidInfo = MWorkflow.runDocumentActionWorkflow(invoice, DocAction.ACTION_Void);
								assertFalse(voidInfo.isError(), voidInfo.getSummary());
								invoice.load(getTrxName());
								assertTrue(DocAction.STATUS_Voided.equals(invoice.getDocStatus())
										|| DocAction.STATUS_Reversed.equals(invoice.getDocStatus()),
										"Expected voided or reversed invoice status, got: " + invoice.getDocStatus());
							}
						}
					}
					cleanupTestBankAccountAndDoc(testBankAccountID, testBankAccountDocID, processCommitted);
					commit();
					cleanupSucceeded = true;
				} finally {
					if (!cleanupSucceeded) {
						rollback();
					}
				}
			}
		}
	}

	/**
	 * When multiple checks are created in the same C_PaySelection, a sibling check's
	 * provisional table-sequence DocumentNo matching C_BankAccountDoc.CurrentNext must not
	 * trigger a false duplicate check number error.
	 */
	@Test
	public void testMultipleChecksIgnoreSiblingProvisionalDocumentNo() {
		MSequence seq = new Query(Env.getCtx(), MSequence.Table_Name,
				"Name=? AND AD_Client_ID IN (0, ?)", getTrxName())
				.setParameters("DocumentNo_" + MPaySelectionCheck.Table_Name, getAD_Client_ID())
				.setOrderBy("AD_Client_ID DESC")
				.first();
		assertTrue(seq != null && seq.get_ID() > 0, "Expected DocumentNo_C_PaySelectionCheck sequence");

		// Align C_BankAccountDoc.CurrentNext with the 2nd sibling check's provisional DocumentNo
		int expectedFirstCheckNo = seq.getCurrentNext() + seq.getIncrementNo();
		int testBankAccountID = 0;
		int testBankAccountDocID = 0;
		boolean bankSetupCommitted = false;

		try (MockedStatic<MSysConfig> mockedSysConfig = Mockito.mockStatic(MSysConfig.class, Mockito.CALLS_REAL_METHODS)) {
			mockedSysConfig.when(() -> MSysConfig.getBooleanValue(MSysConfig.LAZY_GENERATE_DOCUMENTNO_FROM_SEQUENCE, false, getAD_Client_ID()))
					.thenReturn(false);

			int[] bankIds = createTestBankAccountWithCheckDoc(expectedFirstCheckNo, "Test Sibling DocNo");
			testBankAccountID = bankIds[0];
			testBankAccountDocID = bankIds[1];
			bankSetupCommitted = true;

			MInvoice inv1 = createCompletedVendorInvoice(new BigDecimal("10"));
			MInvoice inv2 = createCompletedVendorInvoice(new BigDecimal("20"));

			ProcessInfo pi = runProcess(List.of(-inv1.getC_Invoice_ID(), -inv2.getC_Invoice_ID()), testBankAccountID, MInvoice.PAYMENTRULE_Check, "Y", "Y");
			assertFalse(pi.isError(), pi.getSummary());

			int paySelectionID = DB.getSQLValueEx(getTrxName(),
					"SELECT MAX(C_PaySelection_ID) FROM C_PaySelectionLine WHERE C_Invoice_ID=?", inv1.getC_Invoice_ID());
			List<MPaySelectionCheck> checks = new Query(Env.getCtx(), MPaySelectionCheck.Table_Name,
					MPaySelection.COLUMNNAME_C_PaySelection_ID + "=?", getTrxName())
					.setParameters(paySelectionID)
					.setOrderBy(MPaySelectionCheck.COLUMNNAME_C_PaySelectionCheck_ID)
					.list();
			assertEquals(2, checks.size(), "IsOnePaymentPerInvoice=Y must create 1 check per invoice");
			assertEquals(String.valueOf(expectedFirstCheckNo), checks.get(0).getDocumentNo());
			assertEquals(String.valueOf(expectedFirstCheckNo + 1), checks.get(1).getDocumentNo());
		} finally {
			rollback();
			if (bankSetupCommitted) {
				boolean cleanupSucceeded = false;
				try {
					cleanupTestBankAccountAndDoc(testBankAccountID, testBankAccountDocID, false);
					commit();
					cleanupSucceeded = true;
				} finally {
					if (!cleanupSucceeded) {
						rollback();
					}
				}
			}
		}
	}

	/**
	 * Creating payments immediately (IsCreatePayments=Y) requires read-write access
	 * to Payment Print/Export form; selection-only creation (IsCreatePayments=N) remains allowed.
	 */
	@Test
	public void testCreatePaymentsRequiresPaymentPrintFormAccess() {
		MInvoice invoice = createCompletedVendorInvoice(new BigDecimal("25"));
		MRole spyRole = Mockito.spy(MRole.getDefault(Env.getCtx(), false));
		Mockito.doReturn(Boolean.FALSE).when(spyRole).getFormAccess(SystemIDs.FORM_PAYMENT_PRINT_EXPORT);

		try (MockedStatic<MRole> mockedRole = Mockito.mockStatic(MRole.class, Mockito.CALLS_REAL_METHODS)) {
			mockedRole.when(() -> MRole.getDefault(Env.getCtx(), false)).thenReturn(spyRole);

			ProcessInfo rejected = runProcess(List.of(-invoice.getC_Invoice_ID()), MInvoice.PAYMENTRULE_Check, "Y");
			assertTrue(rejected.isError(), "IsCreatePayments=Y must fail without Payment Print/Export form access");
			assertFalse(rejected.getSummary().contains("@"), "Error message must not contain untranslated tokens: " + rejected.getSummary());
			assertTrue(rejected.getSummary().contains(Msg.getMsg(Env.getCtx(), "AccessTableNoUpdate")),
					"Expected AccessTableNoUpdate error, got: " + rejected.getSummary());

			ProcessInfo allowed = runProcess(List.of(-invoice.getC_Invoice_ID()), MInvoice.PAYMENTRULE_Check, "N");
			assertFalse(allowed.isError(), allowed.getSummary());
		}
	}

	/**
	 * Role must have read-write organization access to the selected bank account.
	 */
	@Test
	public void testRejectsBankAccountWithoutOrgWriteAccess() {
		MBankAccount ba = MBankAccount.get(Env.getCtx(), DictionaryIDs.C_BankAccount.ACCOUNT_1234.id);
		MInvoice invoice = createCompletedVendorInvoice(new BigDecimal("25"));
		MRole spyRole = Mockito.spy(MRole.getDefault(Env.getCtx(), false));
		Mockito.doReturn(false).when(spyRole).isOrgAccess(ba.getAD_Org_ID(), true);

		try (MockedStatic<MRole> mockedRole = Mockito.mockStatic(MRole.class, Mockito.CALLS_REAL_METHODS)) {
			mockedRole.when(() -> MRole.getDefault(Env.getCtx(), false)).thenReturn(spyRole);

			ProcessInfo rejected = runProcess(List.of(-invoice.getC_Invoice_ID()), MInvoice.PAYMENTRULE_Check, "N");
			assertTrue(rejected.isError(), "Selection must fail without write org access to the bank account");
			assertFalse(rejected.getSummary().contains("@"), "Error message must not contain untranslated tokens: " + rejected.getSummary());
			assertTrue(rejected.getSummary().contains(Msg.getMsg(Env.getCtx(), "AccessTableNoUpdate")),
					"Expected AccessTableNoUpdate error, got: " + rejected.getSummary());
		}
	}

	private int[] createTestBankAccountWithCheckDoc(int currentNext, String namePrefix) {
		MBankAccount sharedAccount = MBankAccount.get(Env.getCtx(), DictionaryIDs.C_BankAccount.ACCOUNT_1234.id);
		assertTrue(sharedAccount != null && sharedAccount.get_ID() > 0, "Expected ACCOUNT_1234");

		String suffix = String.valueOf(System.nanoTime());
		MBankAccount testBankAccount = new MBankAccount(Env.getCtx(), 0, getTrxName());
		testBankAccount.setC_Bank_ID(sharedAccount.getC_Bank_ID());
		testBankAccount.setC_Currency_ID(DictionaryIDs.C_Currency.USD.id);
		testBankAccount.setAccountNo("TEST-" + suffix);
		testBankAccount.setValue("TEST-" + suffix);
		testBankAccount.setName(namePrefix + " " + suffix);
		testBankAccount.setBankAccountType(MBankAccount.BANKACCOUNTTYPE_Checking);
		testBankAccount.saveEx();

		X_C_BankAccountDoc testBankAccountDoc = new X_C_BankAccountDoc(Env.getCtx(), 0, getTrxName());
		testBankAccountDoc.setC_BankAccount_ID(testBankAccount.getC_BankAccount_ID());
		testBankAccountDoc.setName("Check " + suffix);
		testBankAccountDoc.setPaymentRule(MInvoice.PAYMENTRULE_Check);
		testBankAccountDoc.setCurrentNext(currentNext);
		testBankAccountDoc.saveEx();

		// MPaySelection.getC_Currency_ID() and MPayment.beforeSave() query C_BankAccount outside the caller trx
		commit();
		return new int[] { testBankAccount.getC_BankAccount_ID(), testBankAccountDoc.getC_BankAccountDoc_ID() };
	}

	private void cleanupTestBankAccountAndDoc(int testBankAccountID, int testBankAccountDocID, boolean hasCommittedPayments) {
		if (testBankAccountDocID > 0) {
			X_C_BankAccountDoc docToDelete = new X_C_BankAccountDoc(Env.getCtx(), testBankAccountDocID, getTrxName());
			if (docToDelete.get_ID() > 0) {
				docToDelete.deleteEx(true);
			}
		}
		if (testBankAccountID > 0) {
			MBankAccount baToClean = new MBankAccount(Env.getCtx(), testBankAccountID, getTrxName());
			if (baToClean.get_ID() > 0) {
				if (!hasCommittedPayments) {
					baToClean.deleteEx(true);
				} else {
					baToClean.setIsActive(false);
					baToClean.saveEx();
				}
			}
		}
	}

	private MInvoice createCompletedVendorInvoice(BigDecimal price) {
		return createCompletedVendorInvoice(price, DictionaryIDs.C_PaymentTerm.IMMEDIATE.id);
	}

	private MInvoice createCompletedVendorInvoice(BigDecimal price, int paymentTermID) {
		return createCompletedInvoice(false, MInvoice.PAYMENTRULE_OnCredit, price, paymentTermID);
	}

	private MInvoice createCompletedInvoice(boolean isSOTrx, String paymentRule, BigDecimal price, int paymentTermID) {
		MInvoice invoice = new MInvoice(Env.getCtx(), 0, getTrxName());
		invoice.setBPartner(MBPartner.get(Env.getCtx(), DictionaryIDs.C_BPartner.PATIO.id));
		invoice.setIsSOTrx(isSOTrx);
		invoice.setC_DocTypeTarget_ID();
		invoice.setC_Currency_ID(DictionaryIDs.C_Currency.USD.id);
		invoice.setPaymentRule(paymentRule);
		invoice.setC_PaymentTerm_ID(paymentTermID);
		invoice.setDateAcct(TimeUtil.getDay(System.currentTimeMillis()));
		invoice.setDateOrdered(invoice.getDateAcct());
		invoice.saveEx();

		MInvoiceLine line = new MInvoiceLine(invoice);
		line.setC_Charge_ID(DictionaryIDs.C_Charge.COMMISSIONS.id);
		line.setQty(BigDecimal.ONE);
		line.setPrice(price);
		line.saveEx();

		ProcessInfo info = MWorkflow.runDocumentActionWorkflow(invoice, DocAction.ACTION_Complete);
		assertFalse(info.isError(), info.getSummary());
		invoice.load(getTrxName());
		assertEquals(DocAction.STATUS_Completed, invoice.getDocStatus());
		return invoice;
	}

	private ProcessInfo runProcess(List<Integer> selectedKeys, String paymentRule) {
		return runProcess(selectedKeys, paymentRule, "N");
	}

	private ProcessInfo runProcess(List<Integer> selectedKeys, String paymentRule, String isCreatePayments) {
		return runProcess(selectedKeys, paymentRule, isCreatePayments, "N");
	}

	private ProcessInfo runProcess(List<Integer> selectedKeys, String paymentRule, String isCreatePayments, String isOnePaymentPerInvoice) {
		return runProcess(selectedKeys, DictionaryIDs.C_BankAccount.ACCOUNT_1234.id, paymentRule, isCreatePayments, isOnePaymentPerInvoice);
	}

	private ProcessInfo runProcess(List<Integer> selectedKeys, int bankAccountID, String paymentRule, String isCreatePayments, String isOnePaymentPerInvoice) {
		int processId = MProcess.getProcess_ID(PROCESS_VALUE, getTrxName());
		assertTrue(processId > 0, "Process not found: " + PROCESS_VALUE);
		MProcess process = MProcess.get(Env.getCtx(), processId);

		MPInstance instance = new MPInstance(Env.getCtx(), processId, 0, 0, null);
		instance.saveEx();
		DB.createT_Selection(instance.getAD_PInstance_ID(), selectedKeys, getTrxName());

		Timestamp payDate = TimeUtil.getDay(System.currentTimeMillis());
		ProcessInfo pi = new ProcessInfo(process.getName(), processId);
		pi.setAD_PInstance_ID(instance.getAD_PInstance_ID());
		pi.setAD_Client_ID(getAD_Client_ID());
		pi.setAD_User_ID(getAD_User_ID());
		pi.setTransactionName(getTrxName());
		pi.setParameter(new ProcessInfoParameter[] {
			new ProcessInfoParameter("C_BankAccount_ID", BigDecimal.valueOf(bankAccountID), null, null, null),
			new ProcessInfoParameter("PayDate", payDate, null, null, null),
			new ProcessInfoParameter("PaymentRule", paymentRule, null, null, null),
			new ProcessInfoParameter(MPaySelection.COLUMNNAME_IsOnePaymentPerInvoice, isOnePaymentPerInvoice, null, null, null),
			new ProcessInfoParameter("IsCreatePayments", isCreatePayments, null, null, null)
		});
		ServerProcessCtl.process(pi, getTrx(), false);
		return pi;
	}
}
