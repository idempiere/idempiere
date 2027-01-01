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
 * - hengsin                         								   *
 **********************************************************************/
package org.idempiere.test.model;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.fail;

import java.io.IOException;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import org.adempiere.base.IModelFactory;
import org.adempiere.base.IServiceReferenceHolder;
import org.adempiere.base.Service;
import org.adempiere.model.GenericPO;
import org.compiere.model.MTable;
import org.compiere.model.Query;
import org.compiere.util.Env;
import org.idempiere.test.AbstractTestCase;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.ClassMetadata;
import org.springframework.core.type.classreading.MetadataReader;
import org.springframework.core.type.classreading.MetadataReaderFactory;
import org.springframework.core.type.filter.TypeFilter;

/**
 * Check that every core table is mapped to its most specific model class.<br/>
 * Read only, so it does not need to be isolated. The model packages are scanned once
 * for all tables (instead of once per table), which keeps the test fast.
 */
public class ModelClassMappingTest extends AbstractTestCase {

	//copy from DefaultModelFactory
	/**	Packages for Model Classes	*/
	private static final String[]	s_packages = new String[] {
		"org.compiere.model", "org.compiere.wf",
		"org.compiere.print", "org.compiere.impexp",
		"org.compiere.report",
		"compiere.model",			//	globalqss allow compatibility with other plugins
		"adempiere.model",			//	Extensions
		"org.adempiere.model"
	};

	
	/**
	 * default constructor
	 */
	public ModelClassMappingTest() {
	}

	@Test
	public void testModelClassMappingForCoreTables() {
		Query query = new Query(Env.getCtx(), MTable.Table_Name, "IsView='N' AND EntityType IN ('D','EE01','EE02','EE04','EE05') "
				+ "AND TableName NOT Like 'I!_%' ESCAPE '!' AND TableName NOT Like 'T!_%' ESCAPE '!' AND TableName NOT Like 'W!_%' ESCAPE '!' "
				+ "AND TableName NOT Like '%!_Trl' ESCAPE '!'", getTrxName());
		List<IServiceReferenceHolder<IModelFactory>> references = Service.locator().list(IModelFactory.class).getServiceReferences();
		List<MTable> tables = query.setOnlyActiveRecords(true).setOrderBy("TableName").list();
		//table name -> X_ class, for the tables mapped to a generated X_ class
		Map<String, Class<?>> xClassByTable = new LinkedHashMap<>();
		for(MTable table : tables) {
			if (table.getTableName().endsWith("_Trl"))
				continue;
			Class<?> clazz = null;
			for(IServiceReferenceHolder<IModelFactory> reference : references) {
				IModelFactory service = reference.getService();
				if (service != null) {
					clazz = service.getClass(table.getTableName());
					if (clazz != null) {
						break;
					}
				}
			}
			assertNotNull(clazz, "No model class found for TableName="+table.getTableName());
			assertNotEquals(clazz.getSimpleName(), GenericPO.class.getSimpleName(), "GenericPO class is use for TableName="+table.getTableName());
			
			if (clazz.getSimpleName().startsWith("X_"))
				xClassByTable.put(table.getTableName(), clazz);
			
			//uncomment to see all mappings at console
			//System.out.println(table.getTableName()+"="+clazz.getName());
		}

		if (xClassByTable.isEmpty())
			return;

		//X_ class name -> concrete classes (in s_packages) that extend it
		Set<String> xClassNames = new TreeSet<>();
		xClassByTable.values().forEach(c -> xClassNames.add(c.getName()));
		Map<String, Set<String>> subClassesByXClass = new HashMap<>();
		TypeFilter collector = new TypeFilter() {
			@Override
			public boolean match(MetadataReader reader, MetadataReaderFactory factory) throws IOException {
				ClassMetadata metadata = reader.getClassMetadata();
				//same rule as ClassPathScanningCandidateComponentProvider.isCandidateComponent(AnnotatedBeanDefinition)
				if (!metadata.isIndependent() || !metadata.isConcrete())
					return false;
				String superName = metadata.getSuperClassName();
				while (superName != null && !superName.equals(Object.class.getName())) {
					if (xClassNames.contains(superName))
						subClassesByXClass.computeIfAbsent(superName, k -> new TreeSet<>()).add(metadata.getClassName());
					try {
						superName = factory.getMetadataReader(superName).getClassMetadata().getSuperClassName();
					} catch (IOException e) {
						break;
					}
				}
				//collect only, the candidate set itself is not used
				return false;
			}
		};
		ClassPathScanningCandidateComponentProvider provider = new ClassPathScanningCandidateComponentProvider(false);
		provider.addIncludeFilter(collector);
		for(String p : s_packages) {
			provider.findCandidateComponents(p);
		}

		for(Map.Entry<String, Class<?>> entry : xClassByTable.entrySet()) {
			Set<String> subClasses = subClassesByXClass.get(entry.getValue().getName());
			if (subClasses != null && !subClasses.isEmpty())
				fail("Using " + entry.getValue().getName() + " for table " + entry.getKey() + " instead of " + subClasses.iterator().next());
		}
	}
}
