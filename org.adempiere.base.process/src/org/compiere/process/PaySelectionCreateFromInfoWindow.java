/******************************************************************************
 * Product: iDempiere ERP & CRM Smart Business Solution                       *
 * Copyright (C) 2026 iDempiere Community                                     *
 * This program is free software; you can redistribute it and/or modify it    *
 * under the terms version 2 of the GNU General Public License as published   *
 * by the Free Software Foundation. This program is distributed in the hope   *
 * that it will be useful, but WITHOUT ANY WARRANTY; without even the implied *
 * warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.           *
 * See the GNU General Public License for more details.                       *
 *****************************************************************************/
package org.compiere.process;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.logging.Level;

import org.adempiere.exceptions.AdempiereException;
import org.compiere.model.MBankAccount;
import org.compiere.model.MPaySelection;
import org.compiere.model.MPaySelectionCheck;
import org.compiere.model.MPaySelectionLine;
import org.compiere.model.MPayment;
import org.compiere.model.MProcess;
import org.compiere.model.MProcessPara;
import org.compiere.model.MRefList;
import org.compiere.model.MRole;
import org.compiere.model.Query;
import org.compiere.model.SystemIDs;
import org.compiere.model.X_C_BankAccountDoc;
import org.compiere.util.DB;
import org.compiere.util.DisplayType;
import org.compiere.util.Env;
import org.compiere.util.Msg;
import org.compiere.util.Trx;
import org.compiere.util.Util;

/**
 * IDEMPIERE-7188 Create Payment Selection and Lines from Info Window selection.
 * 
 * @author Logilite Technologies
 */
@org.adempiere.base.annotation.Process
public class PaySelectionCreateFromInfoWindow extends SvrProcess
{
	/** Bank Account Parameter */
	private int p_C_BankAccount_ID = 0;
	/** Pay Date Parameter */
	private Timestamp p_PayDate = null;
	/** Payment Rule Parameter */
	private String p_PaymentRule = null;
	/** One payment per invoice */
	private boolean p_IsOnePaymentPerInvoice = false;
	/** Create payments immediately */
	private boolean p_CreatePayments = false;

	@Override
	protected void prepare()
	{
		ProcessInfoParameter[] para = getParameter();
		for (int i = 0; i < para.length; i++)
		{
			String name = para[i].getParameterName();
			if (para[i].getParameter() == null)
			{
				continue;
			}
			else if (name.equals("C_BankAccount_ID"))
			{
				p_C_BankAccount_ID = para[i].getParameterAsInt();
			}
			else if (name.equals("PayDate"))
			{
				p_PayDate = (Timestamp) para[i].getParameter();
			}
			else if (name.equals("PaymentRule"))
			{
				p_PaymentRule = (String) para[i].getParameter();
			}
			else if (name.equalsIgnoreCase(MPaySelection.COLUMNNAME_IsOnePaymentPerInvoice))
			{
				p_IsOnePaymentPerInvoice = para[i].getParameterAsBoolean();
			}
			else if (name.equalsIgnoreCase("IsCreatePayments"))
			{
				p_CreatePayments = para[i].getParameterAsBoolean();
			}
			else
			{
				MProcessPara.validateUnknownParameter(getProcessInfo().getAD_Process_ID(), para[i]);
			}
		}

		if (p_PayDate == null)
		{
			p_PayDate = Env.getContextAsDate(getCtx(), Env.DATE);
			if (p_PayDate == null)
			{
				p_PayDate = new Timestamp(System.currentTimeMillis());
			}
		}
	}

	@Override
	protected String doIt() throws Exception
	{
		if (p_C_BankAccount_ID <= 0)
		{
			throw new AdempiereException("@FillMandatory@ @C_BankAccount_ID@");
		}
		if (Util.isEmpty(p_PaymentRule, true))
		{
			throw new AdempiereException("@FillMandatory@ @PaymentRule@");
		}

		String ruleName = MRefList.getListName(getCtx(), SystemIDs.REFERENCE_PAYMENTRULE, p_PaymentRule);
		if (Util.isEmpty(ruleName, true))
		{
			ruleName = p_PaymentRule;
		}

		// Validate payment rule and role access when creating payments immediately
		if (p_CreatePayments)
		{
			Boolean formAccess = MRole.getDefault(getCtx(), false).getFormAccess(SystemIDs.FORM_PAYMENT_PRINT_EXPORT);
			if (!Boolean.TRUE.equals(formAccess))
			{
				throw new AdempiereException("@AccessTableNoUpdate@");
			}
			String[] supportedRules = { MPaySelectionCheck.PAYMENTRULE_Check, MPaySelectionCheck.PAYMENTRULE_CreditCard, MPaySelectionCheck.PAYMENTRULE_DirectDeposit, MPaySelectionCheck.PAYMENTRULE_DirectDebit };
			boolean supported = false;
			for (String rule : supportedRules)
			{
				if (rule.equals(p_PaymentRule))
				{
					supported = true;
					break;
				}
			}
			if (!supported)
			{
				StringBuilder supportedNames = new StringBuilder();
				for (String rule : supportedRules)
				{
					if (supportedNames.length() > 0)
					{
						supportedNames.append(", ");
					}
					String name = MRefList.getListName(getCtx(), SystemIDs.REFERENCE_PAYMENTRULE, rule);
					supportedNames.append(!Util.isEmpty(name, true) ? name : rule);
				}
				throw new AdempiereException("@Invalid@ @PaymentRule@: " + ruleName + " (@NotSupported@ - " + supportedNames + ")");
			}
		}

		MBankAccount ba = new MBankAccount(getCtx(), p_C_BankAccount_ID, get_TrxName());
		if (ba.get_ID() == 0 || !ba.isActive())
		{
			throw new AdempiereException("@NotFound@ @C_BankAccount_ID@: " + p_C_BankAccount_ID);
		}
		if (ba.getAD_Client_ID() != getAD_Client_ID()
				|| !MRole.getDefault(getCtx(), false).isOrgAccess(ba.getAD_Org_ID(), true))
		{
			throw new AdempiereException("@AccessTableNoUpdate@");
		}

		int bankCurrencyID = ba.getC_Currency_ID();

		// Query selected invoices from T_Selection before creating the header
		StringBuilder sql = new StringBuilder("SELECT i.C_Invoice_ID, i.IsSOTrx, i.C_Currency_ID, ")
				.append("currencyConvertInvoice(i.C_Invoice_ID, ?, invoiceOpen(i.C_Invoice_ID, i.C_InvoicePaySchedule_ID), ?), ") // 1, 2: OpenAmt in Bank Currency
				.append("currencyConvert(invoiceDiscount(i.C_Invoice_ID, ?, i.C_InvoicePaySchedule_ID), i.C_Currency_ID, ?, ?, i.C_ConversionType_ID, i.AD_Client_ID, i.AD_Org_ID), ") // 3, 4, 5: DiscountAmt
				.append("currencyConvert(invoiceWriteOff(i.C_Invoice_ID), i.C_Currency_ID, ?, ?, i.C_ConversionType_ID, i.AD_Client_ID, i.AD_Org_ID), ") // 6, 7: WriteOffAmt
				.append("currencyConvertInvoice(i.C_Invoice_ID, ?, invoiceOpen(i.C_Invoice_ID, i.C_InvoicePaySchedule_ID) - invoiceDiscount(i.C_Invoice_ID, ?, i.C_InvoicePaySchedule_ID), ?), ") // 8, 9, 10: PayAmt
				.append("i.PaymentRule, i.DocumentNo ")
				.append("FROM C_Invoice_v i ")
				// Info Window key: C_InvoicePaySchedule_ID, or -C_Invoice_ID for invoices without pay schedule
				.append("INNER JOIN T_Selection s ON (COALESCE(i.C_InvoicePaySchedule_ID, -i.C_Invoice_ID) = s.T_Selection_ID) ")
				.append("WHERE s.AD_PInstance_ID = ? ")
				.append("ORDER BY i.DueDate, i.C_BPartner_ID, i.C_Invoice_ID");

		List<List<Object>> rows = DB.getSQLArrayObjectsEx(get_TrxName(), sql.toString(),
				bankCurrencyID, p_PayDate,
				p_PayDate, bankCurrencyID, p_PayDate,
				bankCurrencyID, p_PayDate,
				bankCurrencyID, p_PayDate, p_PayDate,
				getAD_PInstance_ID());

		if (rows == null || rows.isEmpty())
		{
			throw new AdempiereException("@NoSelection@");
		}

		// Create Header
		MPaySelection ps = new MPaySelection(getCtx(), 0, get_TrxName());
		String name = Msg.getMsg(getCtx(), "VPaySelect") + " - " + ruleName + " - " + DisplayType.getDateFormat().format(p_PayDate);
		ps.setName(name);
		ps.setPayDate(p_PayDate);
		ps.setC_BankAccount_ID(p_C_BankAccount_ID);
		ps.setIsApproved(true);
		ps.setIsOnePaymentPerInvoice(p_IsOnePaymentPerInvoice);
		ps.saveEx();

		int linesCount = 0;
		Set<Integer> processedInvoiceIds = new HashSet<>();
		for (List<Object> row : rows)
		{
			int cInvoiceID = ((Number) row.get(0)).intValue();
			boolean isSOTrx = "Y".equals(row.get(1));
			String invoicePaymentRule = (String) row.get(7);
			String documentNo = (String) row.get(8);
			// Same rule as the Payment Selection (manual) form: Direct Debit collects
			// customer invoices with payment rule Direct Debit, other rules pay vendor documents
			boolean isDirectDebit = MPaySelectionCheck.PAYMENTRULE_DirectDebit.equals(p_PaymentRule);
			if (isDirectDebit != isSOTrx
					|| (isDirectDebit && !MPaySelectionCheck.PAYMENTRULE_DirectDebit.equals(invoicePaymentRule)))
			{
				throw new AdempiereException("@Invalid@ @PaymentRule@ / @IsSOTrx@ - @C_Invoice_ID@: " + documentNo);
			}

			BigDecimal openAmt = toBigDecimal(row.get(3));
			BigDecimal discountAmt = toBigDecimal(row.get(4));
			if (discountAmt == null)
			{
				discountAmt = BigDecimal.ZERO;
			}
			// Apply invoice-level write-off only once across multiple selected pay schedule rows
			BigDecimal writeOffAmt = BigDecimal.ZERO;
			if (processedInvoiceIds.add(cInvoiceID))
			{
				writeOffAmt = toBigDecimal(row.get(5));
				if (writeOffAmt == null)
				{
					writeOffAmt = BigDecimal.ZERO;
				}
			}
			BigDecimal payAmt = toBigDecimal(row.get(6));

			if (openAmt == null || payAmt == null)
			{
				throw new AdempiereException(Msg.getMsg(getCtx(), "PaymentSelectAmtNull"));
			}

			linesCount++;
			MPaySelectionLine psl = new MPaySelectionLine(ps, linesCount * 10, p_PaymentRule);
			psl.setInvoice(cInvoiceID, isSOTrx, openAmt, payAmt, discountAmt, writeOffAmt);
			psl.saveEx();

			if (log.isLoggable(Level.FINE))
			{
				log.fine("Created Line " + linesCount + " for C_Invoice_ID=" + cInvoiceID + ", PayAmt=" + payAmt);
			}
		}

		if (linesCount == 0)
		{
			throw new AdempiereException("@NoSelection@");
		}

		// Optionally create checks/payments immediately
		int checksCreated = 0;
		int paymentsCreated = 0;
		if (p_CreatePayments)
		{
			MProcess proc = MProcess.get(getCtx(), SystemIDs.PROCESS_C_PAYSELECTION_CREATEPAYMENT);
			if (proc == null || proc.get_ID() == 0)
			{
				throw new AdempiereException("@NotFound@ @AD_Process_ID@=" + SystemIDs.PROCESS_C_PAYSELECTION_CREATEPAYMENT);
			}

			ProcessInfo pi = new ProcessInfo("PaySelectionCreateCheck", proc.getAD_Process_ID(), MPaySelection.Table_ID, ps.getC_PaySelection_ID());
			pi.setAD_User_ID(getAD_User_ID());
			pi.setAD_Client_ID(getAD_Client_ID());
			ProcessInfoParameter piParam = new ProcessInfoParameter(MPaySelection.COLUMNNAME_IsOnePaymentPerInvoice, p_IsOnePaymentPerInvoice, "", "", "");
			pi.setParameter(new ProcessInfoParameter[] { piParam });

			boolean ok = proc.processIt(pi, Trx.get(get_TrxName(), false), false);
			if (!ok || pi.isError())
			{
				throw new AdempiereException(pi.getSummary());
			}

			List<MPaySelectionCheck> checks = new Query(getCtx(), MPaySelectionCheck.Table_Name, "C_PaySelection_ID = ?", get_TrxName())
					.setParameters(ps.getC_PaySelection_ID())
					.list();

			checksCreated = checks.size();

			// Check numbers come from the bank account document, as in the Payment Print/Export form
			X_C_BankAccountDoc bankAccountDoc = null;
			if (MPaySelectionCheck.PAYMENTRULE_Check.equals(p_PaymentRule))
			{
				bankAccountDoc = new Query(getCtx(), X_C_BankAccountDoc.Table_Name,
						"C_BankAccount_ID=? AND PaymentRule=? AND CurrentNext > 0", get_TrxName())
						.setParameters(ps.getC_BankAccount_ID(), p_PaymentRule)
						.setOnlyActiveRecords(true)
						.setOrderBy(X_C_BankAccountDoc.COLUMNNAME_C_BankAccountDoc_ID)
						.first();
				if (bankAccountDoc != null)
				{
					// Lock until transaction end and reload so concurrent runs serialize on CurrentNext
					DB.getDatabase().forUpdate(bankAccountDoc, 0);
					bankAccountDoc.load(get_TrxName());
				}
				if (bankAccountDoc == null || !bankAccountDoc.isActive() || bankAccountDoc.getCurrentNext() <= 0)
				{
					throw new AdempiereException("@NotFound@ @C_BankAccountDoc_ID@ - @C_BankAccount_ID@: " + ba.getName()
							+ ", @PaymentRule@: " + ruleName);
				}
			}
			int nextDocNo = bankAccountDoc != null ? bankAccountDoc.getCurrentNext() : 0;

			for (MPaySelectionCheck check : checks)
			{
				if (bankAccountDoc != null)
				{
					String docNo = String.valueOf(nextDocNo++);
					if (isCheckNumberUsed(ps.getC_BankAccount_ID(), ps.getC_PaySelection_ID(), docNo))
					{
						throw new AdempiereException("@AlreadyExists@ @CheckNo@: " + docNo + " (@C_BankAccount_ID@: " + ba.getName() + ")");
					}
					// Resolve any lazy sequence number before overwriting with the bank check number
					check.getDocumentNo();
					check.setDocumentNo(docNo);
					check.saveEx();
				}
				MPaySelectionCheck.confirmPrint(check, null);
				if (check.getC_Payment_ID() > 0)
				{
					paymentsCreated++;
				}
			}

			if (bankAccountDoc != null && nextDocNo != bankAccountDoc.getCurrentNext())
			{
				bankAccountDoc.setCurrentNext(nextDocNo);
				bankAccountDoc.saveEx();
			}
		}

		addLog(ps.getC_PaySelection_ID(), p_PayDate, ps.getTotalAmt(), ps.getName(), MPaySelection.Table_ID, ps.getC_PaySelection_ID());

		StringBuilder resultMsg = new StringBuilder("@C_PaySelection_ID@: ")
				.append(ps.toString())
				.append(" (@C_PaySelectionLine_ID@: ").append(linesCount).append(")");

		if (p_CreatePayments)
		{
			resultMsg.append(" - @C_PaySelectionCheck_ID@: ").append(checksCreated);
			if (paymentsCreated > 0)
			{
				resultMsg.append(" - @C_Payment_ID@: ").append(paymentsCreated);
			}
		}

		return resultMsg.toString();
	}

	private static BigDecimal toBigDecimal(Object value)
	{
		if (value == null)
		{
			return null;
		}
		if (value instanceof BigDecimal)
		{
			return (BigDecimal) value;
		}
		return new BigDecimal(value.toString());
	}

	/**
	 * Check whether the given check number is already allocated to an active,
	 * non-voided/non-reversed payment selection check or check payment on the bank account.
	 *
	 * @param bankAccountID C_BankAccount_ID
	 * @param paySelectionID current C_PaySelection_ID whose provisional sibling checks should be excluded
	 * @param docNo check number
	 * @return true if already used
	 */
	private boolean isCheckNumberUsed(int bankAccountID, int paySelectionID, String docNo)
	{
		String checkSql = "SELECT 1 FROM C_PaySelectionCheck psc "
				+ "INNER JOIN C_PaySelection ps ON (psc.C_PaySelection_ID = ps.C_PaySelection_ID) "
				+ "LEFT OUTER JOIN C_Payment pmt ON (psc.C_Payment_ID = pmt.C_Payment_ID) "
				+ "WHERE ps.C_BankAccount_ID = ? AND psc.PaymentRule = ? AND psc.DocumentNo = ? "
				+ "AND ps.C_PaySelection_ID <> ? AND psc.IsActive = 'Y' "
				+ "AND (pmt.C_Payment_ID IS NULL OR pmt.DocStatus NOT IN ('VO', 'RE'))";
		if (DB.getSQLValueEx(get_TrxName(), checkSql, bankAccountID, MPaySelectionCheck.PAYMENTRULE_Check, docNo, paySelectionID) > 0)
		{
			return true;
		}

		String paymentSql = "SELECT 1 FROM C_Payment "
				+ "WHERE C_BankAccount_ID = ? AND TenderType = ? AND IsReceipt = 'N' AND CheckNo = ? "
				+ "AND IsActive = 'Y' AND DocStatus NOT IN ('VO', 'RE')";
		return DB.getSQLValueEx(get_TrxName(), paymentSql, bankAccountID, MPayment.TENDERTYPE_Check, docNo) > 0;
	}
}
