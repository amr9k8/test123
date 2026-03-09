package com.adventnet.db.persistence.metadata.parser;

import com.adventnet.db.persistence.metadata.AllowedValues;
import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.DataDictionary;
import com.adventnet.db.persistence.metadata.DataTypeDefinition;
import com.adventnet.db.persistence.metadata.DataTypeManager;
import com.adventnet.db.persistence.metadata.ForeignKeyColumnDefinition;
import com.adventnet.db.persistence.metadata.ForeignKeyDefinition;
import com.adventnet.db.persistence.metadata.IndexColumnDefinition;
import com.adventnet.db.persistence.metadata.IndexDefinition;
import com.adventnet.db.persistence.metadata.MetaDataEntityResolver;
import com.adventnet.db.persistence.metadata.MetaDataErrorHandler;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.PrimaryKeyDefinition;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.UniqueKeyDefinition;
import com.adventnet.db.persistence.metadata.UniqueValueGeneration;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.util.QueryUtil;
import com.adventnet.iam.security.SecurityUtil;
import com.adventnet.mfw.ConsoleOut;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.util.DCManager;
import com.adventnet.persistence.xml.Xml2DoConverter;
import com.zoho.conf.Configuration;
import com.zoho.mickey.api.DataTypeUtil;
import java.io.File;
import java.io.InputStream;
import java.net.URL;
import java.net.URLDecoder;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.xml.parsers.DocumentBuilder;
import org.w3c.dom.Attr;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;

public class DataDictionaryParser {
   private static final Logger LOGGER = Logger.getLogger(DataDictionaryParser.class.getName());
   private static boolean onSAS = false;
   private static List nonUVGTables = null;
   Document document;
   private String url = null;
   DataDictionary dd = null;
   private DDErrorInfo errorInfo;
   private boolean collectValidationInfoForDDEditor = false;
   private boolean skipDDFileValidation = false;
   private boolean checkBidirectional = false;
   public static final String COLUMN_SEARCH_PATTERN = "^.*<column\\s*name\\s*=\\s*\"";
   public static final String INDEX_SEARCH_PATTERN = "^.*<index\\s*name\\s*=\\s*\"";
   public static final String PK_SEARCH_PATTERN = "^.*<primary-key\\s*name\\s*=\\s*\"";
   public static final String UK_SEARCH_PATTERN = "^.*<unique-key\\s*name\\s*=\\s*\"";
   public static final String FK_CONSTRAINT_SEARCH_PATTERN = "^.*<fk-constraints>";
   public static final String TABLE_NAME_PATTERN = "^.*<table\\s*?(name\\s*=\\s*\"";
   public static final String TABLE_DISPLAY_NAME_PATTERN = "display-name\\s*=\\s*\"";
   public static final String TABLE_SYSTEM_PATTERN = "system\\s*=\\s*\"";
   public static final String TABLE_CREATE_TABLE_PATTERN = "createtable\\s*=\\s*\"";
   public static final String TABLE_TEMPLATE_PATTERN = "template\\s*=\\s*\"";
   public static final String TABLE_TEMPLATE_INSTANCE_PATTERN = "template-instance-pattern\\s*=\\s*\"";
   public static final String TABLE_DYNAMIC_COLUMN_PATTERN = "dirty-write-check-columns\\s*=\\s*\"";
   public static final String TABLE_DCTYPE_PATTERN = "dc-type\\s*=\\s*\"";
   public static final String FK_NAME_PATTERN = "^.*<foreign-key\\s*?(name\\s*=\\s*\"";
   public static final String FK_REF_TABLE_PATTERN = "reference-table-name\\s*=\\s*\"";
   public static final String FK_BIDIR_PATTERN = "isbidirectional\\s*=\\s*\"";
   private Map<String, ValidationsCodeStore> errorCodeVsValidationCodeStoreConstant = new HashMap<>();
   private boolean developmentMode = Configuration.getString("development.mode", "false").equalsIgnoreCase("true");

   public DataDictionaryParser(Document document) {
      this.document = document;
   }

   public DataDictionaryParser(Document document, String url) {
      this(document, url, false);
   }

   public DataDictionaryParser(Document document, String url, boolean collectValidationInfoForDDEditor) {
      this.document = document;
      this.url = url;
      this.collectValidationInfoForDDEditor = collectValidationInfoForDDEditor;
      this.errorInfo = new DDErrorInfo();
   }

   private DataDictionaryParser(Document document, String url, boolean collectValidationInfoForDDEditor, boolean skipDDFileValidation) {
      this(document, url, collectValidationInfoForDDEditor);
      this.skipDDFileValidation = skipDDFileValidation;
   }

   private DataDictionaryParser(Document document, boolean collectValidationInfoForDDEditor) throws MetaDataException {
      this.document = document;
      this.collectValidationInfoForDDEditor = collectValidationInfoForDDEditor;
      this.errorInfo = new DDErrorInfo();
   }

   public static void setValueForOnSAS(boolean checkBasedOnSAS) {
      onSAS = checkBasedOnSAS;
   }

   public static void setTablesWithoutUVGColsInPK(List tableNameList) {
      nonUVGTables = tableNameList;
   }

   public static boolean canBeIgnored(String tableName) {
      return onSAS ? nonUVGTables.contains(tableName) : true;
   }

   void removeUniquePK(TableDefinition tabDef) throws MetaDataException {
      PrimaryKeyDefinition pkDef = tabDef.getPrimaryKey();
      List<String> pkColList = pkDef.getColumnList();
      List<UniqueKeyDefinition> uniquKeys = tabDef.getUniqueKeys();
      List<String> duplicateUKNames = new ArrayList<>();
      if (uniquKeys != null) {
         label56:
         for (int index = 0; index < uniquKeys.size(); index++) {
            UniqueKeyDefinition unq = uniquKeys.get(index);
            List<String> ukColumns = unq.getColumns();
            if (ukColumns != null && ukColumns.size() == pkColList.size()) {
               Iterator<String> iterator = pkColList.iterator();

               while (iterator.hasNext()) {
                  if (!ukColumns.contains(iterator.next())) {
                     continue label56;
                  }
               }

               String warningMsg = "A column cannot have a unique constraint as true, if it alone participates in the PKDefinition of that tableDefinition. TableName :: ["
                  + pkDef.getTableName()
                  + "], columnNames :: ["
                  + ukColumns
                  + "]";
               if (this.collectValidationInfoForDDEditor) {
                  boolean isUnique = false;
                  ColumnDefinition cd = null;
                  if (ukColumns.size() == 1) {
                     cd = tabDef.getColumnDefinitionByName(ukColumns.get(0));
                     if (cd != null) {
                        isUnique = cd.isUnique();
                     }
                  }

                  if (isUnique) {
                     this.errorInfo
                        .addWarning(
                           warningMsg,
                           tabDef,
                           this.getColumnPattern(cd.getColumnName()),
                           cd.getColumnName(),
                           ValidationsCodeStore.UNIQUE_TAG_IN_COLUMN_USE_UK,
                           "Remove the Unique true tag from the column as it participates in Primary key"
                        );
                  } else {
                     this.errorInfo
                        .addWarning(
                           warningMsg,
                           tabDef,
                           this.getUKPattern(unq.getName()),
                           unq.getName(),
                           ValidationsCodeStore.UNIQUE_TAG_IN_PKCOLUMN,
                           "Remove the Unique key as its columns participate in Primary key."
                        );
                  }
               } else {
                  this.warning(warningMsg);
               }

               duplicateUKNames.add(unq.getName());
            }
         }
      }

      if (!duplicateUKNames.isEmpty()) {
         for (String ukName : duplicateUKNames) {
            LOGGER.info("Removing Primary-key duplicating UK " + ukName + " from TableDefinition.");
            tabDef.removeUniqueKey(ukName);
         }
      }
   }

   public void parseDocument() throws MetaDataException {
      this.parseDocument(null);
   }

   public void parseDocument(DataDictionary newDD) throws MetaDataException {
      Element element = this.document.getDocumentElement();
      if (element != null && element.getTagName().equals("data-dictionary")) {
         this.dd = newDD;
         this.getDataDictionary(element);
      }
   }

   public DataDictionary getDataDictionary() {
      return this.dd;
   }

   DataDictionary getDataDictionary(Element element) throws MetaDataException {
      NamedNodeMap attrs = element.getAttributes();
      String name = null;
      String templateMetaHandler = null;
      String dcType = null;

      for (int i = 0; i < attrs.getLength(); i++) {
         Attr attr = (Attr)attrs.item(i);
         if (attr.getName().equals("name")) {
            name = attr.getValue();
         } else if (attr.getName().equals("template-meta-handler")) {
            if (this.dd != null && this.dd.getTemplateMetaHandler() != null) {
               this.handleValidation(ValidationsCodeStore.ALREADY_TEMPLATEHANDLER_DEFINED_FOR_MODULE, new Object[]{this.dd.getName()});
            }

            templateMetaHandler = attr.getValue();
         } else if (attr.getName().equals("dc-type")) {
            dcType = attr.getValue();
            if (this.dd != null && this.dd.getDynamicColumnType() != null && !this.dd.getDynamicColumnType().equals(dcType)) {
               this.handleValidation(ValidationsCodeStore.ALREADY_DCTYPE_DEFINED_FOR_MODULE, new Object[]{this.dd.getName()});
            }
         }
      }

      if (this.dd != null && !this.skipDDFileValidation) {
         this.validateDataDictionary(this.dd);
      }

      if (this.dd == null) {
         this.dd = new DataDictionary(name, this.url, templateMetaHandler, dcType);
      }

      if (this.url != null) {
         LOGGER.info("Parsing the File :: " + this.url);
      }

      NodeList nodes = element.getChildNodes();
      int length = nodes.getLength();
      int ix = 0;

      while (ix < length) {
         Node node = nodes.item(ix);
         switch (node.getNodeType()) {
            case 1:
               Element nodeElement = (Element)node;
               String tagName = nodeElement.getTagName();
               if (tagName.equals("description")) {
                  String description = ParserUtil.getTextNodeVal(nodeElement);
                  this.dd.setDescription(description);
               } else if (tagName.equals("table")) {
                  TableDefinition td = this.getTableDefinition(nodeElement);
                  if (!this.skipDDFileValidation) {
                     this.validateTableDefinition(td);
                  }

                  this.removeUniquePK(td);
                  this.dd.addTableDefinition(td);
                  td.setModuleName(this.dd.getName());
               }
            case 4:
            case 7:
            default:
               ix++;
         }
      }

      return this.dd;
   }

   private void handleValidation(ValidationsCodeStore validationsCode, Object[] validationMessageArguments, Object... tableAndConstraintDefinitions) throws MetaDataException {
      this.handleValidation(
         MessageFormat.format(validationsCode.getMessage(), validationMessageArguments),
         MessageFormat.format(validationsCode.getSolution(), validationMessageArguments),
         validationsCode,
         tableAndConstraintDefinitions
      );
   }

   private void handleValidation(String validationMessage, String errorCode, Object... tableAndConstraint) throws MetaDataException {
      String errorCodeInValidationMessage = validationMessage.split(":")[0];
      errorCode = errorCode != null ? errorCode : errorCodeInValidationMessage;
      ValidationsCodeStore valCode = this.getValidationCodeStoreConstant(errorCode);
      if (valCode != null) {
         this.handleValidation(
            this.collectValidationInfoForDDEditor && errorCodeInValidationMessage != null
               ? validationMessage.substring(validationMessage.indexOf(":") + 1, validationMessage.length())
               : validationMessage,
            valCode.getSolution(),
            valCode,
            tableAndConstraint
         );
      }
   }

   private void handleValidation(String validationMessage, String solution, ValidationsCodeStore validationsCode, Object... tableAndConstraintDefinitions) throws MetaDataException {
      if (this.collectValidationInfoForDDEditor) {
         if (tableAndConstraintDefinitions != null && tableAndConstraintDefinitions.length != 0) {
            TableDefinition td = (TableDefinition)tableAndConstraintDefinitions[0];
            Object constraints = tableAndConstraintDefinitions.length == 1 ? null : tableAndConstraintDefinitions[1];
            String pattern = "";
            String constraintName = "";
            if (constraints != null) {
               if (constraints instanceof ColumnDefinition) {
                  ColumnDefinition cd = (ColumnDefinition)constraints;
                  pattern = this.getColumnPattern(cd.getColumnName());
                  constraintName = cd.getColumnName();
               } else if (constraints instanceof PrimaryKeyDefinition) {
                  PrimaryKeyDefinition pkd = (PrimaryKeyDefinition)constraints;
                  pattern = this.getPKPattern(pkd.getName());
                  constraintName = pkd.getName();
               } else if (constraints instanceof ForeignKeyDefinition) {
                  ForeignKeyDefinition fkd = (ForeignKeyDefinition)constraints;
                  pattern = this.getFKPattern(fkd);
                  constraintName = fkd.getName();
               } else if (constraints instanceof UniqueKeyDefinition) {
                  UniqueKeyDefinition ukd = (UniqueKeyDefinition)constraints;
                  pattern = this.getUKPattern(ukd.getName());
                  constraintName = ukd.getName();
               } else if (constraints instanceof IndexDefinition) {
                  IndexDefinition id = (IndexDefinition)constraints;
                  pattern = this.getIDXPattern(id.getName());
                  constraintName = id.getName();
               }
            } else if (td != null) {
               pattern = this.getTablePattern(td);
            }

            if (validationsCode.getValidationTypeForDDEditor().equalsIgnoreCase("Exception")) {
               this.errorInfo.addException(validationMessage, td, pattern, solution);
            } else if (validationsCode.getValidationTypeForDDEditor().equalsIgnoreCase("Warning")) {
               this.errorInfo.addWarning(validationMessage, td, pattern, constraintName, validationsCode, solution);
            }
         }
      } else {
         if (validationsCode.getValidationTypeForStartup().equalsIgnoreCase("MetaDataException")) {
            throw new MetaDataException(validationMessage);
         }

         if (validationsCode.getValidationTypeForStartup().equalsIgnoreCase("IllegalArgumentException")) {
            throw new IllegalArgumentException(validationMessage);
         }

         if (validationsCode.getValidationTypeForStartup().equalsIgnoreCase("logWarning")) {
            this.warning(validationMessage);
         }
      }
   }

   private ValidationsCodeStore getValidationCodeStoreConstant(String errorCode) {
      if (this.errorCodeVsValidationCodeStoreConstant.isEmpty()) {
         for (ValidationsCodeStore valCode : ValidationsCodeStore.values()) {
            this.errorCodeVsValidationCodeStoreConstant.put(valCode.getValidationCode(), valCode);
         }
      }

      return this.errorCodeVsValidationCodeStoreConstant.get(errorCode);
   }

   TableDefinition getTableDefinition(Element element) throws MetaDataException {
      NamedNodeMap attrs = element.getAttributes();
      Attr sys = (Attr)attrs.getNamedItem("system");
      Attr creatable = (Attr)attrs.getNamedItem("createtable");
      boolean isSystem = Boolean.getBoolean(sys.getValue());
      Attr dirtyWriteCheck = (Attr)attrs.getNamedItem("dirty-write-check-columns");
      new TableDefinition(isSystem, Boolean.valueOf(creatable.getValue()));
      TableDefinition td;
      if (dirtyWriteCheck != null) {
         td = new TableDefinition(isSystem, Boolean.valueOf(creatable.getValue()), dirtyWriteCheck.getValue());
      } else {
         td = new TableDefinition(isSystem, Boolean.valueOf(creatable.getValue()));
      }

      for (int i = 0; i < attrs.getLength(); i++) {
         Attr attr = (Attr)attrs.item(i);
         if (attr.getName().equals("name")) {
            String name = attr.getValue();
            td.setTableName(name);
         } else if (attr.getName().equals("display-name")) {
            String name = attr.getValue();
            td.setDisplayName(name);
         } else if (attr.getName().equals("template")) {
            td.setTemplate(Boolean.parseBoolean(attr.getValue()));
         } else if (attr.getName().equals("template-instance-pattern")) {
            td.setTemplateInstancePatternName(attr.getValue());
         } else if (attr.getName().equals("dc-type")) {
            td.setDynamicColumnType(attr.getValue());
         }
      }

      NodeList nodes = element.getChildNodes();
      int length = nodes.getLength();
      int ix = 0;

      while (ix < length) {
         Node node = nodes.item(ix);
         switch (node.getNodeType()) {
            case 1:
               Element nodeElement = (Element)node;
               String tagName = nodeElement.getTagName();
               if (tagName.equals("description")) {
                  String description = ParserUtil.getTextNodeVal(nodeElement);
                  td.setDescription(description);
               } else if (tagName.equals("columns")) {
                  this.parseColumnDefinitions(td, nodeElement);
               } else if (tagName.equals("primary-key")) {
                  PrimaryKeyDefinition pkd = this.getPrimaryKey(td, nodeElement);
                  pkd.setTableName(td.getTableName());
                  td.setPrimaryKey(pkd);
               } else if (tagName.equals("foreign-keys")) {
                  this.parseForeignKeys(td, nodeElement);
               } else if (tagName.equals("unique-keys")) {
                  this.parseUniqueKeys(td, nodeElement);
               } else if (tagName.equals("indexes")) {
                  this.parseIndexes(td, nodeElement);
               }
            case 4:
            case 7:
            default:
               ix++;
         }
      }

      return td;
   }

   public void validateDataDictionary(DataDictionary dd) throws MetaDataException {
      if (dd != null) {
         if (dd.getDynamicColumnType() != null && !DCManager.getDCTypes().contains(dd.getDynamicColumnType())) {
            this.handleValidation(ValidationsCodeStore.DCTYPE_NOT_DEFINED, new Object[]{dd.getDynamicColumnType()});
         }
      }
   }

   public void validateTableDefinition(TableDefinition tableDefinition) throws MetaDataException {
      if (tableDefinition != null) {
         String name = tableDefinition.getTableName();
         String dcType = tableDefinition.getDynamicColumnType();
         if (this.collectValidationInfoForDDEditor) {
            if (name == null || name.trim().equals("")) {
               this.handleValidation(ValidationsCodeStore.TABLE_NAME_CANNOT_BE_NULL, new Object[0], tableDefinition);
            }

            if (this.dd != null && this.dd.getTableDefinitionByName(name) != null) {
               this.handleValidation(ValidationsCodeStore.TABLE_NAME_ALREADY_EXISTS, new Object[]{name}, tableDefinition);
            }
         }

         if (name.length() > MetaDataUtil.DBOBJECT_NAMELENGTH) {
            this.handleValidation(
               ValidationsCodeStore.TABLE_NAME_LENGTH_SHOULD_NOT_EXCEED_DBOBJECT_NAMELENGTH,
               new Object[]{name, name.length(), MetaDataUtil.DBOBJECT_NAMELENGTH},
               tableDefinition
            );
         }

         if (dcType != null) {
            if (!dcType.equalsIgnoreCase("nodc") && !DCManager.getDCTypes().contains(dcType)) {
               this.handleValidation(ValidationsCodeStore.DCTYPE_NOT_DEFINED, new Object[]{dcType}, tableDefinition);
            }

            if (tableDefinition.isTemplate()) {
               this.handleValidation(ValidationsCodeStore.TEMPLATE_TABLE_DOESNOT_HAVE_DCTYPE, new Object[]{tableDefinition.getTableName()}, tableDefinition);
            }
         }

         List<ColumnDefinition> colList = tableDefinition.getColumnList();
         if (colList != null) {
            this.validateColumnDefinition(tableDefinition, colList);
         }

         PrimaryKeyDefinition pkd = tableDefinition.getPrimaryKey();
         if (pkd != null) {
            this.validatePrimaryKeyDefinition(tableDefinition, pkd);
         }

         List fkList = tableDefinition.getForeignKeyList();
         if (fkList != null) {
            this.validateForeignKeyDefinition(tableDefinition, fkList);
         }

         List<UniqueKeyDefinition> ukds = tableDefinition.getUniqueKeys();
         if (ukds != null) {
            this.validateUniqueKeyDefinition(tableDefinition, ukds);
         }

         List<IndexDefinition> ids = tableDefinition.getIndexes();
         if (ids != null) {
            this.validateIndexDefinition(tableDefinition, ids);
         }
      }
   }

   public void validateColumnDefinition(TableDefinition tableDefinition, List<ColumnDefinition> colList) throws MetaDataException {
      if (tableDefinition != null && colList != null) {
         List<String> colNames = new ArrayList<>();
         List<String> columnNamesInTable = tableDefinition.getColumnNames();

         for (ColumnDefinition cd : colList) {
            if (cd != null) {
               String colName = cd.getColumnName();
               Object[] tableAndConstraints = new Object[]{tableDefinition, cd};
               if (this.collectValidationInfoForDDEditor && (colName == null || colName.trim().equalsIgnoreCase(""))) {
                  this.handleValidation(ValidationsCodeStore.COLUMN_NAME_NOT_DEFINED, new Object[]{tableDefinition.getTableName()}, tableAndConstraints);
               }

               if (colNames.contains(colName)) {
                  this.handleValidation(
                     ValidationsCodeStore.COLUMN_NAME_ALREADY_DEFINED, new Object[]{cd.getColumnName(), tableDefinition.getTableName()}, tableAndConstraints
                  );
               }

               int nameLength = colName.length();
               colNames.add(colName);
               if (nameLength > MetaDataUtil.DBOBJECT_NAMELENGTH) {
                  this.handleValidation(
                     ValidationsCodeStore.COLUMN_NAME_LENGTH_EXCEEDS_DBOBJECT_NAMELENGTH,
                     new Object[]{colName, tableDefinition.getTableName(), nameLength, MetaDataUtil.DBOBJECT_NAMELENGTH},
                     tableAndConstraints
                  );
               }

               if (colName.equalsIgnoreCase("DYJSONCOL")) {
                  this.handleValidation(ValidationsCodeStore.COLUMN_NAME_DYJSONCOL, new Object[0]);
               }

               int precision = cd.getPrecision();
               if (precision < 0) {
                  this.handleValidation(
                     ValidationsCodeStore.PRECISION_HAS_NEGATIVE_VALUE, new Object[]{tableDefinition.getTableName(), cd.getColumnName()}, tableAndConstraints
                  );
               }

               if (cd.getDefaultValue() != null) {
                  if ((cd.getDefaultValue().toString().isEmpty() || !cd.getDefaultValue().toString().matches("^-?\\d*(\\.\\d+)?$"))
                     && (
                        cd.getDataType().equals("INTEGER")
                           || cd.getDataType().equals("TINYINT")
                           || cd.getDataType().equals("BIGINT")
                           || cd.getDataType().equals("FLOAT")
                           || cd.getDataType().equals("DECIMAL")
                           || cd.getDataType().equals("DOUBLE")
                     )) {
                     this.handleValidation(
                        ValidationsCodeStore.DONT_SET_DEFAULT_VALUE,
                        new Object[]{cd.getColumnName(), cd.getDataType(), tableDefinition.getTableName()},
                        tableAndConstraints
                     );
                  }

                  if (cd.getDataType().equals("BLOB") || cd.getDataType().equals("SBLOB")) {
                     String warningMsg = "Don't set Default Value for the column ["
                        + cd.getColumnName()
                        + "] which has data type BLOB or SBLOB in table ["
                        + tableDefinition.getTableName()
                        + "]";
                     this.handleValidation(warningMsg, "CLW04", tableAndConstraints);
                  }

                  if ((cd.getDataType().equals("CHAR") || cd.getDataType().equals("NCHAR")) && (cd.getMaxLength() < 0 || cd.getMaxLength() > 255)) {
                     String warningMsg = "Don't set Default Value for the column ["
                        + cd.getColumnName()
                        + "] which has data type CHAR having maximum-length greater than 255 or less than 0 in table ["
                        + tableDefinition.getTableName()
                        + "]";
                     this.handleValidation(warningMsg, "CLW04", tableAndConstraints);
                  }

                  if (this.collectValidationInfoForDDEditor && cd.isNullable()) {
                     this.handleValidation(
                        ValidationsCodeStore.COLUMN_WITH_DEFAULT_VALUE_NOT_NULL,
                        new Object[]{cd.getColumnName(), tableDefinition.getTableName()},
                        tableAndConstraints
                     );
                  }
               }

               if (cd.isUnique()) {
                  this.handleValidation(
                     "Don't use unique true tag since it is deprecated from MICKEYLITE_5000 instead use unique-keys tag for column ["
                        + cd.getColumnName()
                        + "] in table ["
                        + tableDefinition.getTableName()
                        + "]",
                     "CLW01",
                     tableDefinition,
                     cd
                  );
               }

               if (this.collectValidationInfoForDDEditor && cd.getAllowedValues() != null) {
                  if (cd.getDataType().equals("BLOB") || cd.getDataType().equals("SBLOB")) {
                     this.handleValidation(ValidationsCodeStore.ALLOWED_VALUES_NOT_ALLOWED_BLOB, new Object[]{cd.getColumnName()}, tableAndConstraints);
                  }

                  if ((
                        cd.getDataType().equals("FLOAT")
                           || cd.getDataType().equals("INTEGER")
                           || cd.getDataType().equals("TINYINT")
                           || cd.getDataType().equals("DOUBLE")
                           || cd.getDataType().equals("BIGINT")
                           || cd.getDataType().equals("DATE")
                           || cd.getDataType().equals("DATETIME")
                           || cd.getDataType().equals("TIME")
                           || cd.getDataType().equals("TIMESTAMP")
                           || cd.getDataType().equals("DECIMAL")
                     )
                     && cd.getAllowedValues().getFromVal() != null
                     && cd.getAllowedValues().getToVal() != null) {
                     Comparable from = (Comparable)cd.getAllowedValues().getFromVal();
                     if (from.compareTo((Comparable)cd.getAllowedValues().getToVal()) > 0) {
                        this.handleValidation(
                           ValidationsCodeStore.ALLOWED_VALUES_FROMVAL_GREATER_THAN_TOVAL,
                           new Object[]{
                              cd.getAllowedValues().getFromVal().toString(),
                              cd.getAllowedValues().getToVal().toString(),
                              cd.getColumnName(),
                              tableDefinition.getTableName()
                           },
                           tableAndConstraints
                        );
                     }
                  }
               }

               UniqueValueGeneration uvg = cd.getUniqueValueGeneration();
               if (uvg != null) {
                  String nameColumn = uvg.getNameColumn();
                  if (this.collectValidationInfoForDDEditor && (uvg.getGeneratorName() == null || uvg.getGeneratorName().trim().equals(""))) {
                     this.handleValidation(ValidationsCodeStore.GENERATOR_NAME_NULL_OR_EMPTY, new Object[]{tableDefinition.getTableName()}, tableAndConstraints);
                  }

                  if (nameColumn != null) {
                     if (columnNamesInTable != null && !columnNamesInTable.contains(nameColumn)) {
                        this.handleValidation(
                           ValidationsCodeStore.COLUMN_DEFINED_IN_NAMECOLUMN_DOESNOT_EXIST,
                           new Object[]{nameColumn, tableDefinition.getTableName()},
                           tableAndConstraints
                        );
                     }

                     boolean valid = false;
                     List<UniqueKeyDefinition> uniqueKeys = tableDefinition.getUniqueKeys();
                     if (uniqueKeys != null) {
                        for (int i = 0; i < uniqueKeys.size(); i++) {
                           UniqueKeyDefinition ukDef = uniqueKeys.get(i);
                           List<String> ukCols = ukDef.getColumns();
                           if (ukCols.size() == 1 && ukCols.get(0).equals(nameColumn)) {
                              valid = true;
                              break;
                           }
                        }
                     }

                     if (!valid) {
                        this.handleValidation(
                           ValidationsCodeStore.COLUMN_DEFINED_IN_NAMECOLUMN_NOTUNIQUE,
                           new Object[]{nameColumn, tableDefinition.getTableName()},
                           tableAndConstraints
                        );
                     }
                  }
               }
            }
         }
      }
   }

   public void validatePrimaryKeyDefinition(TableDefinition tableDefinition, PrimaryKeyDefinition pkd) throws MetaDataException {
      if (tableDefinition != null && pkd != null) {
         try {
            ParserUtil.validatePrimaryKey(tableDefinition, pkd, null);
         } catch (IllegalArgumentException var9) {
            this.handleValidation(var9.getMessage(), null, tableDefinition, pkd);
         }

         List<String> dupColList = new ArrayList<>();
         List<String> colNames = tableDefinition.getColumnNames();
         if (pkd.getColumnList() != null) {
            Object[] pkConstraints = new Object[]{tableDefinition, pkd};
            if (pkd.getName().equalsIgnoreCase(tableDefinition.getTableName())) {
               this.handleValidation(
                  ValidationsCodeStore.PRIMARY_KEY_NAME_TABLE_NAME, new Object[]{pkd.getName(), tableDefinition.getTableName()}, pkConstraints
               );
            }

            if (colNames.stream().anyMatch(pkd.getName()::equalsIgnoreCase)) {
               this.handleValidation(
                  ValidationsCodeStore.PRIMARY_KEY_NAME_COLUMN_NAME, new Object[]{pkd.getName(), tableDefinition.getTableName()}, pkConstraints
               );
            }

            for (String columnName : pkd.getColumnList()) {
               ColumnDefinition cd = tableDefinition.getColumnDefinitionByName(columnName);
               if (cd != null) {
                  if (cd.isNullable()) {
                     this.handleValidation(
                        ValidationsCodeStore.NO_NULLABLE_TAG, new Object[]{cd.getColumnName(), tableDefinition.getTableName()}, tableDefinition, cd
                     );
                  }

                  if (!dupColList.contains(columnName.toLowerCase(Locale.ENGLISH))) {
                     dupColList.add(columnName.toLowerCase(Locale.ENGLISH));
                  } else {
                     this.handleValidation(
                        ValidationsCodeStore.PRIMARY_KEY_NAME_DUP_COLS, new Object[]{pkd.getName(), tableDefinition.getTableName(), columnName}, pkConstraints
                     );
                  }

                  if (!cd.getDataType().equals("BIGINT") && !canBeIgnored(tableDefinition.getTableName())) {
                     this.handleValidation(ValidationsCodeStore.PRIMARY_KEY_HAS_NO_BIGINT_COLUMN, new Object[]{tableDefinition.getTableName()}, pkConstraints);
                  }
               }
            }
         }
      }
   }

   public void validateForeignKeyDefinition(TableDefinition td, List fkList) throws MetaDataException {
      if (td != null && fkList != null) {
         List<String> colNames = td.getColumnNames();

         for (int ind = 0; ind < fkList.size(); ind++) {
            ForeignKeyDefinition fkd = (ForeignKeyDefinition)fkList.get(ind);
            if (fkd != null) {
               Object[] tableAndFKConstraint = new Object[]{td, fkd};
               String refTableName = fkd.getMasterTableName();
               List<String> pkColumns = new ArrayList<>();
               TableDefinition rtd = this.dd.getTableDefinitionByName(refTableName);
               if (rtd == null) {
                  if (refTableName.equals(td.getTableName())) {
                     rtd = td;
                  } else {
                     rtd = this.getTableDefinitionByName(refTableName);
                  }
               }

               if (rtd == null) {
                  this.handleValidation(
                     ValidationsCodeStore.FOREIGN_KEY_REFERENCE_TABLE_DOESNOT_EXIST,
                     new Object[]{fkd.getName(), td.getTableName(), refTableName},
                     tableAndFKConstraint
                  );
               } else {
                  pkColumns = rtd.getPrimaryKey().getColumnList();
               }

               List<ForeignKeyColumnDefinition> fkCList = fkd.getForeignKeyColumns();
               if (fkCList != null) {
                  for (ForeignKeyColumnDefinition fkc : fkCList) {
                     ColumnDefinition cd = fkc.getLocalColumnDefinition();
                     ColumnDefinition rcd = fkc.getReferencedColumnDefinition();
                     if (cd == null || rcd == null) {
                        this.handleValidation(ValidationsCodeStore.FK_LOCAL_OR_REF_COLUMN_NOT_DEFINED, new Object[]{fkd.getName()}, tableAndFKConstraint);
                     }
                  }
               }

               if (!fkd.getFkRefColumns().equals(pkColumns) && onSAS) {
                  this.handleValidation(ValidationsCodeStore.FOREIGN_KEY_DOESNOT_REFER_PK, new Object[]{td.getTableName(), fkd.getName()});
               }

               if (!this.collectValidationInfoForDDEditor
                  || this.collectValidationInfoForDDEditor && rtd != null && this.IsFKColumnNamesAreUnique(td, rtd, fkd)) {
                  this.validateFKColumnsLength(td, rtd, fkd);
               }

               if (fkd.getName().equalsIgnoreCase(td.getTableName())) {
                  this.handleValidation(ValidationsCodeStore.FOREIGN_KEY_NAME_TABLE_NAME, new Object[]{fkd.getName()}, tableAndFKConstraint);
               }

               if (colNames != null && !colNames.isEmpty() && colNames.stream().anyMatch(fkd.getName()::equalsIgnoreCase)) {
                  this.handleValidation(ValidationsCodeStore.FK_NAME_SAME_AS_COLUMN_NAME, new Object[]{fkd.getName(), td.getTableName()}, tableAndFKConstraint);
               }

               if (fkd.getName().equalsIgnoreCase(td.getPrimaryKey().getName())) {
                  this.handleValidation(
                     ValidationsCodeStore.FK_NAME_SAME_AS_PK_NAME, new Object[]{td.getPrimaryKey().getName(), td.getTableName()}, tableAndFKConstraint
                  );
               }

               for (int fkIndex = ind + 1; fkIndex < fkList.size(); fkIndex++) {
                  ForeignKeyDefinition fkdf = (ForeignKeyDefinition)fkList.get(fkIndex);
                  if (fkdf.getName().equalsIgnoreCase(fkd.getName())) {
                     this.handleValidation(ValidationsCodeStore.DUPLICATE_FOREIGN_KEY_NAMES, new Object[]{fkdf.getName(), td.getTableName()}, td, fkdf);
                  }

                  if (fkd.parentColumnNames().equals(fkdf.parentColumnNames())
                     && fkd.childColumnNames().equals(fkdf.childColumnNames())
                     && fkd.parentTableName().equals(fkdf.parentTableName())) {
                     this.handleValidation(ValidationsCodeStore.DUPLICATE_FOREIGN_KEY, new Object[]{fkdf.getName(), fkd.getName(), td.getTableName()}, td, fkdf);
                  }
               }
            }
         }
      }
   }

   private String getFKPattern(ForeignKeyDefinition fkd) {
      return "\\s*^.*<foreign-key\\s*?(name\\s*=\\s*\"\\s*"
         + fkd.getName()
         + "\".*$| \\s*"
         + "reference-table-name\\s*=\\s*\""
         + "\\s*"
         + fkd.parentTableName()
         + "\".*$| \\s*"
         + "isbidirectional\\s*=\\s*\""
         + "\\s*"
         + fkd.isBidirectional()
         + "\".*$)";
   }

   private String getColumnPattern(String columnName) {
      return "\\s*^.*<column\\s*name\\s*=\\s*\"\\s*" + columnName + "\\s*\".*$";
   }

   private String getPKPattern(String pkName) {
      return "\\s*^.*<primary-key\\s*name\\s*=\\s*\"\\s*" + pkName + "\\s*\".*$";
   }

   private String getUKPattern(String ukName) {
      return "\\s*^.*<unique-key\\s*name\\s*=\\s*\"\\s*" + ukName + "\\s*\".*$";
   }

   private String getIDXPattern(String idxName) {
      return "\\s*^.*<index\\s*name\\s*=\\s*\"\\s*" + idxName + "\\s*\".*$";
   }

   public void validateUniqueKeyDefinition(TableDefinition tableDefinition, List<UniqueKeyDefinition> ukds) throws MetaDataException {
      if (tableDefinition != null && ukds != null) {
         int i = 0;
         List<String> columnNames = tableDefinition.getColumnNames();

         for (UniqueKeyDefinition ukd : ukds) {
            if (ukd != null) {
               Object[] ukConstraints = new Object[]{tableDefinition, ukd};

               try {
                  ParserUtil.validateUniqueKey(tableDefinition, ukd, null);
               } catch (IllegalArgumentException var14) {
                  this.handleValidation(var14.getMessage(), null, tableDefinition, ukd);
               }

               List<String> uniqueKeyColumns = ukd.getColumns();
               List<String> duplicateUKCheckList = new ArrayList<>();
               List<String> fkNameList = new ArrayList<>();
               if (ukd.getName().equalsIgnoreCase(tableDefinition.getTableName())) {
                  this.handleValidation(ValidationsCodeStore.UNIQUE_KEY_NAME_TABLE_NAME, new Object[]{ukd.getName()}, ukConstraints);
               }

               if (columnNames.stream().anyMatch(ukd.getName()::equalsIgnoreCase)) {
                  this.handleValidation(
                     ValidationsCodeStore.UNIQUE_KEY_NAME_SAME_AS_COLUMN_NAME, new Object[]{ukd.getName(), tableDefinition.getTableName()}, ukConstraints
                  );
               }

               for (int ind = 0; ind < uniqueKeyColumns.size(); ind++) {
                  if (!duplicateUKCheckList.contains(uniqueKeyColumns.get(ind).toLowerCase(Locale.ENGLISH))) {
                     duplicateUKCheckList.add(uniqueKeyColumns.get(ind).toLowerCase(Locale.ENGLISH));
                  } else {
                     this.handleValidation(
                        ValidationsCodeStore.DUPLICATE_COLUMNS_IN_UK,
                        new Object[]{ukd.getName(), tableDefinition.getTableName(), uniqueKeyColumns.get(ind)},
                        ukConstraints
                     );
                  }
               }

               for (int fkIndex = 0; fkIndex < tableDefinition.getForeignKeyList().size(); fkIndex++) {
                  ForeignKeyDefinition fkd = (ForeignKeyDefinition)tableDefinition.getForeignKeyList().get(fkIndex);
                  if (fkd != null) {
                     fkNameList.add(fkd.getName());
                  }
               }

               if (fkNameList.stream().anyMatch(ukd.getName()::equalsIgnoreCase)) {
                  this.handleValidation(
                     ValidationsCodeStore.UNIQUE_KEY_NAME_SAME_AS_FKNAME, new Object[]{ukd.getName(), tableDefinition.getTableName()}, ukConstraints
                  );
               }

               if (tableDefinition.getPrimaryKey().getName().equalsIgnoreCase(ukd.getName())) {
                  this.handleValidation(
                     ValidationsCodeStore.UNIQUE_KEY_NAME_AS_PKNAME, new Object[]{ukd.getName(), tableDefinition.getTableName()}, ukConstraints
                  );
               }

               for (int index = i + 1; index < ukds.size(); index++) {
                  UniqueKeyDefinition ukdf = ukds.get(index);
                  if (ukdf != null) {
                     List<String> uniqueKeys = ukdf.getColumns();
                     if (uniqueKeyColumns.equals(uniqueKeys)) {
                        this.handleValidation(
                           ValidationsCodeStore.DUPLICATE_UNIQUE_KEY,
                           new Object[]{ukdf.getName(), tableDefinition.getTableName(), ukd.getName()},
                           tableDefinition,
                           ukdf
                        );
                     }

                     if (ukdf.getName().equalsIgnoreCase(ukd.getName())) {
                        this.handleValidation(
                           ValidationsCodeStore.DUPLICATE_UNIQUE_KEY_NAMES, new Object[]{ukdf.getName(), tableDefinition.getTableName()}, tableDefinition, ukdf
                        );
                     }
                  }
               }

               i++;
            }
         }
      }
   }

   public void validateIndexDefinition(TableDefinition tableDefinition, List<IndexDefinition> ids) throws MetaDataException {
      if (tableDefinition != null && ids != null) {
         int i = 0;
         List<String> columnNames = tableDefinition.getColumnNames();

         for (IndexDefinition id : ids) {
            if (id != null) {
               Object[] tableAndIndexConstraint = new Object[]{tableDefinition, id};
               if (this.collectValidationInfoForDDEditor) {
                  try {
                     ParserUtil.validateIndexDefinition(tableDefinition, id, null);
                  } catch (IllegalArgumentException var13) {
                     this.handleValidation(var13.getMessage(), null, tableDefinition, id);
                  }
               }

               List<String> duplicateIndexCheckList = new ArrayList<>();

               for (IndexColumnDefinition icd : id.getColumnDefnitions()) {
                  ColumnDefinition cd = icd.getColumnDefinition();
                  if (cd != null) {
                     if (!duplicateIndexCheckList.contains(cd.getColumnName().toLowerCase(Locale.ENGLISH))) {
                        duplicateIndexCheckList.add(cd.getColumnName().toLowerCase(Locale.ENGLISH));
                     } else {
                        this.handleValidation(
                           ValidationsCodeStore.DUPLICATE_IDX_COLUMNS,
                           new Object[]{id.getName(), tableDefinition.getTableName(), cd.getColumnName()},
                           tableAndIndexConstraint
                        );
                     }
                  }
               }

               if (id.getName().equalsIgnoreCase(tableDefinition.getTableName())) {
                  this.handleValidation(ValidationsCodeStore.INDEX_NAME_TABLE_NAME, new Object[]{id.getName()}, tableAndIndexConstraint);
               }

               if (columnNames.stream().anyMatch(id.getName()::equalsIgnoreCase)) {
                  this.handleValidation(
                     ValidationsCodeStore.IDX_NAME_SAME_AS_COLUMN_NAME, new Object[]{id.getName(), tableDefinition.getTableName()}, tableAndIndexConstraint
                  );
               }

               if (id.getName().equalsIgnoreCase(tableDefinition.getPrimaryKey().getName())) {
                  this.handleValidation(
                     ValidationsCodeStore.IDX_NAME_SAME_AS_PK_NAME, new Object[]{id.getName(), tableDefinition.getTableName()}, tableAndIndexConstraint
                  );
               }

               List fkList = tableDefinition.getForeignKeyList();
               if (fkList != null) {
                  for (int fkIndex = 0; fkIndex < fkList.size(); fkIndex++) {
                     ForeignKeyDefinition fkd = (ForeignKeyDefinition)tableDefinition.getForeignKeyList().get(fkIndex);
                     if (fkd != null && id.getName().equalsIgnoreCase(fkd.getName())) {
                        this.handleValidation(
                           ValidationsCodeStore.IDX_NAME_SAME_AS_FK_NAME, new Object[]{id.getName(), tableDefinition.getTableName()}, tableAndIndexConstraint
                        );
                     }
                  }
               }

               List<UniqueKeyDefinition> ukds = tableDefinition.getUniqueKeys();
               if (ukds != null) {
                  for (UniqueKeyDefinition ukd : ukds) {
                     if (ukd != null && id.getName().equalsIgnoreCase(ukd.getName())) {
                        this.handleValidation(
                           ValidationsCodeStore.IDX_NAME_SAME_AS_UK_NAME, new Object[]{id.getName(), tableDefinition.getTableName()}, tableAndIndexConstraint
                        );
                     }
                  }
               }

               for (int ind = i + 1; ind < ids.size(); ind++) {
                  IndexDefinition idf = ids.get(ind);
                  if (idf != null && id.getName().equalsIgnoreCase(idf.getName())) {
                     this.handleValidation(
                        ValidationsCodeStore.DUPLICATE_IDX_NAME, new Object[]{id.getName(), tableDefinition.getTableName()}, tableDefinition, idf
                     );
                  }
               }

               i++;
            }
         }
      }
   }

   private String getTablePattern(TableDefinition tableDefinition) {
      return "\\s*^.*<table\\s*?(name\\s*=\\s*\"\\s*"
         + tableDefinition.getTableName()
         + "\".*$| \\s*"
         + "display-name\\s*=\\s*\""
         + "\\s*"
         + tableDefinition.getDisplayName()
         + "\".*$| \\s*"
         + "system\\s*=\\s*\""
         + "\\s*"
         + tableDefinition.isSystem()
         + "\".*$| \\s*"
         + "createtable\\s*=\\s*\""
         + "\\s*"
         + tableDefinition.creatable()
         + "\".*$| \\s*"
         + "template\\s*=\\s*\""
         + "\\s*"
         + tableDefinition.isTemplate()
         + "\".*$| \\s*"
         + "template-instance-pattern\\s*=\\s*\""
         + "\\s*"
         + tableDefinition.getTemplateInstancePatternName()
         + "\".*$| \\s*"
         + "dirty-write-check-columns\\s*=\\s*\""
         + "\\s*"
         + (
            tableDefinition.getDirtyWriteCheckColumnNames() != null && !tableDefinition.getDirtyWriteCheckColumnNames().isEmpty()
               ? String.join(",", tableDefinition.getDirtyWriteCheckColumnNames())
               : ""
         )
         + "\".*$| \\s*"
         + "dc-type\\s*=\\s*\""
         + "\\s*"
         + tableDefinition.getDynamicColumnType()
         + "\".*$)";
   }

   void parseColumnDefinitions(TableDefinition td, Element element) throws MetaDataException {
      NodeList nodes = element.getChildNodes();
      int length = nodes.getLength();
      int i = 0;

      while (i < length) {
         Node node = nodes.item(i);
         switch (node.getNodeType()) {
            case 1:
               Element nodeElement = (Element)node;
               if (nodeElement.getTagName().equals("column")) {
                  ColumnDefinition cd = this.getColumnDefinition(td, nodeElement);
                  td.addColumnDefinition(cd);
               }
            case 4:
            case 7:
            default:
               i++;
         }
      }
   }

   ColumnDefinition getColumnDefinition(TableDefinition td, Element element) throws MetaDataException {
      ColumnDefinition cd = new ColumnDefinition();
      cd.setTableName(td.getTableName());
      NamedNodeMap attrs = element.getAttributes();

      for (int i = 0; i < attrs.getLength(); i++) {
         Attr attr = (Attr)attrs.item(i);
         if (attr.getName().equals("name")) {
            cd.setColumnName(attr.getValue());
         } else if (attr.getName().equals("display-name")) {
            String name = attr.getValue();
            cd.setDisplayName(name);
         }
      }

      NodeList nodes = element.getChildNodes();
      int length = nodes.getLength();

      for (int ix = 0; ix < length; ix++) {
         Node node = nodes.item(ix);
         switch (node.getNodeType()) {
            case 1:
               Element nodeElement = (Element)node;
               String tagName = nodeElement.getTagName();
               boolean isDefaultTagPresent = false;
               if (tagName.equals("description")) {
                  String description = ParserUtil.getTextNodeVal(nodeElement);
                  cd.setDescription(description);
               } else if (tagName.equals("data-type")) {
                  String dataType = this.getDataType(nodeElement);

                  try {
                     cd.setDataType(dataType);
                     int sqlType = QueryUtil.getJavaSQLType(dataType);
                     cd.setSQLType(sqlType);
                  } catch (IllegalArgumentException var16) {
                     String validateDataTypeInDDEditor = Configuration.getString("validate.datatype.in.ddeditor", "false");
                     if (var16.getMessage().toLowerCase(Locale.ENGLISH).contains("unknown data type")) {
                        boolean handleValidation = true;
                        if (this.collectValidationInfoForDDEditor && validateDataTypeInDDEditor.equals("false")) {
                           handleValidation = false;
                        }

                        if (handleValidation) {
                           this.handleValidation(
                              var16.getMessage(),
                              "The data-type " + cd.getDataType() + " in this column is unknown.Use a known data-type",
                              ValidationsCodeStore.UNKNOWN_DATA_TYPE_IN_COLUMN,
                              td,
                              cd
                           );
                        }
                     } else {
                        this.handleValidation(var16.getMessage(), null, td, cd);
                     }
                  }
               } else if (tagName.equals("precision")) {
                  String dataType = cd.getDataType();
                  if (DataTypeUtil.isEDT(dataType)) {
                     dataType = DataTypeManager.getDataTypeDefinition(dataType).getBaseType();
                  }

                  if (!dataType.equals("FLOAT") && !dataType.equals("DOUBLE") && !dataType.equals("DECIMAL")) {
                     this.handleValidation(
                        ValidationsCodeStore.PRECISION_TAG_ONLY_IN_DEC_DOUB_COL, new Object[]{cd.getDataType(), td.getTableName(), cd.getColumnName()}, td, cd
                     );
                  }

                  if (!ParserUtil.getTextNodeVal(nodeElement).equalsIgnoreCase("") && nodeElement != null) {
                     int precision = this.getPrecision(nodeElement);
                     if (cd.getMaxLength() < precision + 2) {
                        this.handleValidation(
                           ValidationsCodeStore.MAX_SIZE_MORE_THAN_PRECISION,
                           new Object[]{td.getTableName(), cd.getColumnName(), precision + 2, precision},
                           td,
                           cd
                        );
                     }

                     cd.setPrecision(precision);
                  }
               } else if (tagName.equals("max-size")) {
                  if (!"".equalsIgnoreCase(ParserUtil.getTextNodeVal(nodeElement)) && nodeElement != null) {
                     cd.setMaxLength(this.getMaxLength(nodeElement));
                  }
               } else if (tagName.equals("default-value")) {
                  cd.setDefaultValue(this.getDefaultValue(nodeElement));
                  isDefaultTagPresent = true;
               } else if (!tagName.equals("nullable")) {
                  if (tagName.equals("unique")) {
                     boolean unique = this.isUnique(nodeElement);
                     if (this.collectValidationInfoForDDEditor) {
                        String uniqueElement = ParserUtil.getTextNodeVal(nodeElement);
                        if (uniqueElement != null && !uniqueElement.trim().equalsIgnoreCase("true") && !uniqueElement.trim().equalsIgnoreCase("false")) {
                           this.handleValidation(
                              ValidationsCodeStore.INVALID_VALUE_UNIQUE_TAG, new Object[]{uniqueElement, td.getTableName(), cd.getColumnName()}, td, cd
                           );
                        }
                     }

                     if (unique) {
                        UniqueKeyDefinition ukd = new UniqueKeyDefinition();
                        List<UniqueKeyDefinition> ukList = td.getUniqueKeys();
                        int ukNo = ukList == null ? 0 : ukList.size();
                        ukd.setName(td.getTableName() + "_UK" + ukNo);
                        ukd.addColumn(cd.getColumnName());
                        td.addUniqueKey(ukd);
                     } else {
                        this.handleValidation(ValidationsCodeStore.UNIQUE_TAG_IN_COLUMN_USE_UK, new Object[]{cd.getColumnName(), td.getTableName()}, td, cd);
                     }

                     cd.setUnique(unique);
                  } else if (tagName.equals("allowed-values")) {
                     cd.setAllowedValues(this.getAllowedValues(nodeElement, cd));
                  } else if (tagName.equals("uniquevalue-generation")) {
                     UniqueValueGeneration generation = this.getUniqueValueGeneration(nodeElement);
                     if (td.isTemplate()) {
                        generation.setGeneratorType(2);
                     }

                     cd.setUniqueValueGeneration(generation);
                  }
               } else {
                  String nullableValue = ParserUtil.getTextNodeVal(nodeElement);
                  if (nullableValue != null && (nullableValue.trim().equalsIgnoreCase("true") || nullableValue.trim().equalsIgnoreCase("false"))) {
                     cd.setNullable(this.isNullable(nodeElement));
                     if (this.collectValidationInfoForDDEditor
                        && cd.getDefaultValue() == null
                        && isDefaultTagPresent
                        && nullableValue.trim().equalsIgnoreCase("false")) {
                        this.handleValidation(ValidationsCodeStore.COLUMN_WITH_DEFAULT_VALUE_NULL, new Object[]{cd.getColumnName(), td.getTableName()}, td, cd);
                     }
                  } else {
                     this.handleValidation(
                        ValidationsCodeStore.INVALID_VALUE_NULLABLE_TAG, new Object[]{nullableValue, td.getTableName(), cd.getColumnName()}, td, cd
                     );
                  }
               }
            case 4:
            case 7:
         }
      }

      String maxSize = MetaDataUtil.getAttribute(td.getTableName() + "." + cd.getColumnName() + ".maxsize");
      if (maxSize != null && !maxSize.isEmpty()) {
         int extMaxLength = Integer.parseInt(maxSize);
         int maxLength = cd.getMaxLength();
         if (cd.getMaxLength() != 0) {
            if (extMaxLength != -1 && maxLength != -1 && extMaxLength < maxLength || maxLength == -1 && extMaxLength > 0) {
               throw new MetaDataException(
                  "max-size provided for column ["
                     + td.getTableName()
                     + "."
                     + cd.getColumnName()
                     + "] in extended-dd.conf is less than the value provided in data-dictionary.xml"
               );
            }

            if (extMaxLength != -1 && maxLength != -1 && extMaxLength > maxLength || extMaxLength == -1) {
               cd.setMaxLength(extMaxLength);
            }
         } else {
            LOGGER.info("max-length of this column " + cd.getTableName() + "." + cd.getColumnName() + " is undefined in data-dictionary ");
            cd.setMaxLength(extMaxLength);
         }
      }

      String extendedDefaultValue = MetaDataUtil.getAttribute(td.getTableName() + "." + cd.getColumnName() + ".defaultvalue");
      if (extendedDefaultValue != null) {
         cd.setDefaultValue(extendedDefaultValue);
      }

      return cd;
   }

   String getDataType(Element element) {
      return ParserUtil.getTextNodeVal(element);
   }

   int getPrecision(Element element) {
      return ParserUtil.getTextNodeValAsInt(element);
   }

   int getMaxLength(Element element) {
      return ParserUtil.getTextNodeValAsInt(element);
   }

   String getDefaultValue(Element element) {
      return ParserUtil.getTextNodeVal(element);
   }

   boolean isNullable(Element element) {
      return ParserUtil.getTextNodeValAsBoolean(element);
   }

   boolean isUnique(Element element) {
      return ParserUtil.getTextNodeValAsBoolean(element);
   }

   AllowedValues getAllowedValues(Element element, ColumnDefinition cd) throws MetaDataException {
      String dataType = cd.getDataType();
      AllowedValues av = new AllowedValues();
      NodeList nodes = element.getChildNodes();
      int length = nodes.getLength();
      int i = 0;

      while (i < length) {
         Node node = nodes.item(i);
         switch (node.getNodeType()) {
            case 1:
               Element nodeElement = (Element)node;
               String tagName = nodeElement.getTagName();
               if (tagName.equals("from")) {
                  String fromVal = this.getFrom(nodeElement);
                  Object setVal = MetaDataUtil.convert(fromVal, dataType);
                  av.setFromVal(setVal);
               } else if (tagName.equals("to")) {
                  String toVal = this.getTo(nodeElement);
                  Object setVal = MetaDataUtil.convert(toVal, dataType);
                  av.setToVal(setVal);
               } else if (tagName.equals("value")) {
                  String value = this.getValue(nodeElement);
                  Object setVal = MetaDataUtil.convert(value, dataType);
                  av.addValue(setVal);
               } else if (tagName.equals("pattern")) {
                  String pattern = this.getPattern(nodeElement);
                  av.setPattern(pattern);
               }
            case 4:
            case 7:
            default:
               i++;
         }
      }

      return av;
   }

   String getFrom(Element element) {
      return ParserUtil.getTextNodeVal(element);
   }

   String getTo(Element element) {
      return ParserUtil.getTextNodeVal(element);
   }

   String getValue(Element element) {
      return ParserUtil.getTextNodeVal(element);
   }

   String getPattern(Element element) {
      return ParserUtil.getTextNodeVal(element);
   }

   UniqueKeyDefinition getUniqueKey(TableDefinition td, Element element) throws MetaDataException {
      UniqueKeyDefinition ukd = null;
      NamedNodeMap attrs = element.getAttributes();

      for (int i = 0; i < attrs.getLength(); i++) {
         Attr attr = (Attr)attrs.item(i);
         if (attr.getName().equals("name")) {
            String name = attr.getValue();
            ukd = new UniqueKeyDefinition();
            ukd.setName(name);
         }
      }

      NodeList nodes = element.getChildNodes();
      int length = nodes.getLength();
      int ix = 0;

      while (ix < length) {
         Node node = nodes.item(ix);
         switch (node.getNodeType()) {
            case 1:
               Element nodeElement = (Element)node;
               if (nodeElement.getTagName().equals("unique-key-column")) {
                  String columnName = ParserUtil.getTextNodeVal(nodeElement);
                  ukd.addColumn(columnName);
               }
            case 4:
            case 7:
            default:
               ix++;
         }
      }

      return ukd;
   }

   IndexDefinition getIndex(TableDefinition td, Element element) throws MetaDataException {
      IndexDefinition ikd = null;
      NamedNodeMap attrs = element.getAttributes();

      for (int i = 0; i < attrs.getLength(); i++) {
         Attr attr = (Attr)attrs.item(i);
         if (attr.getName().equals("name")) {
            String name = attr.getValue();
            ikd = new IndexDefinition();
            ikd.setName(name);
         }
      }

      NodeList nodes = element.getChildNodes();
      int length = nodes.getLength();
      int ix = 0;

      while (ix < length) {
         Node node = nodes.item(ix);
         switch (node.getNodeType()) {
            case 1:
               Element nodeElement = (Element)node;
               if (nodeElement.getTagName().equals("index-column")) {
                  String columnName = ParserUtil.getTextNodeVal(nodeElement);
                  ColumnDefinition cd = td.getColumnDefinitionByName(columnName);
                  int indexSize = -1;
                  Boolean isNullsFirst = null;
                  Boolean isAscending = true;
                  NamedNodeMap attributes = nodeElement.getAttributes();

                  for (int j = 0; j < attributes.getLength(); j++) {
                     Attr attr = (Attr)attributes.item(j);
                     if (attr.getName().equals("size")) {
                        String size = attr.getValue();
                        if (size != null && !size.trim().equalsIgnoreCase("")) {
                           String dataType = cd.getDataType();
                           DataTypeDefinition udt = DataTypeManager.getDataTypeDefinition(dataType);
                           boolean isUDT = udt != null && udt.getMeta() != null;
                           if (cd.getDataType().equals("BLOB")) {
                              throw new MetaDataException(
                                 "Partial Indexing is not supported for this column [" + cd.getTableName() + "." + cd.getColumnName() + "]  type "
                              );
                           }

                           if (isUDT && !udt.getMeta().isPartialIndexSupported() || !isUDT && !dataType.equals("CHAR")) {
                              if (this.collectValidationInfoForDDEditor) {
                                 this.errorInfo
                                    .addException(
                                       "Partial Indexing is not supported for this column [" + cd.getTableName() + "." + cd.getColumnName() + "]  type ",
                                       td,
                                       this.getIDXPattern(ikd.getName()),
                                       "Remove the Partial Index size of this column"
                                    );
                              } else if (isUDT && !udt.getMeta().isPartialIndexSupported() || !isUDT && !dataType.equals("CHAR")) {
                                 throw new MetaDataException(
                                    "Partial Indexing is not supported for this column [" + cd.getTableName() + "." + cd.getColumnName() + "]  type "
                                 );
                              }
                           }

                           int sizeOfIndex = Integer.parseInt(size);
                           if (sizeOfIndex < cd.getMaxLength()) {
                              indexSize = sizeOfIndex;
                           } else {
                              this.handleValidation(
                                 ValidationsCodeStore.IDX_SIZE_GREATER_THAN_MAXLENGTH,
                                 new Object[]{cd.getTableName(), cd.getColumnName(), size, cd.getMaxLength(), ikd.getName()},
                                 td,
                                 ikd
                              );
                           }
                        } else {
                           this.handleValidation(ValidationsCodeStore.IDX_SIZE_NULL_OR_EMPTY, new Object[]{cd.getTableName(), cd.getColumnName()}, td, ikd);
                        }
                     }

                     if (attr.getName().equals("isAscending")) {
                        String order = attr.getValue();
                        isAscending = Boolean.valueOf(order);
                     }

                     if (attr.getName().equals("isNullsFirst")) {
                        String nullsOrder = attr.getValue();
                        if (nullsOrder == null) {
                           isNullsFirst = null;
                        } else {
                           isNullsFirst = Boolean.valueOf(nullsOrder);
                        }
                     }
                  }

                  IndexColumnDefinition icd = new IndexColumnDefinition(cd, indexSize, isAscending, isNullsFirst);
                  ikd.addIndexColumnDefinition(icd);
               }
            case 4:
            case 7:
            default:
               ix++;
         }
      }

      return ikd;
   }

   PrimaryKeyDefinition getPrimaryKey(TableDefinition td, Element element) throws MetaDataException {
      PrimaryKeyDefinition pkd = null;
      NamedNodeMap attrs = element.getAttributes();

      for (int i = 0; i < attrs.getLength(); i++) {
         Attr attr = (Attr)attrs.item(i);
         if (attr.getName().equals("name")) {
            String name = attr.getValue();
            pkd = new PrimaryKeyDefinition();
            pkd.setTableName(td.getTableName());
            pkd.setName(name);
         }
      }

      NodeList nodes = element.getChildNodes();
      int length = nodes.getLength();
      int ix = 0;

      while (ix < length) {
         Node node = nodes.item(ix);
         switch (node.getNodeType()) {
            case 1:
               Element nodeElement = (Element)node;
               if (nodeElement.getTagName().equals("primary-key-column")) {
                  String columnName = this.getPrimaryKeyColumn(nodeElement);
                  pkd.addColumnName(columnName);
               }
            case 4:
            case 7:
            default:
               ix++;
         }
      }

      return pkd;
   }

   String getPrimaryKeyColumn(Element element) {
      return ParserUtil.getTextNodeVal(element);
   }

   void parseForeignKeys(TableDefinition td, Element element) throws MetaDataException {
      NodeList nodes = element.getChildNodes();
      int length = nodes.getLength();
      int i = 0;

      while (i < length) {
         Node node = nodes.item(i);
         switch (node.getNodeType()) {
            case 1:
               Element nodeElement = (Element)node;
               if (nodeElement.getTagName().equals("foreign-key")) {
                  ForeignKeyDefinition fkd = this.getForeignKey(td, nodeElement);
                  if (this.checkBidirectional) {
                     this.handleValidation(ValidationsCodeStore.REMOVE_ISBIDIRECTIONAL_TAG_FROM_FK, new Object[]{fkd.getName()}, td, fkd);
                  }

                  td.addForeignKey(fkd);
               }
            case 4:
            case 7:
            default:
               i++;
         }
      }
   }

   void parseUniqueKeys(TableDefinition td, Element element) throws MetaDataException {
      NodeList nodes = element.getChildNodes();
      int length = nodes.getLength();
      int i = 0;

      while (i < length) {
         Node node = nodes.item(i);
         switch (node.getNodeType()) {
            case 1:
               Element nodeElement = (Element)node;
               if (nodeElement.getTagName().equals("unique-key")) {
                  UniqueKeyDefinition ukd = this.getUniqueKey(td, nodeElement);
                  td.addUniqueKey(ukd);
               }
            case 4:
            case 7:
            default:
               i++;
         }
      }
   }

   void parseIndexes(TableDefinition td, Element element) throws MetaDataException {
      NodeList nodes = element.getChildNodes();
      int length = nodes.getLength();

      for (int i = 0; i < length; i++) {
         Node node = nodes.item(i);
         switch (node.getNodeType()) {
            case 1:
               Element nodeElement = (Element)node;
               if (nodeElement.getTagName().equals("index")) {
                  IndexDefinition id = this.getIndex(td, nodeElement);
                  String tableName = td.getTableName();
                  String indexName = id.getName();
                  List<String> columns = id.getColumns();
                  PrimaryKeyDefinition pkd = td.getPrimaryKey();
                  List<String> pkColumns = pkd.getColumnList();
                  boolean addThisIndex = true;
                  if (columns.equals(pkColumns)) {
                     this.handleValidation(ValidationsCodeStore.IDX_SAME_AS_PK, new Object[]{indexName, tableName}, td, id);
                     addThisIndex = false;
                  } else {
                     List<UniqueKeyDefinition> uniqueKeys = td.getUniqueKeys();
                     if (uniqueKeys != null) {
                        int uqSize = uniqueKeys.size();

                        for (int u = 0; u < uqSize; u++) {
                           UniqueKeyDefinition ukd = uniqueKeys.get(u);
                           List<String> ukCols = ukd.getColumns();
                           if (columns.equals(ukCols)) {
                              this.handleValidation(ValidationsCodeStore.IDX_SAME_AS_UK, new Object[]{indexName, tableName, ukd.getName()}, td, id);
                              addThisIndex = false;
                              break;
                           }
                        }
                     }

                     List fks = td.getForeignKeyList();
                     if (fks != null) {
                        int fkSize = fks.size();

                        for (int f = 0; f < fkSize; f++) {
                           ForeignKeyDefinition fkd = (ForeignKeyDefinition)fks.get(f);
                           List<String> fkCols = fkd.getFkColumns();
                           if (columns.equals(fkCols)) {
                              this.handleValidation(ValidationsCodeStore.IDX_SAME_AS_FK, new Object[]{indexName, tableName, fkd.getName()}, td, id);
                              addThisIndex = false;
                              break;
                           }
                        }
                     }

                     List<IndexDefinition> ids = td.getIndexes();
                     if (ids != null) {
                        int idSize = ids.size();

                        for (int ii = 0; ii < idSize; ii++) {
                           IndexDefinition iDef = ids.get(ii);
                           List<String> idCols = iDef.getColumns();
                           if (columns.equals(idCols)) {
                              if (iDef.isPartialIndex() && !id.isPartialIndex()) {
                                 LOGGER.log(
                                    Level.WARNING,
                                    "Ignoring the partial index [{0}] for table [{1}] as it redefines the Index [{2}]",
                                    new Object[]{iDef.getName(), tableName, indexName}
                                 );
                                 td.removeIndex(iDef.getName());
                                 addThisIndex = true;
                              } else if (!iDef.isPartialIndex() && id.isPartialIndex()) {
                                 LOGGER.log(
                                    Level.WARNING,
                                    "Ignoring the partial index [{0}] for table [{1}] as it redefines the Index [{2}]",
                                    new Object[]{indexName, tableName, iDef.getName()}
                                 );
                                 addThisIndex = false;
                              } else {
                                 this.handleValidation(ValidationsCodeStore.DUP_IDXS, new Object[]{indexName, tableName, iDef.getName()}, td, id);
                                 addThisIndex = false;
                              }
                              break;
                           }
                        }
                     }
                  }

                  if (addThisIndex) {
                     td.addIndex(id);
                  }
               }
            case 4:
            case 7:
         }
      }
   }

   ForeignKeyDefinition getForeignKey(TableDefinition td, Element element) throws MetaDataException {
      ForeignKeyDefinition fk = null;
      boolean check = false;
      NamedNodeMap attrs = element.getAttributes();
      Attr nameAttr = (Attr)attrs.getNamedItem("name");
      String name = nameAttr != null ? nameAttr.getValue() : "";
      fk = new ForeignKeyDefinition();
      fk.setName(name);
      fk.setSlaveTableName(td.getTableName());

      for (int i = 0; i < attrs.getLength(); i++) {
         Attr attr = (Attr)attrs.item(i);
         if (!attr.getName().equals("name")) {
            String refTableName = null;
            if (attr.getName().equals("reference-table-name")) {
               refTableName = attr.getValue();
               fk.setMasterTableName(refTableName);
            }

            if (attr.getName().equals("isbidirectional")) {
               String biDirStr = attr.getValue();
               boolean bidirectional = biDirStr.equalsIgnoreCase("true");
               fk.setBidirectional(bidirectional);
               check = true;
               this.checkBidirectional = true;
            } else if (!check) {
               this.checkBidirectional = false;
            }
         }
      }

      NodeList nodes = element.getChildNodes();
      int length = nodes.getLength();

      for (int ix = 0; ix < length; ix++) {
         Node node = nodes.item(ix);
         switch (node.getNodeType()) {
            case 1:
               Element nodeElement = (Element)node;
               String tagName = nodeElement.getTagName();
               if (tagName.equals("description")) {
                  String description = ParserUtil.getTextNodeVal(nodeElement);
                  fk.setDescription(description);
               } else if (tagName.equals("fk-columns")) {
                  this.parseFKColumns(td, fk, nodeElement);
               } else if (tagName.equals("fk-constraints")) {
                  String constraintStr = this.getFKConstraints(nodeElement);
                  if (constraintStr != null) {
                     try {
                        int constraints = this.getIntVal(constraintStr);
                        fk.setConstraints(constraints);
                     } catch (MetaDataException var16) {
                        String exceptionMsg = var16.getMessage() + " in table " + td.getTableName();
                        if (!this.collectValidationInfoForDDEditor) {
                           throw new MetaDataException(exceptionMsg);
                        }

                        this.errorInfo.addException(exceptionMsg, td, "^.*<fk-constraints>" + constraintStr + ".*$", "No suggestions");
                     }
                  }
               }
            case 4:
            case 7:
         }
      }

      return fk;
   }

   private boolean IsFKColumnNamesAreUnique(TableDefinition td, TableDefinition rtd, ForeignKeyDefinition fk) {
      boolean result = true;

      for (ForeignKeyColumnDefinition fkcd : fk.getForeignKeyColumns()) {
         if (Collections.frequency(td.getColumnNames(), fkcd.getLocalColumnDefinition().getColumnName()) > 1
            || Collections.frequency(rtd.getColumnNames(), fkcd.getReferencedColumnDefinition().getColumnName()) > 1) {
            result = false;
            break;
         }
      }

      return result;
   }

   void validateFKColumnsLength(TableDefinition td, TableDefinition rtd, ForeignKeyDefinition fk) throws MetaDataException {
      try {
         ParserUtil.validateFK(rtd, td, fk, null);
      } catch (IllegalArgumentException var5) {
         this.handleValidation(var5.getMessage(), null, td, fk);
      }
   }

   private int getIntVal(String constraintStr) throws MetaDataException {
      if (constraintStr.equalsIgnoreCase("ON-DELETE-CASCADE")) {
         return 1;
      } else if (constraintStr.equalsIgnoreCase("ON-DELETE-SET-DEFAULT")) {
         return 3;
      } else if (constraintStr.equalsIgnoreCase("ON-DELETE-SET-NULL")) {
         return 2;
      } else if (constraintStr.equalsIgnoreCase("ON-DELETE-RESTRICT")) {
         return 0;
      } else {
         throw new MetaDataException("Unknown fk-constraint specified \"" + constraintStr + "\"");
      }
   }

   void parseFKColumns(TableDefinition td, ForeignKeyDefinition fk, Element element) throws MetaDataException {
      ForeignKeyColumnDefinition fkcd = null;
      NodeList nodes = element.getChildNodes();
      int length = nodes.getLength();
      int i = 0;

      while (i < length) {
         Node node = nodes.item(i);
         switch (node.getNodeType()) {
            case 1:
               Element nodeElement = (Element)node;
               if (nodeElement.getTagName().equals("fk-column")) {
                  fkcd = this.getFKColumnDefinition(td, fk, nodeElement);
                  if (fkcd.getLocalColumnDefinition() != null && fkcd.getReferencedColumnDefinition() != null) {
                     fk.addForeignKeyColumns(fkcd);
                  }
               }
            case 4:
            case 7:
            default:
               i++;
         }
      }
   }

   ForeignKeyColumnDefinition getFKColumnDefinition(TableDefinition td, ForeignKeyDefinition fk, Element element) throws MetaDataException {
      ForeignKeyColumnDefinition fkcd = new ForeignKeyColumnDefinition();
      NodeList nodes = element.getChildNodes();
      ColumnDefinition cd = null;
      ColumnDefinition rcd = null;
      int length = nodes.getLength();
      int i = 0;

      while (i < length) {
         Node node = nodes.item(i);
         switch (node.getNodeType()) {
            case 1:
               Element nodeElement = (Element)node;
               String tagName = nodeElement.getTagName();
               if (tagName.equals("fk-local-column")) {
                  String fkColumnName = this.getFKLocalColumnName(nodeElement);
                  cd = td.getColumnDefinitionByName(fkColumnName);
                  if (cd == null) {
                     cd = new ColumnDefinition();
                     cd.setColumnName(fkColumnName);
                  }

                  fkcd.setLocalColumnDefinition(cd);
               } else if (tagName.equals("fk-reference-column")) {
                  String refFKColumnName = this.getFKReferenceColumnName(nodeElement);
                  rcd = new ColumnDefinition();
                  rcd.setColumnName(refFKColumnName);
                  fkcd.setReferencedColumnDefinition(rcd);
               }
            case 4:
            case 7:
            default:
               i++;
         }
      }

      return fkcd;
   }

   String getFKLocalColumnName(Element element) {
      return ParserUtil.getTextNodeVal(element);
   }

   String getFKReferenceColumnName(Element element) {
      return ParserUtil.getTextNodeVal(element);
   }

   String getFKConstraints(Element element) {
      return ParserUtil.getTextNodeVal(element);
   }

   private TableDefinition getTableDefinitionByName(String tableName) throws MetaDataException {
      TableDefinition td = null;
      td = this.dd.getTableDefinitionByName(tableName);
      if (td == null) {
         td = MetaDataUtil.getTableDefinitionByName(tableName);
      }

      return td;
   }

   String getGeneratorName(Element element) {
      return ParserUtil.getTextNodeVal(element);
   }

   UniqueValueGeneration getUniqueValueGeneration(Element element) throws MetaDataException {
      UniqueValueGeneration generation = new UniqueValueGeneration();
      NodeList nodes = element.getChildNodes();
      int i = 0;

      while (i < nodes.getLength()) {
         Node node = nodes.item(i);
         switch (node.getNodeType()) {
            case 1:
               Element nodeElement = (Element)node;
               if (nodeElement.getTagName().equals("generator-name")) {
                  String appName = this.getGeneratorName(nodeElement);
                  generation.setGeneratorName(appName);
               } else if (nodeElement.getTagName().equals("name-column")) {
                  String appName = this.getGeneratorName(nodeElement);
                  generation.setNameColumn(appName);
               } else if (nodeElement.getTagName().equals("generator-class")) {
                  String genClass = this.getGeneratorName(nodeElement);
                  generation.setGeneratorClass(genClass);
               } else if (nodeElement.getTagName().equals("instancespecific-seqgen")) {
                  String isEnabledValue = ParserUtil.getTextNodeVal(nodeElement);
                  if (isEnabledValue == null || !isEnabledValue.trim().equalsIgnoreCase("true") && !isEnabledValue.trim().equalsIgnoreCase("false")) {
                     String exceptionMsg = "Invalid value \""
                        + isEnabledValue
                        + "\" defined for <global-sequence-generator> attribute in UVG \""
                        + generation.getGeneratorName()
                        + "\". It has to be either 'true' or 'false'.";
                     throw new MetaDataException(exceptionMsg);
                  }

                  boolean isEnabled = Boolean.parseBoolean(isEnabledValue);
                  generation.setInstanceSpecificSequenceGenerator(isEnabled);
               }
            case 4:
            case 7:
            default:
               i++;
         }
      }

      return generation;
   }

   public static void main(String[] args) throws Exception {
      String fileName = args.length > 0 ? args[0] : "data-dictionary.xml";
      DocumentBuilder builder = SecurityUtil.getDocumentBuilder();
      Document document = builder.parse(new InputSource(fileName));
      DataDictionaryParser scanner = new DataDictionaryParser(document);
      scanner.parseDocument();
   }

   private void warning(String message) {
      if (this.developmentMode) {
         ConsoleOut.println(message);
      }

      LOGGER.warning(message);
   }

   private static Document getDocument(URL url) throws Exception {
      InputStream ddStream = url.openStream();
      Properties dbfFeatures = new Properties();
      dbfFeatures.put("http://xml.org/sax/features/validation", "true");
      DocumentBuilder documentbuilder = SecurityUtil.createDocumentBuilder(true, true, dbfFeatures);
      documentbuilder.setErrorHandler(new MetaDataErrorHandler());
      documentbuilder.setEntityResolver(new MetaDataEntityResolver());
      Document document = documentbuilder.parse(new InputSource(ddStream));
      ddStream.close();
      return document;
   }

   static Document getDocument(URL url, String ddXMLDir) throws Exception {
      InputStream ddStream = url.openStream();
      Properties dbfFeatures = new Properties();
      dbfFeatures.put("http://xml.org/sax/features/validation", "true");
      DocumentBuilder documentbuilder = SecurityUtil.createDocumentBuilder(true, true, dbfFeatures);
      documentbuilder.setErrorHandler(new MetaDataErrorHandler());
      MetaDataEntityResolver mder = new MetaDataEntityResolver();
      mder.setDDXMLDir(ddXMLDir);
      documentbuilder.setEntityResolver(mder);
      Document document = documentbuilder.parse(new InputSource(ddStream));
      ddStream.close();
      return document;
   }

   private static DataDictionary getDataDictionary(URL url, DataDictionary dataDictionary, String ddXMLDir, boolean collectValidationInfoForDDEditor) throws Exception {
      if (url.getFile().endsWith(".xml")) {
         InputStream ddStream = url.openStream();
         Properties dbfFeatures = new Properties();
         dbfFeatures.put("http://xml.org/sax/features/validation", "true");
         DocumentBuilder documentbuilder = SecurityUtil.createDocumentBuilder(true, true, dbfFeatures);
         documentbuilder.setErrorHandler(new MetaDataErrorHandler());
         MetaDataEntityResolver mder = new MetaDataEntityResolver();
         mder.setDDXMLDir(ddXMLDir);
         documentbuilder.setEntityResolver(mder);
         Document document = documentbuilder.parse(new InputSource(ddStream));
         DataDictionaryParser datadictionaryparser = new DataDictionaryParser(document, url.getFile(), collectValidationInfoForDDEditor);
         datadictionaryparser.parseDocument(dataDictionary);
         dataDictionary = datadictionaryparser.getDataDictionary();
      }

      return dataDictionary;
   }

   public static DataDictionary getDataDictionary(URL url) throws Exception {
      return getDataDictionary(url, false);
   }

   public static DataDictionary getDataDictionary(URL url, boolean collectValidationInfoForDDEditor) throws Exception {
      DataDictionary dataDictionary = null;
      if (!url.getFile().endsWith("dd-files.xml")) {
         dataDictionary = getDataDictionary(url, null, new File(url.getPath()).getParentFile().toString(), collectValidationInfoForDDEditor);
      } else {
         String ddFilePath = url.getPath();
         DataObject ddFilesDO = Xml2DoConverter.transform(url);
         String moduleDir = ddFilePath.substring(0, ddFilePath.lastIndexOf("/"));
         Iterator iterator = ddFilesDO.getRows("ConfFile");

         while (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            String urlStr = (String)row.get("URL");
            urlStr = moduleDir + "/" + urlStr;
            LOGGER.log(Level.INFO, " Going to parse DD in ::" + urlStr);
            URL tempUrl = new URL(URLDecoder.decode(new File(urlStr).toURI().toURL().toExternalForm(), "UTF-8"));
            dataDictionary = getDataDictionary(
               tempUrl, dataDictionary, new File(tempUrl.getPath()).getParentFile().toString(), collectValidationInfoForDDEditor
            );
         }
      }

      return dataDictionary;
   }

   public DDErrorInfo getErrorInfo() {
      return this.errorInfo;
   }

   public static DDErrorInfo getErrorInfo(File fileName, boolean enableDTDValidation) throws Exception {
      return getErrorInfo(fileName.toURI().toURL(), enableDTDValidation, null);
   }

   static DDErrorInfo getErrorInfo(URL dataDicFileURL, boolean enableDTDValidation, String ddXmlDir) throws Exception {
      DDErrorInfo info = null;
      DataDictionaryParser scanner = null;

      try {
         Document document = getDocument(dataDicFileURL, ddXmlDir);
         scanner = new DataDictionaryParser(document, enableDTDValidation);
         scanner.parseDocument(null);
         return scanner.getErrorInfo();
      } catch (SAXException var6) {
         info = new DDErrorInfo();
         info.addException(var6.getMessage(), null, "", "No suggestions");
         return info;
      }
   }

   protected static DataDictionaryParser getDDParserTestObject(Document document, String ddFilePath, boolean collectValidationInfoForDDEditor) {
      return new DataDictionaryParser(document, ddFilePath, collectValidationInfoForDDEditor, true);
   }
}
