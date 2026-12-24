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
package org.idempiere.test.pipo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Locale;
import java.util.Properties;
import java.util.UUID;

import org.adempiere.pipo2.PackIn;
import org.compiere.model.MAttachment;
import org.compiere.model.MAttachmentEntry;
import org.compiere.model.MColumn;
import org.compiere.model.MPackageImp;
import org.compiere.model.MPackageImpDetail;
import org.compiere.model.MSysConfig;
import org.compiere.model.MTable;
import org.compiere.model.SystemIDs;
import org.compiere.model.X_AD_Package_Imp;
import org.compiere.model.X_AD_Package_Imp_Proc;
import org.compiere.util.DB;
import org.compiere.util.Env;
import org.compiere.util.Trx;
import org.idempiere.test.AbstractTestCase;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

/**
 * Verify that a failed pack in sets the PK_Status of AD_Package_Imp (and AD_Package_Imp_Inst)
 * to Import Failed instead of leaving it in Installing, and that the log (with the unresolved
 * elements list on failures) is attached to the AD_Package_Imp record, also on success.
 */
public class PackInTest extends AbstractTestCase {

	@Test
	public void testUnresolvedElements() throws Exception {
		Path file = createPackageFile(
				"<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
				+ "<idempiere Name=\"zzzTestPackInUnresolved\" Version=\"1.0.0\" idempiereVersion=\"\" DataBaseVersion=\"\""
				+ " Description=\"Test package with unresolved elements\" Author=\"PackInTest\" AuthorEmail=\"test@example.com\""
				+ " CreatedDate=\"2026-04-13 15:51:18.0\" UpdatedDate=\"2026-04-29 14:51:32.596\" PackOutVersion=\"100\" UpdateDictionary=\"false\""
				+ " Client=\"11-GardenWorld-GardenWorld\" AD_Client_UU=\"3268b9a8-10d8-466d-96e5-aa01166408fa\">\n"
				+ "  <AD_Process>\n"
				+ "    <EntityType>U</EntityType>\n"
				+ "    <Name>zzzTestPackInUnresolved</Name>\n"
				+ "    <Value>zzzTestPackInUnresolved</Value>\n"
				+ "    <AD_Workflow_ID reference=\"uuid\" reference-key=\"AD_Workflow\">00000000-0000-0000-0000-00000000abcd</AD_Workflow_ID>\n"
				+ "  </AD_Process>\n"
				+ "</idempiere>\n");

		PackIn packIn = newPackIn(file, "zzzTestPackInUnresolved");
		try {
			try (MockedStatic<MSysConfig> mocked = Mockito.mockStatic(MSysConfig.class, Mockito.CALLS_REAL_METHODS)) {
				stubNotifierSettings(mocked);

				// the AD_Workflow_ID reference does not exist, so the AD_Process element stays unresolved
				// and the import must fail with "Unresolved elements"
				RuntimeException ex = assertThrows(RuntimeException.class, () -> packIn.importXML(file.toString(), Env.getCtx(), getTrxName()));
				assertEquals("Unresolved elements", ex.getMessage());

				packIn.getNotifier().notifyRecipient();
			}

			// the import transaction rolled back, the Import Failed status must have been persisted on rollback
			rollback();

			assertImportFailed(packIn, "zzzTestPackInUnresolved");
		} finally {
			rollback();
			cleanup("zzzTestPackInUnresolved", packIn.getAD_Package_Imp_ID());
		}
	}

	@Test
	public void testParseError() throws Exception {
		Path file = createPackageFile(
				"<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
				+ "<idempiere Name=\"zzzTestPackInParseError\" Version=\"1.0.0\" idempiereVersion=\"\" DataBaseVersion=\"\""
				+ " Description=\"Test package with a parse error\" Author=\"PackInTest\" AuthorEmail=\"test@example.com\""
				+ " CreatedDate=\"2026-04-13 15:51:18.0\" UpdatedDate=\"2026-04-29 14:51:32.596\" PackOutVersion=\"100\" UpdateDictionary=\"false\""
				+ " Client=\"11-GardenWorld-GardenWorld\" AD_Client_UU=\"3268b9a8-10d8-466d-96e5-aa01166408fa\">\n"
				+ "  <AD_Process>\n"
				+ "</idempiere>\n");

		PackIn packIn = newPackIn(file, "zzzTestPackInParseError");
		try {
			try (MockedStatic<MSysConfig> mocked = Mockito.mockStatic(MSysConfig.class, Mockito.CALLS_REAL_METHODS)) {
				stubNotifierSettings(mocked);

				// the unclosed AD_Process element makes the parsing fail after the AD_Package_Imp record was created
				assertThrows(RuntimeException.class, () -> packIn.importXML(file.toString(), Env.getCtx(), getTrxName()));

				packIn.getNotifier().notifyRecipient();
			}

			rollback();

			assertImportFailed(packIn, "zzzTestPackInParseError");
		} finally {
			rollback();
			cleanup("zzzTestPackInParseError", packIn.getAD_Package_Imp_ID());
		}
	}

	@Test
	public void testSuccessfulImport() throws Exception {
		Path file = createPackageFile(
				"<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
				+ "<idempiere Name=\"zzzTestPackInSuccess\" Version=\"1.0.0\" idempiereVersion=\"\" DataBaseVersion=\"\""
				+ " Description=\"Test package imported successfully\" Author=\"PackInTest\" AuthorEmail=\"test@example.com\""
				+ " CreatedDate=\"2026-04-13 15:51:18.0\" UpdatedDate=\"2026-04-29 14:51:32.596\" PackOutVersion=\"100\" UpdateDictionary=\"false\""
				+ " Client=\"11-GardenWorld-GardenWorld\" AD_Client_UU=\"3268b9a8-10d8-466d-96e5-aa01166408fa\">\n"
				+ "  <AD_Message>\n"
				+ "    <EntityType>U</EntityType>\n"
				+ "    <Value>zzzTestPackInSuccess</Value>\n"
				+ "    <MsgType>I</MsgType>\n"
				+ "    <MsgText>Test message for a successful pack in</MsgText>\n"
				+ "  </AD_Message>\n"
				+ "</idempiere>\n");

		PackIn packIn = newPackIn(file, "zzzTestPackInSuccess");
		try {
			try (MockedStatic<MSysConfig> mocked = Mockito.mockStatic(MSysConfig.class, Mockito.CALLS_REAL_METHODS)) {
				stubNotifierSettings(mocked);

				String msg = packIn.importXML(file.toString(), Env.getCtx(), getTrxName());
				assertTrue(msg.startsWith("Processed="), msg);

				packIn.getNotifier().notifyRecipient();
			}

			// commit the import to persist the Completed status, as the pack in entry points do
			commit();

			MPackageImp packageImp = new MPackageImp(Env.getCtx(), packIn.getAD_Package_Imp_ID(), null);
			assertEquals(MPackageImp.PACKAGE_STATUS_COMPLETED, packageImp.getPK_Status(),
					"PK_Status must be Completed successfully on success");

			MAttachment attachment = MAttachment.get(Env.getCtx(), X_AD_Package_Imp.Table_ID, packIn.getAD_Package_Imp_ID());
			assertNotNull(attachment, "The log must be attached to the AD_Package_Imp record also on success");
			MAttachmentEntry resultLog = findAttachmentEntry(attachment, "result_");
			assertNotNull(resultLog, "The attachment must contain a result_*.log entry on success");
			String content = new String(resultLog.getData(), StandardCharsets.UTF_8);
			assertTrue(content.contains(MPackageImp.PACKAGE_STATUS_COMPLETED),
					"The log must contain the status lines:\n" + content);
			assertTrue(content.contains("AD_Message=zzzTestPackInSuccess"),
					"The log must contain the successful objects list:\n" + content);
		} finally {
			rollback();
			cleanup("zzzTestPackInSuccess", packIn.getAD_Package_Imp_ID());
		}
	}

	@Test
	public void testMetaDataCacheInvalidationAfterSQL() throws Exception {
		String tableName = "ZZZ_PackInMetaTest";
		String colAName = "ZZZ_ColA";
		String colBName = "ZZZ_ColB";
		String pkgSqlStmt = "zzzTestPackInMetaSQLStmt";
		String pkgSqlMand = "zzzTestPackInMetaSQLMand";
		PackIn packIn1 = null;
		PackIn packIn2 = null;

		try {
			Properties sysCtx = new Properties();
			sysCtx.putAll(Env.getCtx());
			Env.setContext(sysCtx, Env.AD_CLIENT_ID, 0);
			Env.setContext(sysCtx, Env.AD_ORG_ID, 0);

			MTable table = new MTable(sysCtx, 0, getTrxName());
			table.setTableName(tableName);
			table.setName(tableName);
			table.setEntityType("U");
			table.setAccessLevel(MTable.ACCESSLEVEL_SystemOnly);
			table.saveEx();

			MColumn colA = new MColumn(sysCtx, 0, getTrxName());
			colA.setAD_Table_ID(table.getAD_Table_ID());
			colA.setColumnName(colAName);
			colA.setName(colAName);
			colA.setEntityType("U");
			colA.setAD_Reference_ID(SystemIDs.REFERENCE_DATATYPE_STRING);
			colA.setFieldLength(40);
			colA.setIsSyncDatabase("Y");
			colA.saveEx();

			MColumn colB = new MColumn(sysCtx, 0, getTrxName());
			colB.setAD_Table_ID(table.getAD_Table_ID());
			colB.setColumnName(colBName);
			colB.setName(colBName);
			colB.setEntityType("U");
			colB.setAD_Reference_ID(SystemIDs.REFERENCE_DATATYPE_STRING);
			colB.setFieldLength(40);
			colB.setIsSyncDatabase("Y");
			colB.saveEx();

			DB.executeUpdateEx("CREATE TABLE " + tableName + " (" + colAName + " VARCHAR(40), " + colBName + " VARCHAR(40))", getTrxName());
			assertTrue(physicalColumnExists(tableName, colBName, getTrxName()), "Precondition: physical column must exist");

			String xmlSqlStmt = buildMetaCacheInvalidationXml(pkgSqlStmt, colA.getAD_Column_UU(), colB.getAD_Column_UU(),
					"SQLStatement", "ALTER TABLE " + tableName + " DROP COLUMN " + colBName);
			Path file1 = createPackageFile(xmlSqlStmt);
			packIn1 = newPackIn(file1, pkgSqlStmt);
			try (MockedStatic<MSysConfig> mocked = Mockito.mockStatic(MSysConfig.class, Mockito.CALLS_REAL_METHODS)) {
				stubNotifierSettings(mocked);
				String msg = packIn1.importXML(file1.toString(), Env.getCtx(), getTrxName());
				assertTrue(msg.startsWith("Processed="), msg);
			}
			assertTrue(physicalColumnExists(tableName, colBName, getTrxName()),
					"Column B must be recreated by IsSyncDatabase=Y after SQLStatement drops it");
			assertImportDetailSuccess(packIn1.getAD_Package_Imp_ID(), "SQLStatement", "SQLStatement");
			assertImportDetailSuccess(packIn1.getAD_Package_Imp_ID(), "dbColumn", colBName);

			String xmlSqlMand = buildMetaCacheInvalidationXml(pkgSqlMand, colA.getAD_Column_UU(), colB.getAD_Column_UU(),
					"SQLMandatory", "ALTER TABLE " + tableName + " DROP COLUMN " + colBName);
			Path file2 = createPackageFile(xmlSqlMand);
			packIn2 = newPackIn(file2, pkgSqlMand);
			try (MockedStatic<MSysConfig> mocked = Mockito.mockStatic(MSysConfig.class, Mockito.CALLS_REAL_METHODS)) {
				stubNotifierSettings(mocked);
				String msg = packIn2.importXML(file2.toString(), Env.getCtx(), getTrxName());
				assertTrue(msg.startsWith("Processed="), msg);
			}
			assertTrue(physicalColumnExists(tableName, colBName, getTrxName()),
					"Column B must be recreated by IsSyncDatabase=Y after SQLMandatory drops it");
			assertImportDetailSuccess(packIn2.getAD_Package_Imp_ID(), "SQLMandatory", "SQLMandatory");
			assertImportDetailSuccess(packIn2.getAD_Package_Imp_ID(), "dbColumn", colBName);

			// Verify column check helper detects a dropped column
			DB.executeUpdateEx("ALTER TABLE " + tableName + " DROP COLUMN " + colBName, getTrxName());
			assertFalse(physicalColumnExists(tableName, colBName, getTrxName()), "Column B must be absent after drop");
		} finally {
			rollback();
			if (packIn1 != null)
				cleanup(pkgSqlStmt, packIn1.getAD_Package_Imp_ID());
			if (packIn2 != null)
				cleanup(pkgSqlMand, packIn2.getAD_Package_Imp_ID());
			if (DB.isOracle()) {
				try {
					DB.executeUpdateEx("DELETE FROM AD_Column WHERE AD_Table_ID IN (SELECT AD_Table_ID FROM AD_Table WHERE TableName=?)", new Object[] {tableName}, null);
					DB.executeUpdateEx("DELETE FROM AD_Table WHERE TableName=?", new Object[] {tableName}, null);
					DB.executeUpdateEx("DELETE FROM AD_Sequence WHERE Name=?", new Object[] {tableName}, null);
					DB.executeUpdateEx("DROP TABLE " + tableName, null);
				} catch (Exception e) {
					e.printStackTrace();
				}
			}
		}
	}

	@Test
	public void testPendingColumnsSyncedWhenTableCreatedBeforeFlush() throws Exception {
		assertPendingColumnsSynced("ZZZ_PackInPendingTbl", "zzzTestPackInPendingTbl", false);
		assertPendingColumnsSynced("ZZZ_PackInPendingIdx", "zzzTestPackInPendingIdx", true);
	}

	private void assertPendingColumnsSynced(String tableName, String packageName, boolean withIndex) throws Exception {
		String idColName = tableName + "_ID";
		String extraColName = "ZZZ_ColExtra";
		String indexName = tableName + "_Idx";
		String tableUU = UUID.randomUUID().toString();
		String idColUU = UUID.randomUUID().toString();
		String extraColUU = UUID.randomUUID().toString();
		String indexUU = UUID.randomUUID().toString();
		String indexColUU = UUID.randomUUID().toString();

		Properties sysCtx = new Properties();
		sysCtx.putAll(Env.getCtx());
		Env.setContext(sysCtx, Env.AD_CLIENT_ID, 0);
		Env.setContext(sysCtx, Env.AD_ORG_ID, 0);

		StringBuilder xml = new StringBuilder();
		xml.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
				.append("<idempiere Name=\"").append(packageName).append("\" Version=\"1.0.0\" idempiereVersion=\"\" DataBaseVersion=\"\"")
				.append(" Description=\"Test pending column sync when physical table exists at flush\" Author=\"PackInTest\" AuthorEmail=\"test@example.com\"")
				.append(" CreatedDate=\"2026-04-13 15:51:18.0\" UpdatedDate=\"2026-04-29 14:51:32.596\" PackOutVersion=\"100\" UpdateDictionary=\"false\"")
				.append(" Client=\"0-SYSTEM-System\">\n")
				.append("  <AD_Table type=\"table\">\n")
				.append("    <EntityType>U</EntityType>\n")
				.append("    <AD_Table_UU>").append(tableUU).append("</AD_Table_UU>\n")
				.append("    <TableName>").append(tableName).append("</TableName>\n")
				.append("    <Name>").append(tableName).append("</Name>\n")
				.append("    <AccessLevel>4</AccessLevel>\n")
				.append("    <SQLStatement type=\"custom\">\n")
				.append("      <DBType>ALL</DBType>\n")
				.append("      <statement>CREATE TABLE ").append(tableName).append(" (").append(idColName).append(" NUMERIC(10) NOT NULL)</statement>\n")
				.append("    </SQLStatement>\n")
				.append("    <AD_Column type=\"table\">\n")
				.append("      <EntityType>U</EntityType>\n")
				.append("      <AD_Column_UU>").append(idColUU).append("</AD_Column_UU>\n")
				.append("      <AD_Table_ID reference=\"uuid\" reference-key=\"AD_Table\">").append(tableUU).append("</AD_Table_ID>\n")
				.append("      <ColumnName>").append(idColName).append("</ColumnName>\n")
				.append("      <Name>").append(idColName).append("</Name>\n")
				.append("      <AD_Reference_ID reference=\"id\" reference-key=\"AD_Reference\">").append(SystemIDs.REFERENCE_DATATYPE_INTEGER).append("</AD_Reference_ID>\n")
				.append("      <FieldLength>10</FieldLength>\n")
				.append("      <IsKey>Y</IsKey>\n")
				.append("      <IsMandatory>Y</IsMandatory>\n")
				.append("      <IsSyncDatabase>Y</IsSyncDatabase>\n")
				.append("    </AD_Column>\n")
				.append("    <AD_Column type=\"table\">\n")
				.append("      <EntityType>U</EntityType>\n")
				.append("      <AD_Column_UU>").append(extraColUU).append("</AD_Column_UU>\n")
				.append("      <AD_Table_ID reference=\"uuid\" reference-key=\"AD_Table\">").append(tableUU).append("</AD_Table_ID>\n")
				.append("      <ColumnName>").append(extraColName).append("</ColumnName>\n")
				.append("      <Name>").append(extraColName).append("</Name>\n")
				.append("      <AD_Reference_ID reference=\"id\" reference-key=\"AD_Reference\">").append(SystemIDs.REFERENCE_DATATYPE_STRING).append("</AD_Reference_ID>\n")
				.append("      <FieldLength>40</FieldLength>\n")
				.append("      <IsSyncDatabase>Y</IsSyncDatabase>\n")
				.append("    </AD_Column>\n");
		if (withIndex) {
			xml.append("    <AD_TableIndex type=\"table\">\n")
					.append("      <EntityType>U</EntityType>\n")
					.append("      <AD_TableIndex_UU>").append(indexUU).append("</AD_TableIndex_UU>\n")
					.append("      <AD_Table_ID reference=\"uuid\" reference-key=\"AD_Table\">").append(tableUU).append("</AD_Table_ID>\n")
					.append("      <Name>").append(indexName).append("</Name>\n")
					.append("      <IsUnique>N</IsUnique>\n")
					.append("      <IsCreateConstraint>N</IsCreateConstraint>\n")
					.append("      <AD_IndexColumn type=\"table\">\n")
					.append("        <EntityType>U</EntityType>\n")
					.append("        <AD_IndexColumn_UU>").append(indexColUU).append("</AD_IndexColumn_UU>\n")
					.append("        <AD_TableIndex_ID reference=\"uuid\" reference-key=\"AD_TableIndex\">").append(indexUU).append("</AD_TableIndex_ID>\n")
					.append("        <AD_Column_ID reference=\"uuid\" reference-key=\"AD_Column\">").append(extraColUU).append("</AD_Column_ID>\n")
					.append("        <SeqNo>10</SeqNo>\n")
					.append("      </AD_IndexColumn>\n")
					.append("    </AD_TableIndex>\n");
		}
		xml.append("  </AD_Table>\n")
				.append("</idempiere>\n");

		Path file = createPackageFile(xml.toString());
		PackIn packIn = newPackIn(file, packageName);
		try {
			try (MockedStatic<MSysConfig> mocked = Mockito.mockStatic(MSysConfig.class, Mockito.CALLS_REAL_METHODS)) {
				stubNotifierSettings(mocked);
				String msg = packIn.importXML(file.toString(), sysCtx, getTrxName());
				assertTrue(msg.startsWith("Processed="), msg);
			}
			assertTrue(physicalColumnExists(tableName, extraColName, getTrxName()),
					"Queued column must be added when physical table already exists at " + (withIndex ? "index" : "table") + " end");
			assertImportDetailSuccess(packIn.getAD_Package_Imp_ID(), "SQLStatement", "SQLStatement");
			assertImportDetailSuccess(packIn.getAD_Package_Imp_ID(), "dbColumn", extraColName);
			if (withIndex) {
				assertImportDetailSuccess(packIn.getAD_Package_Imp_ID(), "dbIndex", indexName);
			}
		} finally {
			rollback();
			cleanup(packageName, packIn.getAD_Package_Imp_ID());
			if (DB.isOracle()) {
				try {
					DB.executeUpdateEx("DELETE FROM AD_IndexColumn WHERE AD_TableIndex_ID IN (SELECT AD_TableIndex_ID FROM AD_TableIndex WHERE AD_Table_ID IN (SELECT AD_Table_ID FROM AD_Table WHERE TableName=?))", new Object[] {tableName}, null);
					DB.executeUpdateEx("DELETE FROM AD_TableIndex WHERE AD_Table_ID IN (SELECT AD_Table_ID FROM AD_Table WHERE TableName=?)", new Object[] {tableName}, null);
					DB.executeUpdateEx("DELETE FROM AD_Column WHERE AD_Table_ID IN (SELECT AD_Table_ID FROM AD_Table WHERE TableName=?)", new Object[] {tableName}, null);
					DB.executeUpdateEx("DELETE FROM AD_Element WHERE ColumnName IN (?, ?)", new Object[] {idColName, extraColName}, null);
					DB.executeUpdateEx("DELETE FROM AD_Table WHERE TableName=?", new Object[] {tableName}, null);
					DB.executeUpdateEx("DELETE FROM AD_Sequence WHERE Name=?", new Object[] {tableName}, null);
					DB.executeUpdateEx("DROP TABLE " + tableName, null);
				} catch (Exception e) {
					e.printStackTrace();
				}
			}
		}
	}

	@Test
	void testPendingSchemaFlushedBeforeNestedSQL() throws Exception {
		verifyPendingSchemaFlushedBeforeNestedSQL("SQLMandatory");
		verifyPendingSchemaFlushedBeforeNestedSQL("SQLStatement");
	}

	@Test
	void testOptOutColumnNotCreatedDuringBulkTableCreate() throws Exception {
		String suffix = String.valueOf(System.nanoTime() % 1_000_000_000L);
		String tableName = "ZZZ_PIPO_OPTOUT_" + suffix;
		String idColName = tableName + "_ID";
		String optedOutColName = "OptOutCol";
		String packageName = "zzzTestOptOutCol_" + suffix;

		String tableUU = UUID.randomUUID().toString();
		String idColUU = UUID.randomUUID().toString();
		String optedOutColUU = UUID.randomUUID().toString();

		Properties sysCtx = new Properties();
		sysCtx.putAll(Env.getCtx());
		Env.setContext(sysCtx, Env.AD_CLIENT_ID, 0);
		Env.setContext(sysCtx, Env.AD_ORG_ID, 0);

		String xml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
				+ "<idempiere Name=\"" + packageName + "\" Version=\"1.0.0\" idempiereVersion=\"\" DataBaseVersion=\"\""
				+ " Description=\"Test IsSyncDatabase=N opt-out during bulk create\" Author=\"PackInTest\" AuthorEmail=\"test@example.com\""
				+ " CreatedDate=\"2026-04-13 15:51:18.0\" UpdatedDate=\"2026-04-29 14:51:32.596\" PackOutVersion=\"100\" UpdateDictionary=\"false\""
				+ " Client=\"0-SYSTEM-System\" AD_Client_UU=\"00000000-0000-0000-0000-000000000000\">\n"
				+ "  <AD_Table type=\"table\">\n"
				+ "    <EntityType>U</EntityType>\n"
				+ "    <AD_Table_UU>" + tableUU + "</AD_Table_UU>\n"
				+ "    <TableName>" + tableName + "</TableName>\n"
				+ "    <Name>" + tableName + "</Name>\n"
				+ "    <AccessLevel>4</AccessLevel>\n"
				+ "    <AD_Column type=\"table\">\n"
				+ "      <EntityType>U</EntityType>\n"
				+ "      <AD_Column_UU>" + idColUU + "</AD_Column_UU>\n"
				+ "      <AD_Table_ID reference=\"uuid\" reference-key=\"AD_Table\">" + tableUU + "</AD_Table_ID>\n"
				+ "      <ColumnName>" + idColName + "</ColumnName>\n"
				+ "      <Name>" + idColName + "</Name>\n"
				+ "      <AD_Reference_ID reference=\"id\" reference-key=\"AD_Reference\">" + SystemIDs.REFERENCE_DATATYPE_INTEGER + "</AD_Reference_ID>\n"
				+ "      <FieldLength>10</FieldLength>\n"
				+ "      <IsKey>Y</IsKey>\n"
				+ "      <IsMandatory>Y</IsMandatory>\n"
				+ "      <IsSyncDatabase>Y</IsSyncDatabase>\n"
				+ "    </AD_Column>\n"
				+ "    <AD_Column type=\"table\">\n"
				+ "      <EntityType>U</EntityType>\n"
				+ "      <AD_Column_UU>" + optedOutColUU + "</AD_Column_UU>\n"
				+ "      <AD_Table_ID reference=\"uuid\" reference-key=\"AD_Table\">" + tableUU + "</AD_Table_ID>\n"
				+ "      <ColumnName>" + optedOutColName + "</ColumnName>\n"
				+ "      <Name>" + optedOutColName + "</Name>\n"
				+ "      <AD_Reference_ID reference=\"id\" reference-key=\"AD_Reference\">" + SystemIDs.REFERENCE_DATATYPE_STRING + "</AD_Reference_ID>\n"
				+ "      <FieldLength>40</FieldLength>\n"
				+ "      <IsSyncDatabase>N</IsSyncDatabase>\n"
				+ "    </AD_Column>\n"
				+ "  </AD_Table>\n"
				+ "</idempiere>\n";

		Path file = createPackageFile(xml);
		PackIn packIn = newPackIn(file, packageName);
		try {
			try (MockedStatic<MSysConfig> mocked = Mockito.mockStatic(MSysConfig.class, Mockito.CALLS_REAL_METHODS)) {
				stubNotifierSettings(mocked);
				String msg = packIn.importXML(file.toString(), sysCtx, getTrxName());
				assertTrue(msg.startsWith("Processed="), msg);
			}
			assertTrue(physicalColumnExists(tableName, idColName, getTrxName()),
					"Synchronized key column must exist in the physical table");
			assertFalse(physicalColumnExists(tableName, optedOutColName, getTrxName()),
					"Column with IsSyncDatabase=N must not be created during deferred bulk table creation");
		} finally {
			rollback();
			cleanup(packageName, packIn.getAD_Package_Imp_ID());
			if (DB.isOracle()) {
				try {
					DB.executeUpdateEx("DELETE FROM AD_Column WHERE AD_Table_ID IN (SELECT AD_Table_ID FROM AD_Table WHERE TableName=?)", new Object[] {tableName}, null);
					DB.executeUpdateEx("DELETE FROM AD_Element WHERE ColumnName IN (?, ?)", new Object[] {idColName, optedOutColName}, null);
					DB.executeUpdateEx("DELETE FROM AD_Table WHERE TableName=?", new Object[] {tableName}, null);
					DB.executeUpdateEx("DELETE FROM AD_Sequence WHERE Name=?", new Object[] {tableName}, null);
					DB.executeUpdateEx("DROP TABLE " + tableName, null);
				} catch (Exception e) {
					e.printStackTrace();
				}
			}
		}
	}

	private void verifyPendingSchemaFlushedBeforeNestedSQL(String sqlTag) throws Exception {
		String suffix = String.valueOf(System.nanoTime() % 1_000_000_000L);
		String tableName = "ZZZ_PIPO_SQLF_" + suffix;
		String idColName = tableName + "_ID";
		String col1Name = "ColBeforeSQL";
		String col2Name = "ColAfterSQL";
		String packageName = "zzzTestPendingSchemaBefore" + sqlTag + "_" + suffix;

		String tableUU = UUID.randomUUID().toString();
		String idColUU = UUID.randomUUID().toString();
		String col1UU = UUID.randomUUID().toString();
		String col2UU = UUID.randomUUID().toString();

		Properties sysCtx = new Properties();
		sysCtx.putAll(Env.getCtx());
		Env.setContext(sysCtx, Env.AD_CLIENT_ID, 0);
		Env.setContext(sysCtx, Env.AD_ORG_ID, 0);

		String xml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
				+ "<idempiere Name=\"" + packageName + "\" Version=\"1.0.0\" idempiereVersion=\"\" DataBaseVersion=\"\""
				+ " Description=\"Test schema flush before nested SQL\" Author=\"PackInTest\" AuthorEmail=\"test@example.com\""
				+ " CreatedDate=\"2026-04-13 15:51:18.0\" UpdatedDate=\"2026-04-29 14:51:32.596\" PackOutVersion=\"100\" UpdateDictionary=\"false\""
				+ " Client=\"0-SYSTEM-System\" AD_Client_UU=\"00000000-0000-0000-0000-000000000000\">\n"
				+ "  <AD_Table type=\"table\">\n"
				+ "    <EntityType>U</EntityType>\n"
				+ "    <AD_Table_UU>" + tableUU + "</AD_Table_UU>\n"
				+ "    <TableName>" + tableName + "</TableName>\n"
				+ "    <Name>" + tableName + "</Name>\n"
				+ "    <AccessLevel>4</AccessLevel>\n"
				+ "    <AD_Column type=\"table\">\n"
				+ "      <EntityType>U</EntityType>\n"
				+ "      <AD_Column_UU>" + idColUU + "</AD_Column_UU>\n"
				+ "      <AD_Table_ID reference=\"uuid\" reference-key=\"AD_Table\">" + tableUU + "</AD_Table_ID>\n"
				+ "      <ColumnName>" + idColName + "</ColumnName>\n"
				+ "      <Name>" + idColName + "</Name>\n"
				+ "      <AD_Reference_ID reference=\"id\" reference-key=\"AD_Reference\">" + SystemIDs.REFERENCE_DATATYPE_INTEGER + "</AD_Reference_ID>\n"
				+ "      <FieldLength>10</FieldLength>\n"
				+ "      <IsKey>Y</IsKey>\n"
				+ "      <IsMandatory>Y</IsMandatory>\n"
				+ "      <IsSyncDatabase>Y</IsSyncDatabase>\n"
				+ "    </AD_Column>\n"
				+ "    <AD_Column type=\"table\">\n"
				+ "      <EntityType>U</EntityType>\n"
				+ "      <AD_Column_UU>" + col1UU + "</AD_Column_UU>\n"
				+ "      <AD_Table_ID reference=\"uuid\" reference-key=\"AD_Table\">" + tableUU + "</AD_Table_ID>\n"
				+ "      <ColumnName>" + col1Name + "</ColumnName>\n"
				+ "      <Name>" + col1Name + "</Name>\n"
				+ "      <AD_Reference_ID reference=\"id\" reference-key=\"AD_Reference\">" + SystemIDs.REFERENCE_DATATYPE_STRING + "</AD_Reference_ID>\n"
				+ "      <FieldLength>40</FieldLength>\n"
				+ "      <IsSyncDatabase>Y</IsSyncDatabase>\n"
				+ "    </AD_Column>\n"
				+ "    <AD_Column type=\"table\">\n"
				+ "      <EntityType>U</EntityType>\n"
				+ "      <AD_Column_UU>" + col1UU + "</AD_Column_UU>\n"
				+ "      <IsSyncDatabase>Y</IsSyncDatabase>\n"
				+ "    </AD_Column>\n"
				+ "    <" + sqlTag + " type=\"custom\">\n"
				+ "      <DBType>ALL</DBType>\n"
				+ "      <statement>INSERT INTO " + tableName + " (" + idColName + ", " + col1Name + ") VALUES (1, 'ok')</statement>\n"
				+ "    </" + sqlTag + ">\n"
				+ "    <AD_Column type=\"table\">\n"
				+ "      <EntityType>U</EntityType>\n"
				+ "      <AD_Column_UU>" + col2UU + "</AD_Column_UU>\n"
				+ "      <AD_Table_ID reference=\"uuid\" reference-key=\"AD_Table\">" + tableUU + "</AD_Table_ID>\n"
				+ "      <ColumnName>" + col2Name + "</ColumnName>\n"
				+ "      <Name>" + col2Name + "</Name>\n"
				+ "      <AD_Reference_ID reference=\"id\" reference-key=\"AD_Reference\">" + SystemIDs.REFERENCE_DATATYPE_STRING + "</AD_Reference_ID>\n"
				+ "      <FieldLength>40</FieldLength>\n"
				+ "      <IsSyncDatabase>Y</IsSyncDatabase>\n"
				+ "    </AD_Column>\n"
				+ "  </AD_Table>\n"
				+ "</idempiere>\n";

		Path file = createPackageFile(xml);
		PackIn packIn = newPackIn(file, packageName);
		try {
			try (MockedStatic<MSysConfig> mocked = Mockito.mockStatic(MSysConfig.class, Mockito.CALLS_REAL_METHODS)) {
				stubNotifierSettings(mocked);
				String msg = packIn.importXML(file.toString(), sysCtx, getTrxName());
				assertTrue(msg.startsWith("Processed="), msg);
			}
			int insertedCount = DB.getSQLValueEx(getTrxName(), "SELECT COUNT(*) FROM " + tableName + " WHERE " + idColName + "=1 AND " + col1Name + "='ok'");
			assertEquals(1, insertedCount, sqlTag + " nested after synchronized columns must see the created physical table");
			assertTrue(physicalColumnExists(tableName, col2Name, getTrxName()),
					"Column after nested " + sqlTag + " must still be synced to the physical table");
			assertImportDetailSuccess(packIn.getAD_Package_Imp_ID(), sqlTag, sqlTag);
		} finally {
			rollback();
			cleanup(packageName, packIn.getAD_Package_Imp_ID());
			if (DB.isOracle()) {
				try {
					DB.executeUpdateEx("DELETE FROM AD_Column WHERE AD_Table_ID IN (SELECT AD_Table_ID FROM AD_Table WHERE TableName=?)", new Object[] {tableName}, null);
					DB.executeUpdateEx("DELETE FROM AD_Element WHERE ColumnName IN (?, ?, ?)", new Object[] {idColName, col1Name, col2Name}, null);
					DB.executeUpdateEx("DELETE FROM AD_Table WHERE TableName=?", new Object[] {tableName}, null);
					DB.executeUpdateEx("DELETE FROM AD_Sequence WHERE Name=?", new Object[] {tableName}, null);
					DB.executeUpdateEx("DROP TABLE " + tableName, null);
				} catch (Exception e) {
					e.printStackTrace();
				}
			}
		}
	}

	private String buildMetaCacheInvalidationXml(String packageName, String colAUU, String colBUU, String sqlTag, String sql) {
		return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
				+ "<idempiere Name=\"" + packageName + "\" Version=\"1.0.0\" idempiereVersion=\"\" DataBaseVersion=\"\""
				+ " Description=\"Test metadata cache invalidation after SQL\" Author=\"PackInTest\" AuthorEmail=\"test@example.com\""
				+ " CreatedDate=\"2026-04-13 15:51:18.0\" UpdatedDate=\"2026-04-29 14:51:32.596\" PackOutVersion=\"100\" UpdateDictionary=\"false\""
				+ " Client=\"11-GardenWorld-GardenWorld\" AD_Client_UU=\"3268b9a8-10d8-466d-96e5-aa01166408fa\">\n"
				+ "  <AD_Column type=\"table\">\n"
				+ "    <EntityType>U</EntityType>\n"
				+ "    <AD_Column_UU>" + colAUU + "</AD_Column_UU>\n"
				+ "    <IsSyncDatabase>Y</IsSyncDatabase>\n"
				+ "  </AD_Column>\n"
				+ "  <" + sqlTag + " type=\"custom\">\n"
				+ "    <DBType>ALL</DBType>\n"
				+ "    <statement>" + sql + "</statement>\n"
				+ "  </" + sqlTag + ">\n"
				+ "  <AD_Column type=\"table\">\n"
				+ "    <EntityType>U</EntityType>\n"
				+ "    <AD_Column_UU>" + colBUU + "</AD_Column_UU>\n"
				+ "    <IsSyncDatabase>Y</IsSyncDatabase>\n"
				+ "  </AD_Column>\n"
				+ "</idempiere>\n";
	}

	private void assertImportDetailSuccess(int adPackageImpId, String type, String name) {
		int count = DB.getSQLValueEx(getTrxName(),
				"SELECT COUNT(*) FROM AD_Package_Imp_Detail WHERE AD_Package_Imp_ID=? AND Type=? AND Name=? AND Success=?",
				adPackageImpId, type, name, MPackageImpDetail.ACTION_STATUS_SUCCESS);
		assertEquals(1, count, "Expected successful import detail for Type=" + type + ", Name=" + name);
	}

	private boolean physicalColumnExists(String tableName, String columnName, String trxName) throws SQLException {
		Trx trx = Trx.get(trxName, false);
		DatabaseMetaData md = trx.getConnection().getMetaData();
		String dbTableName = md.storesUpperCaseIdentifiers() ? tableName.toUpperCase(Locale.ROOT)
				: (md.storesLowerCaseIdentifiers() ? tableName.toLowerCase(Locale.ROOT) : tableName);
		ResultSet rs = null;
		try {
			rs = md.getColumns(DB.getDatabase().getCatalog(), DB.getDatabase().getSchema(), dbTableName, null);
			while (rs.next()) {
				if (dbTableName.equalsIgnoreCase(rs.getString("TABLE_NAME"))
						&& columnName.equalsIgnoreCase(rs.getString("COLUMN_NAME"))) {
					return true;
				}
			}
			return false;
		} finally {
			DB.close(rs);
		}
	}

	private void stubNotifierSettings(MockedStatic<MSysConfig> mocked) {
		mocked.when(() -> MSysConfig.getValue(MSysConfig.EMAIL_NOTIFY_2PACK, "", getAD_Client_ID())).thenReturn("");
		mocked.when(() -> MSysConfig.getValue(MSysConfig.EMAIL_NOTIFY_2PACK, "", 0)).thenReturn("");
		mocked.when(() -> MSysConfig.getBooleanValue(MSysConfig.ATTACH_NOTIFY_2PACK, false, getAD_Client_ID())).thenReturn(true);
	}

	private PackIn newPackIn(Path file, String packageName) {
		X_AD_Package_Imp_Proc proc = new X_AD_Package_Imp_Proc(Env.getCtx(), 0, null);
		proc.setName(packageName);
		proc.setAD_Package_Source_Type(X_AD_Package_Imp_Proc.AD_PACKAGE_SOURCE_TYPE_File);

		PackIn packIn = new PackIn();
		packIn.setAD_Package_Imp_Proc(proc);
		packIn.setPackageName(packageName);
		packIn.setPackageVersion("1.0.0");
		packIn.getNotifier().setFileName(file.getFileName().toString());
		return packIn;
	}

	private void assertImportFailed(PackIn packIn, String packageName) {
		int adPackageImpId = packIn.getAD_Package_Imp_ID();
		assertTrue(adPackageImpId > 0, "The import must have created an AD_Package_Imp record");

		MPackageImp packageImp = new MPackageImp(Env.getCtx(), adPackageImpId, null);
		assertEquals(MPackageImp.PACKAGE_STATUS_IMPORT_FAILED, packageImp.getPK_Status(),
				"PK_Status must be set to Import Failed on failure");

		int adPackageImpInstId = DB.getSQLValueEx(null, "SELECT AD_Package_Imp_Inst_ID FROM AD_Package_Imp_Inst WHERE Name=?", packageName);
		assertTrue(adPackageImpInstId > 0, "The import must have created an AD_Package_Imp_Inst record for " + packageName);
		String pkStatusInst = DB.getSQLValueStringEx(null, "SELECT PK_Status FROM AD_Package_Imp_Inst WHERE AD_Package_Imp_Inst_ID=?", adPackageImpInstId);
		assertEquals(MPackageImp.PACKAGE_STATUS_IMPORT_FAILED, pkStatusInst,
				"PK_Status must be set to Import Failed on failure for AD_Package_Imp_Inst");

		MAttachment attachment = MAttachment.get(Env.getCtx(), X_AD_Package_Imp.Table_ID, adPackageImpId);
		assertNotNull(attachment, "The log must be attached to the AD_Package_Imp record");
		MAttachmentEntry errorLog = findAttachmentEntry(attachment, "error_");
		assertNotNull(errorLog, "The attachment must contain an error_*.log entry on failure");
		String content = new String(errorLog.getData(), StandardCharsets.UTF_8);
		assertTrue(content.contains(MPackageImp.PACKAGE_STATUS_IMPORT_FAILED),
				"The log must contain the failed status:\n" + content);
		if ("zzzTestPackInUnresolved".equals(packageName)) {
			assertTrue(content.contains("Unresolved Elements:"),
					"The log must contain the Unresolved Elements section:\n" + content);
			assertTrue(content.contains("unresolved [AD_Workflow_ID]"),
					"The Unresolved Elements section must contain the full element dump:\n" + content);
			assertTrue(content.contains("Missing AD_Workflow record with AD_Workflow_UU=00000000-0000-0000-0000-00000000abcd"),
					"The Failed Objects section must contain the readable unresolved element:\n" + content);
			assertTrue(content.contains("referenced in AD_Process Name=zzzTestPackInUnresolved"),
					"The log must identify the element holding the unresolved reference:\n" + content);
		}
	}

	private MAttachmentEntry findAttachmentEntry(MAttachment attachment, String prefix) {
		for (MAttachmentEntry entry : attachment.getEntries()) {
			if (entry.getName().startsWith(prefix)) {
				return entry;
			}
		}
		return null;
	}

	private void cleanup(String packageName, int adPackageImpId) {
		// the AD_Package_Imp, AD_Package_Imp_Inst, AD_Package_Imp_Proc records and the
		// attachment are persisted out of transaction, clean them up the same way
		try {
			if (adPackageImpId > 0) {
				MAttachment attachment = MAttachment.get(Env.getCtx(), X_AD_Package_Imp.Table_ID, adPackageImpId);
				if (attachment != null)
					attachment.deleteEx(true);
				DB.executeUpdateEx("DELETE FROM AD_Package_Imp_Detail WHERE AD_Package_Imp_ID=?", new Object[] {adPackageImpId}, null);
				DB.executeUpdateEx("DELETE FROM AD_Package_Imp WHERE AD_Package_Imp_ID=?", new Object[] {adPackageImpId}, null);
				DB.executeUpdateEx("DELETE FROM AD_Message WHERE Value=?", new Object[] {packageName}, null);
			}
			DB.executeUpdateEx("DELETE FROM AD_Package_Imp_Inst WHERE Name=?", new Object[] {packageName}, null);
			DB.executeUpdateEx("DELETE FROM AD_Package_Imp_Proc WHERE Name=?", new Object[] {packageName}, null);
		} catch (Exception e) {
			// don't let the cleanup hide a test failure
			e.printStackTrace();
		}
	}

	private Path createPackageFile(String xml) throws IOException {
		Path file = Files.createTempFile("packin_test_", ".xml");
		Files.write(file, xml.getBytes(StandardCharsets.UTF_8));
		file.toFile().deleteOnExit();
		return file;
	}

}
