package com.adventnet.db.persistence.metadata.util.test;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.util.TemplateMetaHandler;
import com.adventnet.ds.query.AlterTableQuery;
import com.adventnet.persistence.template.TemplateUtil;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

public class TemplateMetaHandlerTest implements TemplateMetaHandler {
   private static final Logger LOGGER = Logger.getLogger(TemplateMetaHandlerTest.class.getName());
   private static RelationalAPI relapi = RelationalAPI.getInstance();
   private static Set<String> templateTables = new HashSet<>(Arrays.asList("Documents", "Sheets", "Charts", "Tags", "DocumentTags"));

   @Override
   public String getTemplateName(String templateInstanceName) {
      String[] parts = templateInstanceName.split("_");
      if (parts.length != 2) {
         return null;
      } else {
         return templateTables.contains(parts[0]) ? parts[0] : null;
      }
   }

   @Override
   public boolean isTemplate(String tableName) {
      return templateTables.contains(tableName);
   }

   @Override
   public void addTemplate(String moduleName, TableDefinition template_td) throws MetaDataException {
      String templateName = template_td.getTableName();
      LOGGER.log(Level.INFO, "addTemplate: {0}, {1}", new Object[]{moduleName, templateName});
   }

   @Override
   public void alterTemplate(AlterTableQuery template_aq) throws MetaDataException {
      LOGGER.log(Level.INFO, "alterTemplate: {0}", template_aq.getTableName());
      this.assertTemplateName(template_aq.getTableName());

      for (String instance : Collections.emptySet()) {
         try {
            AlterTableQuery aq = TemplateUtil.createAlterQueryForTemplateInst(template_aq, instance);
            relapi.alterTable(aq);
            LOGGER.log(Level.INFO, "__altered : {0}", aq.getTableName());
         } catch (Exception var6) {
            throw new MetaDataException("", var6);
         }
      }
   }

   @Override
   public void removeTemplate(String templateTableName) throws MetaDataException {
      LOGGER.log(Level.INFO, "removeTemplate: {0}", templateTableName);
      this.assertTemplateName(templateTableName);

      for (String instance : Collections.emptySet()) {
         try {
            String tableName = TemplateUtil.getTableName(templateTableName, instance);
            relapi.dropTable(tableName, false, null);
            LOGGER.log(Level.INFO, "__dropped : {0}", tableName);
         } catch (SQLException var6) {
            throw new MetaDataException("", var6);
         }
      }
   }

   @Override
   public void addTemplateInstance(String templateName, String instanceId) throws MetaDataException {
      LOGGER.log(Level.INFO, "addTemplateInstance: {0}, {1}", new Object[]{templateName, instanceId});
      this.assertTemplateName(templateName);
   }

   @Override
   public boolean removeTemplateInstance(String templateName, String instanceId) throws MetaDataException {
      LOGGER.log(Level.INFO, "removeTemplateInstance: {0}, {1}", new Object[]{templateName, instanceId});
      this.assertTemplateName(templateName);
      return true;
   }

   private void assertTemplateName(String templateName) throws MetaDataException {
      if (!templateTables.contains(templateName)) {
         throw new MetaDataException("No Such Template-Table [" + templateName + "]");
      }
   }

   @Override
   public String toString() {
      return templateTables.toString();
   }

   @Override
   public List<String> getTemplateTableInstances(String templateTableName) throws MetaDataException {
      LOGGER.log(Level.INFO, "getTemplateTableInstances called for template table : " + templateTableName);
      List lt = new ArrayList();
      lt.add("dummy");
      lt.add("Implementation");
      return lt;
   }

   @Override
   public List<String> getTemplateInstancesForBackUp(String templateName) {
      return null;
   }

   @Override
   public List<String> getTemplateInstancesForReInitialize(String templateName) {
      return null;
   }
}
