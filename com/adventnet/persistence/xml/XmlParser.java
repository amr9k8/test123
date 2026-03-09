package com.adventnet.persistence.xml;

import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.ForeignKeyDefinition;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.UniqueValueGeneration;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.iam.security.SecurityUtil;
import com.adventnet.mfw.ConsoleOut;
import com.adventnet.persistence.ConcurrentStartupUtil;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.adventnet.persistence.internal.UniqueValueHolder;
import com.zoho.conf.Configuration;
import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.net.URLDecoder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Stack;
import java.util.StringTokenizer;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.parsers.SAXParserFactory;
import org.apache.commons.lang3.StringUtils;
import org.xml.sax.Attributes;
import org.xml.sax.ContentHandler;
import org.xml.sax.EntityResolver;
import org.xml.sax.ErrorHandler;
import org.xml.sax.InputSource;
import org.xml.sax.Locator;
import org.xml.sax.SAXException;
import org.xml.sax.SAXParseException;
import org.xml.sax.XMLReader;

public class XmlParser implements ContentHandler {
   private static final Logger LOGGER = Logger.getLogger(XmlParser.class.getName());
   private XMLReader parser;
   private boolean dumpUVH = true;
   private DataObject dataObject;
   private URL url = null;
   private Map userSpecifiedPatternVsValue;
   private Map generatedPatternVsActualPattern;
   private Map patternVsValue;
   private List patternList;
   private Stack parents = null;
   private Map patternVsTableName = null;
   private boolean useDVH = true;
   private boolean isRootElement = true;
   private List dvhRows = null;
   private Map tableNameVsRowList = null;
   private List rowList = null;
   private boolean developmentMode = Configuration.getString("development.mode", "false").equalsIgnoreCase("true");
   private Properties securityProperties = null;
   private String moduleName = null;
   private boolean handleEnDecryption;

   public void handleEnDecryption(boolean handleEnDecryption) {
      this.handleEnDecryption = handleEnDecryption;
   }

   protected XmlParser() {
   }

   protected XmlParser(boolean useDynamicValueHandlers) {
      this.useDVH = useDynamicValueHandlers;
   }

   private void addToPatternTableMap(String pattern, String tName, String cName) {
      this.patternVsTableName.put(pattern, tName + ":" + cName.toLowerCase());
   }

   @Override
   public void characters(char[] ch, int start, int end) throws SAXException {
   }

   @Override
   public void endPrefixMapping(String prefix) throws SAXException {
   }

   @Override
   public void ignorableWhitespace(char[] ch, int start, int length) throws SAXException {
   }

   @Override
   public void processingInstruction(String target, String data) throws SAXException {
   }

   @Override
   public void setDocumentLocator(Locator locator) {
   }

   @Override
   public void skippedEntity(String name) throws SAXException {
   }

   @Override
   public void startPrefixMapping(String prefix, String uri) throws SAXException {
   }

   @Override
   public void startDocument() throws SAXException {
      if (this.url != null) {
         LOGGER.log(Level.INFO, "Going to parse the XML :: [{0}]", this.url);
      }

      this.parents = new Stack();
      this.rowList = new ArrayList();
      this.patternVsTableName = new HashMap();
      this.patternVsValue = new HashMap(4);
      this.patternList = new ArrayList();
      this.dvhRows = new ArrayList();
      if (this.userSpecifiedPatternVsValue != null) {
         this.patternVsValue = new HashMap(this.userSpecifiedPatternVsValue);
      } else {
         this.userSpecifiedPatternVsValue = new HashMap(1);
      }

      this.tableNameVsRowList = new HashMap(2);
      this.generatedPatternVsActualPattern = new HashMap(4);
   }

   @Override
   public void startElement(String name, String localName, String qName, Attributes atts) throws SAXException {
      if (this.isRootElement) {
         LOGGER.fine("Root Element:" + qName + " is skipped");
         this.isRootElement = false;
      } else if (this.parents.size() > 0 && this.parents.peek() == null) {
         this.parents.push(null);
      } else {
         try {
            TableDefinition tableDef = MetaDataUtil.getTableDefinitionByName(qName);
            if (tableDef == null) {
               if (atts.getLength() > 0) {
                  this.warning("Invalid TableName [" + qName + "] specified");
               }
            } else {
               if (ConcurrentStartupUtil.isConcurrentModulePopulation()) {
                  String tableModule = tableDef.getModuleName();
                  if (this.moduleName == null) {
                     LOGGER.log(
                        Level.FINER,
                        "Module Name cannot be null when parallel module population is enabled. Acut {0} cur {1} table {2}",
                        new Object[]{this.moduleName, tableModule, tableDef.getTableName()}
                     );
                  } else if (!ConcurrentStartupUtil.isModuleCompleted(tableModule) && !tableModule.equalsIgnoreCase(this.moduleName)) {
                     throw new SAXException(
                        "Error while populating table [ "
                           + tableDef.getTableName()
                           + " ] entry of module [ "
                           + tableModule
                           + " ] via Concurrent Module Population. Since the module does not belong to current or previously completed module. Current module [ "
                           + this.moduleName
                           + " ]"
                     );
                  }
               }

               HashMap colvsvalue = new HashMap();

               for (int i = 0; i < atts.getLength(); i++) {
                  String cname = atts.getQName(i);
                  String value = atts.getValue(cname);
                  colvsvalue.put(cname.toLowerCase(Locale.ENGLISH), value);
               }

               XmlRowTransformer rowProcessInstance = DynamicValueHandlerRepositry.getRowTransformer(qName);
               Row row = null;
               if (null == rowProcessInstance) {
                  row = new Row(qName);
               } else {
                  row = rowProcessInstance.createRow(qName, atts);
                  if (null == row) {
                     this.parents.push(null);
                     return;
                  }

                  rowProcessInstance.setColumnNames(qName, colvsvalue);
                  String rowTableName = row.getTableName();
                  if (!qName.equals(rowTableName)) {
                     throw new SAXException(
                        "The row object of the table [" + rowTableName + "] is returned. It should be constructed for the table [" + qName + "]. "
                     );
                  }
               }

               boolean isDVHValueNull = false;
               List<String> columnNames = tableDef.getColumnNames();
               Iterator iterator = columnNames.iterator();
               int[] modifiedColIndices = row.getChangedColumnIndex();
               if (null != modifiedColIndices) {
                  Arrays.sort(modifiedColIndices);
               }

               int indexVal = 0;

               while (true) {
                  String columnName;
                  String unassignedUVHPattern;
                  while (true) {
                     if (!iterator.hasNext()) {
                        if (isDVHValueNull) {
                           this.dvhRows.add(row);
                        } else {
                           this.rowList.add(row);
                        }

                        this.parents.push(row);
                        this.addFKRefColumns(row, true);
                        if (isDVHValueNull) {
                           this.updateFKRefColumns(row);
                        }

                        List tempList = new ArrayList(1);
                        if (this.tableNameVsRowList.get(qName) != null) {
                           tempList = (List)this.tableNameVsRowList.get(qName);
                        }

                        tempList.add(row);
                        this.tableNameVsRowList.put(qName, tempList);
                        return;
                     }

                     indexVal++;
                     columnName = (String)iterator.next();
                     String columnValue = null;
                     String colNameinLC = columnName.toLowerCase(Locale.ENGLISH);
                     if (colvsvalue.containsKey(colNameinLC)) {
                        columnValue = (String)colvsvalue.get(colNameinLC);
                     }

                     ColumnDefinition colDef = tableDef.getColumnDefinitionByName(columnName);
                     if (this.handleEnDecryption && "SCHAR".equals(colDef.getDataType())) {
                        try {
                           columnValue = XmlDoUtil.decryptValue(columnValue);
                        } catch (Exception var24) {
                           LOGGER.log(Level.FINE, "Exception in decrypting value");
                        }
                     }

                     if (!StringUtils.isEmpty(columnValue) && colDef.isEncryptedColumn()) {
                        String errorInfo = "Data is from " + tableDef.getTableName() + "." + columnName;
                        LOGGER.log(Level.WARNING, "Static sensitive data found while parsing. {0}", errorInfo);
                     }

                     String dataType = colDef.getDataType();
                     UniqueValueGeneration uvg = colDef.getUniqueValueGeneration();
                     if (null == modifiedColIndices || Arrays.binarySearch(modifiedColIndices, indexVal) < 0) {
                        if (uvg != null) {
                           unassignedUVHPattern = null;
                           if (columnValue == null) {
                              if (uvg.getNameColumn() != null && colvsvalue.containsKey(uvg.getNameColumn().toLowerCase(Locale.ENGLISH))) {
                                 String uvgcolumnValue = (String)colvsvalue.get(uvg.getNameColumn().toLowerCase(Locale.ENGLISH));
                                 String uvhString = qName + ":" + colNameinLC + ":" + uvgcolumnValue;
                                 this.addToPatternTableMap(uvhString, qName, columnName);
                                 if (!this.setValue(row, columnName, uvhString)) {
                                    Object uvhValue = row.get(columnName);
                                    this.patternVsValue.put(uvhString, uvhValue);
                                    this.patternList.add(uvhString);
                                 }

                                 unassignedUVHPattern = uvhString;
                              }
                              break;
                           }

                           StringTokenizer tempValTok = new StringTokenizer(columnValue, ":");
                           if (tempValTok.countTokens() >= 2) {
                              if (this.patternVsValue.get(columnValue) == null) {
                                 this.patternVsValue.put(columnValue, row.get(columnName));
                                 this.patternList.add(columnValue);
                              }

                              this.addToPatternTableMap(columnValue, qName, columnName);
                              unassignedUVHPattern = columnValue;
                              break;
                           }

                           if (columnValue.startsWith("::")) {
                              String genPattern = qName + ":" + colNameinLC;
                              genPattern = genPattern + columnValue.substring(1);
                              if (this.patternVsValue.get(genPattern) == null) {
                                 this.patternVsValue.put(genPattern, row.get(columnName));
                                 this.patternList.add(genPattern);
                              }

                              this.addToPatternTableMap(genPattern, qName, columnName);
                              unassignedUVHPattern = genPattern;
                              break;
                           }

                           if (columnValue.toString().startsWith("UVH@")) {
                              throw new SAXException(
                                 "UVH is not given in specified pattern ["
                                    + columnValue
                                    + "] for column ["
                                    + columnName
                                    + "] for table ["
                                    + qName
                                    + "] in the url ["
                                    + this.url
                                    + "]"
                              );
                           }

                           try {
                              if (dataType.equals("BIGINT")) {
                                 row.set(columnName, new Long(columnValue));
                              } else {
                                 row.set(columnName, new Integer(columnValue));
                              }
                           } catch (Exception var27) {
                              unassignedUVHPattern = columnValue;
                              this.patternVsValue.put(columnValue, row.get(columnName));
                              this.patternList.add(columnValue);
                              this.addToPatternTableMap(columnName, qName, columnName);
                              if (this.url != null
                                 && !this.url.toString().endsWith("/conf-files.xml")
                                 && !this.url.toString().endsWith("/dd-files.xml")
                                 && !this.url.toString().endsWith("/module.xml")) {
                                 this.warning(
                                    "UVH is not given in specified pattern ["
                                       + columnValue
                                       + "] for column ["
                                       + columnName
                                       + "] for table ["
                                       + qName
                                       + "] in the url ["
                                       + this.url
                                       + "]"
                                 );
                              }
                              break;
                           }
                        } else {
                           unassignedUVHPattern = (String)(columnValue == null
                              ? null
                              : (this.useDVH ? this.getDynamicValue(qName, columnName, columnValue, this.tableNameVsRowList) : null));
                           if (unassignedUVHPattern != null) {
                              try {
                                 row.set(
                                    columnName,
                                    unassignedUVHPattern instanceof UniqueValueHolder
                                       ? unassignedUVHPattern
                                       : XmlDoUtil.convert(unassignedUVHPattern.toString(), dataType)
                                 );
                                 this.addGeneratedPatternVsActualPattern(row.getOriginalTableName(), columnName, unassignedUVHPattern, "DVH-" + columnValue);
                                 continue;
                              } catch (Exception var26) {
                              }
                           } else if (columnValue != null
                              && this.useDVH
                              && XmlDoUtil.checkIfDynamicValueGeneratorExists(qName + ":" + columnName)
                              && columnValue.trim().length() > 0) {
                              row.set(columnName, columnValue);
                              isDVHValueNull = true;
                              continue;
                           }

                           if (columnValue != null) {
                              if (columnValue.matches(".+:.+:.+")) {
                                 unassignedUVHPattern = (String)this.patternVsValue.get(columnValue);
                                 if (unassignedUVHPattern != null) {
                                    if (dataType.equals("INTEGER") && unassignedUVHPattern instanceof Long) {
                                       unassignedUVHPattern = new Integer(unassignedUVHPattern.toString());
                                    }

                                    row.set(columnName, unassignedUVHPattern);
                                    this.addGeneratedPatternVsActualPattern(
                                       row.getOriginalTableName(), columnName, this.patternVsValue.get(columnValue), columnValue
                                    );
                                    continue;
                                 }
                              }

                              try {
                                 row.set(columnName, XmlDoUtil.convert(columnValue, dataType));
                                 int index = tableDef.getColumnIndex(columnName);
                                 row.markAsDirty(index);
                              } catch (Exception var25) {
                                 row.set(columnName, columnValue);
                              }
                           }
                        }
                     }
                  }

                  if (unassignedUVHPattern != null) {
                     this.setValue(row, columnName, unassignedUVHPattern);
                  } else if (this.url != null
                     && !this.url.toString().endsWith("/conf-files.xml")
                     && !this.url.toString().endsWith("/dd-files.xml")
                     && !this.url.toString().endsWith("/module.xml")) {
                     this.warning("UVH Pattern is not specified for column [" + columnName + "] for table [" + qName + "] in the url [" + this.url + "]");
                  }
               }
            }
         } catch (DataAccessException var28) {
            var28.printStackTrace();
            SAXException saxExp = new SAXException(var28.getMessage());
            saxExp.initCause(var28);
            throw saxExp;
         } catch (MetaDataException var29) {
            var29.printStackTrace();
            SAXException saxExpx = new SAXException(var29.getMessage());
            saxExpx.initCause(var29);
            throw saxExpx;
         } catch (DynamicValueHandlingException var30) {
            var30.printStackTrace();
            SAXException saxExpxx = new SAXException(var30.getMessage());
            saxExpxx.initCause(var30);
            throw saxExpxx;
         }
      }
   }

   protected void addGeneratedPatternVsActualPattern(String tableName, String columnName, Object genValue, String actualPattern) {
      if (!(genValue instanceof UniqueValueHolder)) {
         String generatedPattern = tableName + ":" + columnName + ":" + genValue;
         if (!this.generatedPatternVsActualPattern.containsKey(generatedPattern)) {
            this.generatedPatternVsActualPattern.put(generatedPattern, actualPattern);
         }
      }
   }

   protected boolean setValue(Row row, String columnName, String pattern) throws DataAccessException, MetaDataException {
      ColumnDefinition cd = MetaDataUtil.getTableDefinitionByName(row.getTableName()).getColumnDefinitionByName(columnName);
      String dataType = cd.getDataType();
      boolean isValueSet = false;
      if (this.patternVsValue.get(pattern) != null) {
         Object value = this.patternVsValue.get(pattern);
         if (value instanceof Long && dataType.equals("INTEGER")) {
            value = new Integer(value.toString());
         }

         row.set(columnName, value);
         isValueSet = true;
      }

      try {
         if (!isValueSet) {
            DataObject uvhData = DataAccess.get("UVHValues", new Criteria(Column.getColumn("UVHValues", "PATTERN"), pattern, 0));
            int patternEntryCount = uvhData.size("UVHValues");
            if (patternEntryCount > 1) {
               LOGGER.log(Level.WARNING, "There are Duplicate patterns for same table ::" + row.getTableName() + ":::" + columnName + ":::" + pattern);
            }

            if (!uvhData.isEmpty()) {
               Row uvhRow = uvhData.getRow("UVHValues");
               Object value = uvhRow.get("GENVALUES");
               if (dataType.equals("INTEGER")) {
                  value = new Integer(value.toString());
               }

               row.set(columnName, value);
               this.patternVsValue.put(pattern, value);
               this.patternList.add(pattern);
               this.userSpecifiedPatternVsValue.put(pattern, value);
               isValueSet = true;
            }
         }
      } catch (Exception var11) {
         LOGGER.log(Level.INFO, "Exception occurred in setting value of the row - {0}", (Throwable)var11);
      }

      if (this.userSpecifiedPatternVsValue.containsKey(pattern)) {
         this.addGeneratedPatternVsActualPattern(row.getOriginalTableName(), columnName, this.userSpecifiedPatternVsValue.get(pattern), pattern);
      }

      return isValueSet;
   }

   @Override
   public void endElement(String uriName, String localName, String qName) throws SAXException {
      if (this.parents.size() > 0 && this.parents.peek() == null) {
         this.parents.pop();
      } else {
         if (!this.parents.empty()) {
            try {
               TableDefinition tableDef = MetaDataUtil.getTableDefinitionByName(qName);
               if (tableDef == null) {
                  return;
               }

               Row row = null;
               row = (Row)this.parents.pop();
               this.addFKRefColumns(row, false);
            } catch (Exception var6) {
               var6.printStackTrace();
               SAXException sax = new SAXException(var6.getMessage());
               sax.initCause(var6);
               throw sax;
            }
         }
      }
   }

   @Override
   public void endDocument() throws SAXException {
      try {
         for (int i = 0; i < this.rowList.size(); i++) {
            Row row = (Row)this.rowList.get(i);
            this.updateFKRefColumns(row);
            this.dataObject.addRow(row);
         }

         for (int i = 0; i < this.dvhRows.size(); i++) {
            Row row = (Row)this.dvhRows.get(i);
            this.updateFKRefColumns(row);
            this.updateDVHColumns(row);
         }

         this.addUVHToDataObject();
         LOGGER.log(Level.FINEST, " Final dataObject :: {0}", this.dataObject);
      } catch (DataAccessException var3) {
         var3.printStackTrace();
         SAXException saxExp = new SAXException(var3.getMessage());
         saxExp.initCause(var3);
         throw saxExp;
      } catch (MetaDataException var4) {
         var4.printStackTrace();
         SAXException saxExpx = new SAXException(var4.getMessage());
         saxExpx.initCause(var4);
         throw saxExpx;
      }
   }

   private void updateDVHColumns(Row curRow) throws MetaDataException, DataAccessException {
      String tableName = curRow.getTableName();
      TableDefinition tabDef = MetaDataUtil.getTableDefinitionByName(tableName);

      for (String columnName : tabDef.getColumnNames()) {
         if (this.useDVH && XmlDoUtil.checkIfDynamicValueGeneratorExists(tableName + ":" + columnName)) {
            Object columnValue = curRow.get(columnName);

            try {
               if (columnValue != null) {
                  columnValue = this.getDynamicValue(tableName, columnName, columnValue.toString(), this.tableNameVsRowList);
               }
            } catch (DynamicValueHandlingException var11) {
               var11.printStackTrace();
               MetaDataException me = new MetaDataException(var11.getMessage());
               me.initCause(var11.getCause());
               throw me;
            }

            if (columnValue != null) {
               try {
                  curRow.set(columnName, XmlDoUtil.convert(columnValue.toString(), curRow.getColumnType(columnName)));
               } catch (Exception var10) {
                  curRow.set(columnName, columnValue);
               }
            } else {
               try {
                  curRow.set(columnName, XmlDoUtil.convert((String)curRow.get(columnName), curRow.getColumnType(columnName)));
               } catch (Exception var12) {
               }
            }
         }
      }

      this.dataObject.addRow(curRow);
   }

   private void updateFKRefColumns(Row curRow) throws MetaDataException, DataAccessException {
      TableDefinition tabDef = MetaDataUtil.getTableDefinitionByName(curRow.getTableName());
      List fkList = tabDef.getForeignKeyList();
      if (fkList != null) {
         for (int i = 0; i < fkList.size(); i++) {
            ForeignKeyDefinition fkDef = (ForeignKeyDefinition)fkList.get(i);
            List localColNames = fkDef.getFkColumns();
            List parColNames = fkDef.getFkRefColumns();

            for (int k = 0; k < localColNames.size(); k++) {
               String parTableName = fkDef.getMasterTableName();
               String parColName = (String)parColNames.get(k);
               ColumnDefinition colDef = MetaDataUtil.getTableDefinitionByName(parTableName).getColumnDefinitionByName(parColName);
               if (colDef != null) {
                  if (colDef.getRootColumn() != null) {
                     colDef = colDef.getRootColumn();
                  }

                  parTableName = colDef.getTableName();
                  parColName = colDef.getColumnName();
                  String parColNameInLC = parColName.toLowerCase(Locale.ENGLISH);
                  UniqueValueGeneration uvg = colDef.getUniqueValueGeneration();
                  String columnName = (String)localColNames.get(k);
                  Object columnValue = curRow.get(columnName);
                  if (columnValue instanceof String) {
                     if (columnValue.toString().matches(".*:.*:.+")) {
                        if (columnValue.toString().startsWith("::")) {
                           columnValue = parTableName + ":" + parColNameInLC + columnValue.toString().substring(1);
                        }

                        this.setValue(curRow, columnName, columnValue.toString());
                     } else if (uvg != null && uvg.getNameColumn() != null) {
                        columnValue = parTableName + ":" + parColNameInLC + ":" + columnValue;
                        this.setValue(curRow, columnName, columnValue.toString());
                     } else if (uvg != null && this.patternVsValue.get(columnValue) != null) {
                        curRow.set(columnName, this.patternVsValue.get(columnValue.toString()));
                        this.addGeneratedPatternVsActualPattern(
                           curRow.getOriginalTableName(), columnName, this.patternVsValue.get(columnValue.toString()), columnValue.toString()
                        );
                     }
                  }
               }
            }
         }
      }
   }

   private void addFKRefColumns(Row curRow, boolean isStart) throws MetaDataException {
      String tableName = curRow.getTableName();
      if (isStart) {
         if (this.parents.size() == 1) {
            return;
         }

         List masterTableNames = MetaDataUtil.getMasterTableNames(tableName);
         List processedFK_list = new ArrayList();

         for (int j = 0; j < this.parents.size() - 1; j++) {
            Row rowFromStack = (Row)this.parents.get(j);
            String parTableName = rowFromStack.getTableName();
            if (masterTableNames.contains(parTableName)) {
               List fkList = MetaDataUtil.getForeignKeys(parTableName, tableName);

               for (int l = 0; fkList != null && l < fkList.size(); l++) {
                  List parentTableColList = new ArrayList();
                  parentTableColList.add(parTableName);
                  ForeignKeyDefinition fkDef = (ForeignKeyDefinition)fkList.get(l);
                  List parColNames = fkDef.getFkRefColumns();
                  parentTableColList.addAll(parColNames);
                  List localColNames = fkDef.getFkColumns();

                  for (int k = 0; k < parColNames.size(); k++) {
                     Object value = curRow.get((String)localColNames.get(k));
                     if ("$NULL$".equals(value)) {
                        curRow.set((String)localColNames.get(k), null);
                     } else if (value != null && value.toString().startsWith("UVH@")) {
                        if (this.patternVsValue.get(value) != null) {
                           Object parentValue = rowFromStack.get((String)parColNames.get(k));
                           curRow.set((String)localColNames.get(k), parentValue);
                           Object parentPattern = parTableName + ":" + parColNames.get(k) + ":" + parentValue;
                           Object actualPattern = this.generatedPatternVsActualPattern.get(parentPattern);
                           if (actualPattern != null) {
                              this.addGeneratedPatternVsActualPattern(
                                 curRow.getOriginalTableName(), (String)localColNames.get(k), parentValue, "parent-" + parentPattern
                              );
                           }
                        }
                     } else if (value != null && (!(value instanceof String) || value.toString().length() != 0)) {
                        String pattern = value.toString();
                        if (value instanceof String && pattern.matches(".+:.+:.+")) {
                           if (this.patternVsValue.get(value) != null) {
                              curRow.set((String)localColNames.get(k), this.patternVsValue.get(value));
                              this.addGeneratedPatternVsActualPattern(
                                 curRow.getOriginalTableName(), (String)localColNames.get(k), this.patternVsValue.get(pattern), pattern
                              );
                           }
                        } else if (value instanceof String && pattern.startsWith("::")) {
                           pattern = parTableName + ":" + parColNames.get(k).toString().toLowerCase(Locale.ENGLISH) + pattern.substring(1);
                           if (this.patternVsValue.get(pattern) != null) {
                              curRow.set((String)localColNames.get(k), this.patternVsValue.get(pattern));
                              this.addGeneratedPatternVsActualPattern(
                                 curRow.getOriginalTableName(), (String)localColNames.get(k), this.patternVsValue.get(pattern), pattern
                              );
                           } else {
                              curRow.set((String)localColNames.get(k), pattern);
                           }
                        } else if (value.toString().trim().length() > 0) {
                           ColumnDefinition colDef = MetaDataUtil.getTableDefinitionByName(tableName).getColumnDefinitionByName((String)localColNames.get(k));
                           if (colDef.getRootColumn() != null) {
                              ColumnDefinition parColDef = colDef.getRootColumn();
                              UniqueValueGeneration uvg = parColDef.getUniqueValueGeneration();
                              if (uvg != null && uvg.getNameColumn() != null) {
                                 continue;
                              }
                           }

                           if (!this.useDVH || !XmlDoUtil.checkIfDynamicValueGeneratorExists(tableName + ":" + (String)localColNames.get(k))) {
                              try {
                                 XmlDoUtil.convert(value.toString(), colDef.getDataType());
                              } catch (Exception var22) {
                                 LOGGER.log(
                                    Level.FINE,
                                    "WARNING: Problem while converting value {0} to column datatype {1} - This is harmless",
                                    new Object[]{value.toString(), colDef.getDataType()}
                                 );
                                 Object parentValue = rowFromStack.get((String)parColNames.get(k));
                                 curRow.set((String)localColNames.get(k), parentValue);
                                 Object parentPattern = parTableName + ":" + parColNames.get(k) + ":" + parentValue;
                                 Object actualPattern = this.generatedPatternVsActualPattern.get(parentPattern);
                                 if (actualPattern != null) {
                                    this.addGeneratedPatternVsActualPattern(
                                       curRow.getOriginalTableName(), (String)localColNames.get(k), parentValue, "parent-" + parentPattern
                                    );
                                 }
                              }
                           }
                        }
                     } else if (!processedFK_list.contains(parentTableColList)) {
                        Object parentValue = rowFromStack.get((String)parColNames.get(k));
                        curRow.set((String)localColNames.get(k), parentValue);
                        Object parentPattern = parTableName + ":" + parColNames.get(k) + ":" + parentValue;
                        Object actualPattern = this.generatedPatternVsActualPattern.get(parentPattern);
                        if (actualPattern != null) {
                           this.addGeneratedPatternVsActualPattern(
                              curRow.getOriginalTableName(), (String)localColNames.get(k), parentValue, "parent-" + parentPattern
                           );
                        }
                     }
                  }

                  processedFK_list.add(parentTableColList);
               }
            } else if (MetaDataUtil.getTableDefinitionByName(parTableName).hasBDFK()) {
               List fkList = MetaDataUtil.getForeignKeys(parTableName, tableName);

               for (int l = 0; fkList != null && l < fkList.size(); l++) {
                  List parentTableColList = new ArrayList();
                  parentTableColList.add(parTableName);
                  ForeignKeyDefinition fkDef = (ForeignKeyDefinition)fkList.get(l);
                  List parColNames = fkDef.getFkColumns();
                  parentTableColList.addAll(parColNames);
                  List localColNames = fkDef.getFkRefColumns();

                  for (int kx = 0; kx < parColNames.size(); kx++) {
                     Object value = curRow.get((String)localColNames.get(kx));
                     Object parentValue = rowFromStack.get((String)parColNames.get(kx));
                     if (parentValue != null) {
                        if (parentValue instanceof String && parentValue.toString().matches(".+:.+:.+")) {
                           if (this.patternVsValue.get(value) == null) {
                              continue;
                           }

                           rowFromStack.set((String)parColNames.get(kx), this.patternVsValue.get(parentValue));
                           parentValue = this.patternVsValue.get(parentValue);
                        }

                        if (value != null && value instanceof UniqueValueHolder) {
                           curRow.set((String)localColNames.get(kx), parentValue);
                        } else if ((value == null || value instanceof String && value.toString().length() == 0)
                           && !processedFK_list.contains(parentTableColList)) {
                           curRow.set((String)localColNames.get(kx), parentValue);
                        }
                     }
                  }

                  processedFK_list.add(parentTableColList);
               }
            }
         }
      } else {
         List slaveTableNames = MetaDataUtil.getSlaveTableNames(tableName);

         for (int jx = 0; jx < this.parents.size(); jx++) {
            Row rowFromStack = (Row)this.parents.get(jx);
            String childTableName = rowFromStack.getTableName();
            if (slaveTableNames.contains(childTableName)) {
               List slaveTableFKList = MetaDataUtil.getForeignKeys(childTableName, tableName);

               for (int l = 0; slaveTableFKList != null && l < slaveTableFKList.size(); l++) {
                  ForeignKeyDefinition slaveTableFKDef = (ForeignKeyDefinition)slaveTableFKList.get(l);
                  List parColNames = slaveTableFKDef.getFkRefColumns();
                  List localColNames = slaveTableFKDef.getFkColumns();

                  for (int kxx = 0; kxx < parColNames.size(); kxx++) {
                     Object value = rowFromStack.get((String)localColNames.get(kxx));
                     if (value != null && value.toString().startsWith("UVH@")) {
                        if (this.patternVsValue.get(value) != null) {
                           rowFromStack.set((String)localColNames.get(kxx), curRow.get((String)parColNames.get(kxx)));
                        }
                     } else if (value != null && (!(value instanceof String) || value.toString().length() != 0)) {
                        String pattern = value.toString();
                        if (value instanceof String && pattern.matches(".+:.+:.+")) {
                           if (this.patternVsValue.get(value) != null) {
                              rowFromStack.set((String)localColNames.get(kxx), this.patternVsValue.get(value));
                              this.addGeneratedPatternVsActualPattern(
                                 rowFromStack.getOriginalTableName(), (String)localColNames.get(kxx), this.patternVsValue.get(pattern), pattern
                              );
                           }
                        } else if (value instanceof String && pattern.startsWith("::")) {
                           pattern = childTableName + ":" + localColNames.get(kxx).toString().toLowerCase(Locale.ENGLISH) + pattern.substring(1);
                           if (this.patternVsValue.get(pattern) != null) {
                              rowFromStack.set((String)localColNames.get(kxx), this.patternVsValue.get(pattern));
                              this.addGeneratedPatternVsActualPattern(
                                 rowFromStack.getOriginalTableName(), (String)localColNames.get(kxx), this.patternVsValue.get(pattern), pattern
                              );
                           } else {
                              rowFromStack.set((String)localColNames.get(kxx), pattern);
                           }
                        }
                     } else {
                        rowFromStack.set((String)localColNames.get(kxx), curRow.get((String)parColNames.get(kxx)));
                     }
                  }
               }
            }
         }
      }
   }

   private void addUVHToDataObject() throws DataAccessException {
      if (this.patternVsValue != null && this.patternVsValue.size() > 0) {
         Iterator iter = this.patternList.iterator();
         Object fileID = this.getFileID();
         if (fileID != null) {
            while (iter.hasNext()) {
               String pattern = (String)iter.next();
               Object value = this.patternVsValue.get(pattern);
               if (value != null && this.userSpecifiedPatternVsValue.get(pattern) == null) {
                  String[] tableColumn = ((String)this.patternVsTableName.get(pattern)).split(":");
                  Row uvhRow = new Row("UVHValues");
                  uvhRow.set(2, fileID);
                  uvhRow.set(3, pattern);
                  uvhRow.set(4, value);
                  uvhRow.set(5, tableColumn[0]);
                  uvhRow.set(6, tableColumn[1]);
                  this.dataObject.addRow(uvhRow);
               }
            }
         }
      }
   }

   private Object getFileID() throws DataAccessException {
      Object id = null;

      try {
         Table confFile = Table.getTable("ConfFile");
         SelectQuery sq = new SelectQueryImpl(confFile);
         Column fileID = Column.getColumn("ConfFile", "FILEID");
         Column urlCol = Column.getColumn("ConfFile", "URL");
         String urlStr = this.url.toString();
         urlStr = "*" + urlStr.substring(urlStr.lastIndexOf("/conf/"));
         Criteria urlCr = new Criteria(urlCol, urlStr, 2);
         sq.addSelectColumn(fileID);
         sq.setCriteria(urlCr);
         DataObject dao = DataAccess.get(sq);
         id = (Long)dao.getFirstValue("ConfFile", "FILEID");
      } catch (Exception var9) {
         id = null;
      }

      if (id == null && this.dumpUVH && this.url != null) {
         Row confFileRow = new Row("ConfFile");
         confFileRow.set("URL", this.url.toString());
         this.dataObject.addRow(confFileRow);
         id = confFileRow.get("FILEID");
      }

      return id;
   }

   private Object getDynamicValue(String tableName, String columnName, String columnValue) throws DynamicValueHandlingException, MetaDataException, DataAccessException {
      return this.getDynamicValue(tableName, columnName, columnValue, null);
   }

   Object getDynamicValue(String tableName, String columnName, String columnValue, Map tbNameVsRowList) throws DynamicValueHandlingException, MetaDataException, DataAccessException {
      Object returnValue = null;
      Object temp = DynamicValueHandlerRepositry.dynamicHandlers.get(tableName + ":" + columnName);
      if (temp != null) {
         DVHandlerTemplate dvTemplate = (DVHandlerTemplate)temp;
         DynamicValueHandler handler = dvTemplate.getDynamicValueHandler();
         if (handler != null) {
            returnValue = handler.getColumnValue(dvTemplate.getTableName(), dvTemplate.getColumnName(), dvTemplate.getConfiguredAttributes(), columnValue);
            if (returnValue == null && tbNameVsRowList != null && dvTemplate.getConfiguredAttributes() != null) {
               String refTbName = dvTemplate.getConfiguredAttributes().getProperty("referred-table");
               List tempList = (List)tbNameVsRowList.get(refTbName);
               if (tempList == null) {
                  return null;
               }

               DataObject tempDO = new WritableDataObject();

               for (int i = 0; i < tempList.size(); i++) {
                  tempDO.addRow((Row)tempList.get(i));
               }

               try {
                  handler.set(tempDO);
                  returnValue = handler.getColumnValue(dvTemplate.getTableName(), dvTemplate.getColumnName(), dvTemplate.getConfiguredAttributes(), columnValue);
               } finally {
                  handler.set(null);
               }
            }
         }
      }

      LOGGER.log(Level.FINEST, " dynamic column value :: {0}", returnValue);
      return returnValue;
   }

   DataObject transform(String fileName) throws SAXException, IOException, DataAccessException {
      this.url = new URL(URLDecoder.decode(new File(fileName).toURI().toURL().toExternalForm(), "UTF-8"));
      return this.transform(this.url);
   }

   DataObject transform(String fileName, Properties featureProperties) throws SAXException, IOException, DataAccessException {
      this.url = new URL(URLDecoder.decode(new File(fileName).toURI().toURL().toExternalForm(), "UTF-8"));
      return this.transform(this.url, featureProperties);
   }

   DataObject transform(URL url, Map userSpecifiedPatternVsValue, boolean dumpUVH) throws SAXException, IOException, DataAccessException {
      this.userSpecifiedPatternVsValue = userSpecifiedPatternVsValue;
      this.dumpUVH = dumpUVH;
      return this.transform(url);
   }

   Map<String, String> getPatterns(List<URL> urls, Map userSpecifiedPatternVsValue, boolean dumpUVH) throws SAXException, IOException, DataAccessException {
      this.userSpecifiedPatternVsValue = userSpecifiedPatternVsValue;
      this.dumpUVH = dumpUVH;
      Map<String, String> generatedPatternsVsDefinedPatterns = null;

      for (URL url : urls) {
         if (generatedPatternsVsDefinedPatterns == null) {
            generatedPatternsVsDefinedPatterns = this.getPatterns(url);
         } else {
            generatedPatternsVsDefinedPatterns.putAll(this.getPatterns(url));
         }
      }

      return generatedPatternsVsDefinedPatterns;
   }

   DataObject transform(URL url, Map userSpecifiedPatternVsValue, boolean dumpUVH, String moduleName) throws SAXException, IOException, DataAccessException {
      this.userSpecifiedPatternVsValue = userSpecifiedPatternVsValue;
      this.dumpUVH = dumpUVH;
      this.moduleName = moduleName;
      return this.transform(url);
   }

   DataObject transform(InputSource input) throws SAXException, IOException, DataAccessException {
      return this.transform(input, null);
   }

   DataObject transform(InputSource input, URL url, Map userSpecifiedPatternVsValue, boolean dumpUVH) throws SAXException, IOException, DataAccessException {
      this.dumpUVH = dumpUVH;
      this.userSpecifiedPatternVsValue = userSpecifiedPatternVsValue;
      this.url = url;
      return this.parse(input, this, this.securityProperties);
   }

   DataObject transform(InputSource input, Properties securityProperties) throws SAXException, IOException, DataAccessException {
      String systemId = input.getSystemId();
      this.securityProperties = securityProperties;
      URL inputURL = null;
      if (systemId != null) {
         inputURL = new URL(URLDecoder.decode(new File(systemId).toURI().toURL().toExternalForm(), "UTF-8"));
      }

      return this.transform(input, inputURL, null, false);
   }

   DataObject transform(URL url) throws SAXException, IOException, DataAccessException {
      this.url = url;
      return this.parse(new InputSource(url.toExternalForm()), this, null);
   }

   Map<String, String> getPatterns(URL url) throws SAXException, IOException, DataAccessException {
      this.url = url;
      return this.getPatterns(new InputSource(url.toExternalForm()), this);
   }

   private Map<String, String> getPatterns(InputSource input, XmlParser recognizer) throws SAXException, IOException, DataAccessException {
      this.dataObject = DataAccess.constructDataObject();
      SAXParserFactory factory = SAXParserFactory.newInstance();
      factory.setValidating(false);
      factory.setNamespaceAware(false);

      try {
         this.parser = factory.newSAXParser().getXMLReader();
      } catch (ParserConfigurationException var6) {
         SAXException sax = new SAXException(var6.getMessage());
         sax.initCause(var6);
         throw sax;
      }

      this.parser.setContentHandler(recognizer);
      this.parser.setErrorHandler(recognizer.getDefaultErrorHandler());
      this.parser.setEntityResolver(recognizer.getDefaultEntityResolver());
      this.parser.parse(input);
      return this.generatedPatternVsActualPattern;
   }

   DataObject transform(URL url, Properties securityProperties) throws SAXException, IOException, DataAccessException {
      this.url = url;
      return this.parse(new InputSource(url.toExternalForm()), this, securityProperties);
   }

   private DataObject parse(InputSource input, XmlParser recognizer, Properties securityProperties) throws SAXException, IOException, DataAccessException {
      this.dataObject = DataAccess.constructDataObject();
      this.parser = SecurityUtil.getSAXXMLReader(true, true, securityProperties);
      this.parser.setContentHandler(recognizer);
      this.parser.setEntityResolver(recognizer.getDefaultEntityResolver());
      this.parser.setErrorHandler(recognizer.getDefaultErrorHandler());
      this.parser.parse(input);
      return this.dataObject;
   }

   protected ErrorHandler getDefaultErrorHandler() {
      return new ErrorHandler() {
         @Override
         public void error(SAXParseException ex) throws SAXException {
            throw ex;
         }

         @Override
         public void fatalError(SAXParseException ex) throws SAXException {
            throw ex;
         }

         @Override
         public void warning(SAXParseException ex) throws SAXException {
         }
      };
   }

   protected EntityResolver getDefaultEntityResolver() {
      return new EntityResolver() {
         @Override
         public InputSource resolveEntity(String publicId, String systemId) throws SAXException {
            XmlParser.LOGGER.log(Level.FINE, "xml parser,Entered resolveEntity :: publicId :: [{0}], systemId :: [{1}]", new Object[]{publicId, systemId});
            if (publicId != null) {
               throw new SAXException("Trying to parse a PUBLIC entity");
            } else if (systemId == null) {
               throw new SAXException("SystemID cannot be [null]");
            } else if (systemId.indexOf("http:") >= 0) {
               throw new SAXException("Invalid Entity ::[" + systemId + "]");
            } else if (!systemId.endsWith(".xml")) {
               throw new SAXException(" URL :: [" + systemId + "] is not an xml file");
            } else {
               return null;
            }
         }
      };
   }

   private void warning(String message) {
      if (this.developmentMode) {
         ConsoleOut.println(message);
      }

      LOGGER.warning(message);
   }
}
