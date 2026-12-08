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
 * - Alan Lescano                                                      *
 **********************************************************************/

package org.idempiere.test.commission;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;

import org.compiere.model.MCommission;
import org.compiere.model.MCommissionLine;
import org.compiere.util.Env;
import org.idempiere.test.AbstractTestCase;
import org.idempiere.test.DictionaryIDs;
import org.junit.jupiter.api.Test;

/**
 * IDEMPIERE-6939 Line number is created as 0 when choosing multiple product in Commission Line
 */
public class CommissionLineTest extends AbstractTestCase {

	/**
	 * Lines without a line number, as created from a multiple selection in the window,
	 * must get the next line number of their own commission.
	 */
	@Test
	public void testLineNumberIsAssigned() {
		MCommission commission = createCommission();
		assertEquals(10, createLine(commission, 0).getLine(), "Wrong number for the first line");
		assertEquals(20, createLine(commission, 0).getLine(), "Wrong number for the second line");
		assertEquals(30, createLine(commission, 0).getLine(), "Wrong number for the third line");

		MCommission otherCommission = createCommission();
		assertEquals(10, createLine(otherCommission, 0).getLine(), "Line numbers must be assigned per commission");
	}

	/**
	 * A line number given by the user must be kept, and the next one must be assigned after it.
	 */
	@Test
	public void testLineNumberIsKept() {
		MCommission commission = createCommission();
		MCommissionLine line = createLine(commission, 15);
		assertEquals(15, line.getLine(), "Given line number was changed");
		assertEquals(25, createLine(commission, 0).getLine(), "Wrong number for the line added after the given one");

		line.setAmtMultiplier(BigDecimal.valueOf(0.2));
		line.saveEx();
		assertEquals(15, line.getLine(), "Line number was changed when updating the line");
	}

	private MCommission createCommission() {
		MCommission commission = new MCommission(Env.getCtx(), 0, getTrxName());
		commission.setName("Test commission line number");
		commission.setC_BPartner_ID(DictionaryIDs.C_BPartner.GARDEN_USER.id);
		commission.setC_Charge_ID(DictionaryIDs.C_Charge.COMMISSIONS.id);
		commission.setC_Currency_ID(DictionaryIDs.C_Currency.USD.id);
		commission.setDocBasisType(MCommission.DOCBASISTYPE_Invoice);
		commission.setFrequencyType(MCommission.FREQUENCYTYPE_Monthly);
		commission.saveEx();
		return commission;
	}

	private MCommissionLine createLine(MCommission commission, int lineNo) {
		MCommissionLine line = new MCommissionLine(Env.getCtx(), 0, getTrxName());
		line.setC_Commission_ID(commission.getC_Commission_ID());
		line.setM_Product_ID(DictionaryIDs.M_Product.AZALEA_BUSH.id);
		line.setAmtMultiplier(BigDecimal.valueOf(0.1));
		line.setLine(lineNo);
		line.saveEx();
		line.load(getTrxName());
		return line;
	}

}
