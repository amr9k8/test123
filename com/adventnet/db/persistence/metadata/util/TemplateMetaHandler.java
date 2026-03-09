package com.adventnet.db.persistence.metadata.util;

import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.ds.query.AlterTableQuery;
import com.adventnet.persistence.PersistenceInitializer;
import java.util.List;
import java.util.logging.Logger;

public interface TemplateMetaHandler {
   Logger LOGGER = Logger.getLogger(TemplateMetaHandler.class.getName());

   String getTemplateName(String var1);

   @Deprecated
   boolean isTemplate(String var1);

   void addTemplate(String var1, TableDefinition var2) throws MetaDataException;

   void removeTemplate(String var1) throws MetaDataException;

   void alterTemplate(AlterTableQuery var1) throws MetaDataException;

   void addTemplateInstance(String var1, String var2) throws MetaDataException;

   boolean removeTemplateInstance(String var1, String var2) throws MetaDataException;

   List<String> getTemplateTableInstances(String var1) throws MetaDataException;

   default List<String> getTemplateInstancesForBackUp(String templateName) {
      if (PersistenceInitializer.onSAS()) {
         LOGGER.info("This method need not be implemented for Cloud products.");
      } else {
         LOGGER.info("This method needs to have a definitoin in the implementation.");
      }

      return null;
   }

   default List<String> getTemplateInstancesForReInitialize(String templateName) {
      if (PersistenceInitializer.onSAS()) {
         LOGGER.info("This method need not be implemented for Cloud products.");
      } else {
         LOGGER.info("This method needs to have a definitoin in the implementation.");
      }

      return null;
   }
}
