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
 **********************************************************************/
package org.idempiere.test.base;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.adempiere.base.SignDatabaseBuildApplication;
import org.compiere.Adempiere;
import org.compiere.util.CPreparedStatement;
import org.compiere.util.CLogMgt;
import org.compiere.util.DB;
import org.compiere.util.Ini;
import org.eclipse.equinox.app.IApplication;
import org.idempiere.test.AbstractTestCase;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

class SignDatabaseBuildApplicationTest extends AbstractTestCase {

	@Test
	void signsWithDatabaseInitializationOnly() throws Exception {
		String version = "14.0.0.qualifier";
		String update = "UPDATE AD_System SET LastBuildInfo = ?";
		CPreparedStatement statement = mock(CPreparedStatement.class);
		when(statement.executeUpdate()).thenReturn(1);

		try (MockedStatic<Ini> ini = mockStatic(Ini.class);
				MockedStatic<CLogMgt> logging = mockStatic(CLogMgt.class);
				MockedStatic<Adempiere> adempiere = mockStatic(Adempiere.class);
				MockedStatic<DB> db = mockStatic(DB.class)) {
			adempiere.when(Adempiere::getVersion).thenReturn(version);
			db.when(DB::isConnected).thenReturn(true);
			db.when(() -> DB.prepareStatement(update, null)).thenReturn(statement);

			assertEquals(IApplication.EXIT_OK, new SignDatabaseBuildApplication().start(null),
					"Database signing should return EXIT_OK");

			ini.verify(() -> Ini.setClient(false));
			ini.verify(() -> Ini.loadProperties(false));
			adempiere.verify(Adempiere::initializeDatabaseConnection);
			adempiere.verify(Adempiere::getVersion);
			adempiere.verifyNoMoreInteractions();
			verify(statement).setString(1, version);
			verify(statement).executeUpdate();
			db.verify(() -> DB.close(statement));
		}
	}
}
