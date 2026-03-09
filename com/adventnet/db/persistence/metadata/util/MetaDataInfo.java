package com.adventnet.db.persistence.metadata.util;

import com.adventnet.db.persistence.metadata.DataDictionary;
import com.adventnet.db.persistence.metadata.ForeignKeyDefinition;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.ds.query.AlterTableQuery;
import com.adventnet.persistence.DataAccessException;
import java.io.IOException;
import java.net.URL;
import java.util.Enumeration;
import java.util.List;
import java.util.Set;

public interface MetaDataInfo {
   Set getAllModuleNames();

   void addDataDictionaryConfiguration(DataDictionary var1) throws MetaDataException;

   void addTableDefinition(String var1, TableDefinition var2) throws MetaDataException;

   void alterTableDefinition(AlterTableQuery var1) throws MetaDataException;

   Enumeration getAllTableDefinitions() throws MetaDataException;

   List<TableDefinition> getTableDefinitions() throws MetaDataException;

   List<String> getTableNamesInDefinedOrder() throws MetaDataException;

   TableDefinition getTableDefinitionByName(String var1) throws MetaDataException;

   ForeignKeyDefinition getForeignKeyDefinitionByName(String var1) throws MetaDataException;

   DataDictionary getDataDictionary(String var1) throws MetaDataException;

   List<TableDefinition> getAllRelatedTableDefinitions(String var1) throws MetaDataException;

   List getForeignKeys(String var1, String var2) throws MetaDataException;

   String getDefinedTableName(String var1) throws MetaDataException;

   String getDefinedTableNameByDisplayName(String var1) throws MetaDataException;

   String getDefinedColumnName(String var1, String var2) throws MetaDataException;

   String getModuleNameOfTable(String var1) throws MetaDataException;

   void removeDataDictionaryConfiguration(String var1) throws MetaDataException;

   boolean removeTableDefinition(String var1) throws MetaDataException;

   List getReferringForeignKeyDefinitions(String var1) throws MetaDataException;

   List getReferringForeignKeyDefinitions(String var1, String var2) throws MetaDataException;

   List<String> getReferringTableNames(String var1);

   void dump() throws MetaDataException;

   DataDictionary loadDataDictionary(URL var1) throws MetaDataException;

   DataDictionary loadDataDictionary(URL var1, boolean var2) throws MetaDataException;

   DataDictionary loadDataDictionary(URL var1, boolean var2, String var3) throws MetaDataException;

   void validateTableDefinition(TableDefinition var1) throws MetaDataException;

   String[] getAllDataDictionarNames() throws MetaDataException;

   void setLoaded(boolean var1);

   boolean isLoaded();

   void addTemplateInstance(String var1, String var2) throws MetaDataException;

   boolean removeTemplateInstance(String var1, String var2) throws MetaDataException;

   List<TemplateMetaHandler> getTemplateHandlers();

   TemplateMetaHandler getTemplateHandler(String var1) throws MetaDataException;

   void validateAlterTableQuery(AlterTableQuery var1) throws MetaDataException;

   void clearConstrainsMap();

   String getAttribute(String var1, String var2, String var3) throws MetaDataException;

   String getAttribute(String var1, String var2) throws MetaDataException;

   String getAttribute(String var1) throws MetaDataException;

   boolean isAttributePresentFor(String var1) throws MetaDataException;

   void loadCustomAttributes(List<URL> var1, boolean var2, boolean var3) throws Exception;

   boolean setAttribute(String var1, String var2, String var3, String var4) throws MetaDataException, IOException, DataAccessException;

   boolean setAttribute(String var1, String var2, String var3) throws MetaDataException, IOException, DataAccessException;

   boolean removeAttribute(String var1, String var2, String var3) throws IOException, DataAccessException, MetaDataException;

   boolean removeAttribute(String var1, String var2) throws IOException, DataAccessException, MetaDataException;

   void loadDynamicCustomDDAttributes() throws IOException, DataAccessException, MetaDataException;

   void removeCustomAttributeConfigurations();
}
