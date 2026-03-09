package com.adventnet.db.persistence.metadata;

import com.adventnet.db.persistence.metadata.util.TemplateMetaHandler;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.logging.Logger;

public class DataDictionary implements Serializable {
   private static final long serialVersionUID = -3061882583755673631L;
   private ArrayList<TableDefinition> tableDefinitions = null;
   private HashMap<String, TableDefinition> tableDefMap = null;
   private boolean isValidated = false;
   private TemplateMetaHandler templateMetaHandler = null;
   private String dcType = null;
   private static Logger out = Logger.getLogger(DataDictionary.class.getName());
   private String name = null;
   private String description = null;
   String url = null;
   private String templateMetaHandlerClassName = null;

   public DataDictionary(String name) {
      this.name = name;
      this.tableDefinitions = new ArrayList<>(10);
      this.tableDefMap = new LinkedHashMap<>();
   }

   public DataDictionary(String name, boolean needToValidate) {
      this(name);
      this.isValidated = !needToValidate;
   }

   public DataDictionary(String name, String url) {
      this(name);
      this.url = url;
   }

   public DataDictionary(String name, String url, String templateMetaHandler) {
      this(name, url);
      this.templateMetaHandlerClassName = templateMetaHandler;
   }

   public DataDictionary(String name, String url, String templateMetaHandler, String dcType) {
      this(name, url);
      this.templateMetaHandlerClassName = templateMetaHandler;
      this.templateMetaHandler = initTemplateMetaHandler(templateMetaHandler);
      this.dcType = dcType;
   }

   public TemplateMetaHandler getTemplateMetaHandler() {
      return this.templateMetaHandler;
   }

   public String getTemplateMetaHandlerClassName() {
      return this.templateMetaHandlerClassName;
   }

   public static TemplateMetaHandler initTemplateMetaHandler(String templateMetaHandler) {
      TemplateMetaHandler tmh = null;

      try {
         if (templateMetaHandler != null) {
            tmh = (TemplateMetaHandler)Class.forName(templateMetaHandler).newInstance();
         }

         return tmh;
      } catch (Exception var3) {
         throw new RuntimeException(var3);
      }
   }

   public void setTemplateMetaHandler(String templateMetaHandler) {
      if (this.templateMetaHandler != null) {
         out.warning("Old Template_Meta_Handler instance is deleted and new instance is being created");
      }

      this.templateMetaHandler = initTemplateMetaHandler(templateMetaHandler);
   }

   public String getName() {
      return this.name;
   }

   public String getURL() {
      return this.url;
   }

   public String getDescription() {
      return this.description;
   }

   public boolean isValidated() {
      return this.isValidated;
   }

   public void setDescription(String description) {
      this.description = description;
   }

   public List<TableDefinition> getTableDefinitions() {
      return this.tableDefinitions;
   }

   public void addTableDefinition(TableDefinition td) {
      String tableName = td.getTableName();
      this.tableDefinitions.add(td);
      this.tableDefMap.put(tableName, td);
   }

   public void removeTableDefinition(String tableName) {
      TableDefinition td = this.tableDefMap.remove(tableName);
      this.tableDefinitions.remove(td);
   }

   public TableDefinition getTableDefinitionByName(String name) {
      return this.tableDefMap.get(name);
   }

   public ForeignKeyDefinition getForeignKeyDefinitionByName(String fkName) {
      ForeignKeyDefinition fd = null;
      int size = this.tableDefinitions.size();

      for (int i = 0; i < size; i++) {
         TableDefinition td = this.tableDefinitions.get(i);
         fd = td.getForeignKeyDefinitionByName(fkName);
         if (fd != null) {
            return fd;
         }
      }

      return fd;
   }

   public void renameTable(String oldTableName, String newTableName) {
      TableDefinition td = this.tableDefMap.remove(oldTableName);
      this.tableDefinitions.remove(td);
      td.renameTableName(newTableName);
      this.tableDefinitions.add(td);
      this.tableDefMap.put(newTableName, td);
   }

   public void setDynamicColumnType(String dcType) {
      this.dcType = dcType;
   }

   public String getDynamicColumnType() {
      return this.dcType;
   }
}
