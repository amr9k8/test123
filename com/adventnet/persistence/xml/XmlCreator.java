package com.adventnet.persistence.xml;

import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.ForeignKeyColumnDefinition;
import com.adventnet.db.persistence.metadata.ForeignKeyDefinition;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.UniqueValueGeneration;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.PersistenceUtil;
import com.adventnet.persistence.Row;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import org.w3c.dom.DOMException;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

class XmlCreator {
   private static final String CLASS_NAME = XmlCreator.class.getName();
   private static final Logger LOGGER = Logger.getLogger(CLASS_NAME);
   private DataObject data;
   private Document doc;
   private HashMap uvgKeyMap = new HashMap();
   private HashMap rowVsElement = new HashMap();
   private ArrayList groupingTagList = new ArrayList();
   private Element rootElement;
   private boolean carryOverGeneratedValues;
   private boolean handleEnDecryption;
   private Map uvhMap = null;
   private boolean useDVH = true;
   static DOMHandler domHandler = new DOMHandler();

   public boolean isCarryOverGeneratedValues() {
      return this.carryOverGeneratedValues;
   }

   public void handleEnDecryption(boolean handleEnDecryption) {
      this.handleEnDecryption = handleEnDecryption;
   }

   public void setCarryOverGeneratedValues(boolean v) {
      this.carryOverGeneratedValues = v;
   }

   public void setUVHMap(Map m) {
      this.uvhMap = m;
   }

   public void setUseDVH(boolean useDVH) {
      this.useDVH = useDVH;
   }

   Element createElement(DataObject data, ParentChildrenMap pcm) throws DOMException, DataAccessException, MetaDataException, DynamicValueHandlingException, ParserConfigurationException {
      try {
         LOGGER.entering(CLASS_NAME, "createElement", new Object[]{data, pcm});
         this.data = data;
         this.fillUvgKeyMap(data);
         this.doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().newDocument();
         this.rootElement = this.doc.createElement(pcm.getElementName());
         LOGGER.log(Level.FINEST, "Root element:{0}", this.rootElement);
         ArrayList elements = new ArrayList();
         elements.add(this.rootElement);
         this.handleChildPcms(elements, pcm.getChildPCMs());
         LOGGER.exiting(CLASS_NAME, "createElement", this.rootElement);
         return this.rootElement;
      } catch (DOMException var4) {
         var4.printStackTrace();
         throw var4;
      } catch (MetaDataException var5) {
         var5.printStackTrace();
         throw var5;
      } catch (DataAccessException var6) {
         var6.printStackTrace();
         throw var6;
      } catch (DynamicValueHandlingException var7) {
         var7.printStackTrace();
         throw var7;
      } catch (ParserConfigurationException var8) {
         var8.printStackTrace();
         throw var8;
      } catch (Exception var9) {
         var9.printStackTrace();
         throw new RuntimeException(var9);
      }
   }

   void handleChildPcms(ArrayList elements, List childPcms) throws DOMException, DataAccessException, MetaDataException, DynamicValueHandlingException {
      try {
         LOGGER.entering(CLASS_NAME, "handleChildPcms", new Object[]{elements, childPcms});
         if (childPcms != null) {
            for (ParentChildrenMap pcm : childPcms) {
               ArrayList newElements = new ArrayList();
               String tableName = pcm.getElementName();
               if (pcm.isGroupingTag()) {
                  this.groupingTagList.add(tableName);
                  Element childElement = domHandler.createElement(this.doc, tableName);

                  for (Element parentElement : elements) {
                     Element newElement = (Element)childElement.cloneNode(false);
                     parentElement.appendChild(newElement);
                     newElements.add(newElement);
                  }

                  this.handleChildPcms(newElements, pcm.getChildPCMs());
                  this.removeElementsIfNoChild(newElements);
               } else {
                  Iterator rowIterator = this.data.getRows(tableName);
                  if (pcm.getUseCaseType() == 1) {
                     Element rootElement = (Element)elements.get(0);
                     String masterTableName = pcm.getMasterTableName();
                     LOGGER.log(Level.FINEST, "{0} added to root", tableName);
                     LOGGER.log(Level.FINEST, "masterTableName:{0}", masterTableName);
                     LOGGER.log(Level.FINEST, "isSingleFKNonPK:{0}", pcm.isSingleFKNonPK());

                     while (rowIterator.hasNext()) {
                        Row row = (Row)rowIterator.next();
                        Element childElement = this.getElement(row, masterTableName, pcm.isBdfk());
                        rootElement.appendChild(childElement);
                        newElements.add(childElement);
                        this.rowVsElement.put(row, childElement);
                     }

                     this.handleChildPcms(newElements, pcm.getChildPCMs());
                  } else {
                     String masterTableName = pcm.getMasterTableName();
                     Element parentElement = (Element)elements.get(0);
                     String parentTableName = parentElement.getTagName();
                     boolean isParentGroupTag = false;
                     String groupTagName = null;
                     LOGGER.log(Level.FINEST, "ParentElement:{0}", parentElement);
                     LOGGER.log(Level.FINEST, "Grouping tag list:{0}", this.groupingTagList);
                     LOGGER.log(Level.FINEST, "rowVsElement:{0}", this.rowVsElement);
                     if (this.groupingTagList.contains(parentElement.getTagName())) {
                        isParentGroupTag = true;
                        groupTagName = parentElement.getTagName();
                        parentTableName = parentElement.getParentNode().getNodeName();
                     }

                     LOGGER.log(Level.FINEST, "ParentTableName:{0}", parentTableName);

                     while (rowIterator.hasNext()) {
                        Row childRow = (Row)rowIterator.next();
                        LOGGER.log(Level.FINEST, "child row:{0}", childRow);
                        ArrayList tableNames = new ArrayList();
                        tableNames.add(childRow.getTableName());
                        if (masterTableName != null && !parentTableName.equals(masterTableName)) {
                           tableNames.add(masterTableName);
                        }

                        tableNames.add(parentTableName);
                        DataObject subObject = this.data.getDataObject(PersistenceUtil.sortTables(tableNames), childRow);
                        LOGGER.log(Level.FINEST, "DataObject:{0}", this.data);
                        LOGGER.log(Level.FINEST, "ParentTableName:{0}", parentTableName);
                        LOGGER.log(Level.FINEST, "MasterTableName:{0}", masterTableName);
                        LOGGER.log(Level.FINEST, "TableNames:{0}", tableNames);
                        LOGGER.log(Level.FINEST, "child row:{0}", childRow);
                        LOGGER.log(Level.FINEST, "subObject:{0}", subObject);
                        Iterator parentRowIterator = subObject.getRows(parentTableName);
                        boolean parentHasRow = parentRowIterator.hasNext();
                        LOGGER.log(Level.FINEST, "{0} has rows:{1}", new Object[]{parentTableName, parentHasRow});
                        if (!parentHasRow) {
                           parentRowIterator = subObject.getRows(masterTableName);
                           parentHasRow = parentRowIterator.hasNext();
                           LOGGER.log(Level.FINEST, "{0} has rows:{1}", new Object[]{masterTableName, parentHasRow});
                           if (!parentHasRow) {
                              Element childElement = this.getElement(childRow, masterTableName, pcm.isBdfk());
                              this.rootElement.appendChild(childElement);
                              newElements.add(childElement);
                              this.rowVsElement.put(childRow, childElement);
                              continue;
                           }
                        }

                        parentElement = (Element)this.rowVsElement.get((Row)parentRowIterator.next());
                        if (parentElement == null) {
                           Element childElement = this.getElement(childRow, masterTableName, pcm.isBdfk());
                           this.rootElement.appendChild(childElement);
                           newElements.add(childElement);
                           this.rowVsElement.put(childRow, childElement);
                        } else {
                           LOGGER.log(Level.FINEST, "ParentElement:{0}", parentElement);
                           if (isParentGroupTag) {
                              LOGGER.finest("isParentGroupTag:true");
                              NodeList nodeList = parentElement.getElementsByTagName(groupTagName);
                              parentElement = (Element)nodeList.item(0);
                           }

                           LOGGER.log(Level.FINEST, "ParentElement:{0}", parentElement);
                           HashMap columnvsValue = this.getColumnListToBeAdded(childRow, masterTableName, pcm.isSingleFKNonPK());
                           Element newElement = domHandler.createElement(this.doc, childRow.getTableName());
                           this.setColumnValue(newElement, columnvsValue, tableName);
                           LOGGER.log(Level.FINEST, "NewElement:{0}", newElement);
                           parentElement.appendChild(newElement);
                           this.rowVsElement.put(childRow, newElement);
                           newElements.add(newElement);
                        }
                     }

                     this.handleChildPcms(newElements, pcm.getChildPCMs());
                  }
               }
            }
         }
      } catch (DOMException var20) {
         var20.printStackTrace();
         throw var20;
      } catch (MetaDataException var21) {
         var21.printStackTrace();
         throw var21;
      } catch (DataAccessException var22) {
         var22.printStackTrace();
         throw var22;
      } catch (DynamicValueHandlingException var23) {
         var23.printStackTrace();
         throw var23;
      } catch (Exception var24) {
         var24.printStackTrace();
         throw new RuntimeException(var24);
      }
   }

   private void setColumnValue(Element colEl, Map columnVsValue, String tableName) throws MetaDataException {
      XmlRowTransformer rowProcessInstance = DynamicValueHandlerRepositry.getRowTransformer(tableName);
      if (rowProcessInstance != null) {
         rowProcessInstance.setDisplayNames(tableName, columnVsValue);
      }

      for (String columnName : columnVsValue.keySet()) {
         String columnValue = (String)columnVsValue.get(columnName);
         colEl.setAttribute(columnName.toLowerCase(Locale.ENGLISH), columnValue);
      }
   }

   private String getValue(ColumnDefinition colDef, String colValue) throws InstantiationException, IllegalAccessException, ClassNotFoundException {
      return this.handleEnDecryption && "SCHAR".equals(colDef.getDataType()) ? XmlDoUtil.encryptValue(colValue) : colValue;
   }

   ArrayList getUniqueValueGeneratedKeys(String tableName) throws MetaDataException {
      try {
         ArrayList uvgKeys = new ArrayList();
         TableDefinition tableDef = MetaDataUtil.getTableDefinitionByName(tableName);

         for (ColumnDefinition columnDef : tableDef.getColumnList()) {
            if (columnDef.getUniqueValueGeneration() != null) {
               uvgKeys.add(columnDef.getColumnName());
            }
         }

         return uvgKeys;
      } catch (MetaDataException var6) {
         var6.printStackTrace();
         throw var6;
      } catch (Exception var7) {
         var7.printStackTrace();
         throw new RuntimeException(var7);
      }
   }

   Element getElement(Row row, String masterTableName, boolean bdfk) throws DOMException, MetaDataException, DynamicValueHandlingException {
      LOGGER.entering(CLASS_NAME, "getElementName", new Object[]{row, masterTableName, bdfk});
      String tableName = row.getTableName();
      TableDefinition tableDef = MetaDataUtil.getTableDefinitionByName(tableName);
      List pkColumns = tableDef.getPrimaryKey().getColumnList();
      List columnNames = null;

      try {
         columnNames = (List)((ArrayList)tableDef.getColumnNames()).clone();
      } catch (Exception var25) {
         throw new RuntimeException(var25);
      }

      try {
         Element element = domHandler.createElement(this.doc, tableName);
         HashMap colVsvalue = new HashMap();
         if (this.useDVH) {
            DynamicValueHandlerUtil util = new DynamicValueHandlerUtil();
            HashMap dynamicValues = util.getDynamicValues(tableName, columnNames, row, this.data);

            for (String columnName : dynamicValues.keySet()) {
               String columnValue = (String)dynamicValues.get(columnName);
               if (columnValue == null) {
                  columnNames.remove(columnName);
               } else {
                  ColumnDefinition colDef = tableDef.getColumnDefinitionByName(columnName);
                  colVsvalue.put(columnName, this.getValue(colDef, columnValue));
                  columnNames.remove(columnName);
               }
            }
         }

         List fkList = tableDef.getForeignKeyList();
         if (fkList != null) {
            for (ForeignKeyDefinition fkDef : fkList) {
               boolean isParent = false;
               if (bdfk && fkDef.getMasterTableName().equals(masterTableName)) {
                  isParent = true;
                  LOGGER.log(Level.FINEST, "isParent:{0}", isParent);
                  LOGGER.log(Level.FINEST, "masterTableName:{0}", masterTableName);
               }

               for (ForeignKeyColumnDefinition fkColumnDef : fkDef.getForeignKeyColumns()) {
                  String fkColumn = fkColumnDef.getLocalColumnDefinition().getColumnName();
                  LOGGER.log(Level.FINEST, "ForeignKeyColumn:{0}", fkColumn);
                  String fkRefColumnName = fkColumnDef.getReferencedColumnDefinition().getColumnName().toLowerCase();
                  String uvgKeyString = fkDef.getMasterTableName() + ":" + fkRefColumnName + ":" + row.get(fkColumn);
                  LOGGER.log(Level.FINEST, "Search string:{0}", uvgKeyString);
                  LOGGER.log(Level.FINEST, "uvgKeyMap:{0}", this.uvgKeyMap);
                  if (this.uvgKeyMap.containsKey(uvgKeyString) && columnNames.contains(fkColumn)) {
                     LOGGER.log(Level.FINEST, "uvgKeyMap contains {0}", uvgKeyString);
                     Object realValue = row.get(fkColumn);
                     String template = tableName + ":" + fkColumn.toLowerCase();
                     String key = template + ":" + realValue;
                     String fkColumnValue = template + ":" + row.get(fkColumn);
                     fkColumnValue = (String)this.uvgKeyMap.get(key);
                     ColumnDefinition colDef = tableDef.getColumnDefinitionByName(fkColumn);
                     colVsvalue.put(colDef.getColumnName(), this.getValue(colDef, fkColumnValue));
                     this.updateUvgKeyMap(key, template, fkColumnValue, realValue);
                     LOGGER.log(Level.FINEST, "{0} refers to unique value generated key. Hence removed from list.", fkColumn);
                     columnNames.remove(fkColumn);
                  } else if (fkColumn.equals("CRID")) {
                     if (pkColumns.contains(fkColumn)) {
                        LOGGER.log(Level.FINEST, "uvgKeyMap contains {0}", uvgKeyString);
                        Object realValue = row.get(fkColumn);
                        String template = tableName + ":" + fkColumn.toLowerCase();
                        String key = template + ":" + realValue;
                        String fkColumnValue = template + ":" + row.get(fkColumn);
                        fkColumnValue = (String)this.uvgKeyMap.get(key);
                        ColumnDefinition colDef = tableDef.getColumnDefinitionByName(fkColumn);
                        colVsvalue.put(colDef.getColumnName(), this.getValue(colDef, fkColumnValue));
                        this.updateUvgKeyMap(key, template, fkColumnValue, realValue);
                        LOGGER.log(Level.FINEST, "{0} refers to unique value generated key. Hence removed from list.", fkColumn);
                        columnNames.remove(fkColumn);
                     } else {
                        columnNames.remove(fkColumn);
                     }
                  } else {
                     LOGGER.log(Level.FINEST, "ForeignKeyColumn:{0}", fkColumn);
                     if (isParent) {
                        LOGGER.log(Level.FINEST, "ForeignKeyColumn:{0} is removed.", fkColumn);
                        columnNames.remove(fkColumn);
                     }
                  }
               }
            }
         }

         Iterator columnIterator = columnNames.iterator();
         List uvgKeys = this.getUniqueValueGeneratedKeys(tableName);

         while (columnIterator.hasNext()) {
            String columnNamex = (String)columnIterator.next();
            Object value = row.get(columnNamex);
            ColumnDefinition cd = tableDef.getColumnDefinitionByName(columnNamex);
            Object defValue = cd.getDefaultValue();
            LOGGER.log(Level.FINEST, "Default value for column {0} is {1}", new Object[]{columnNamex, defValue});
            if (value != null && !value.equals(defValue)) {
               Object realValue = row.get(columnNamex);
               String template = tableName + ":" + columnNamex.toLowerCase();
               String columnValue = String.valueOf(realValue);
               String key = template + ":" + realValue;
               UniqueValueGeneration uvg = cd.getUniqueValueGeneration();
               if (uvgKeys.contains(columnNamex)) {
                  columnValue = tableName + ":" + columnNamex.toLowerCase() + ":" + columnValue;
                  this.updateUvgKeyMap(key, template, columnValue, realValue);
                  columnValue = (String)this.uvgKeyMap.get(key);
               }

               if (uvg == null || uvg.getNameColumn() == null || this.carryOverGeneratedValues) {
                  ColumnDefinition colDef = tableDef.getColumnDefinitionByName(columnNamex);
                  colVsvalue.put(columnNamex, this.getValue(colDef, columnValue));
               }
            }
         }

         this.setColumnValue(element, colVsvalue, tableName);
         return element;
      } catch (DOMException var26) {
         var26.printStackTrace();
         throw var26;
      } catch (MetaDataException var27) {
         var27.printStackTrace();
         throw var27;
      } catch (DynamicValueHandlingException var28) {
         var28.printStackTrace();
         throw var28;
      } catch (Exception var29) {
         var29.printStackTrace();
         throw new RuntimeException(var29);
      }
   }

   HashMap getColumnListToBeAdded(Row row, String parentTableName, boolean singleFKNonPK) throws DOMException, MetaDataException, DynamicValueHandlingException {
      LOGGER.entering(CLASS_NAME, "getColumnListToBeAdded", new Object[]{row, parentTableName, singleFKNonPK});
      String tableName = row.getTableName();
      TableDefinition tableDef = MetaDataUtil.getTableDefinitionByName(tableName);
      List columnNames = null;

      try {
         columnNames = (List)((ArrayList)tableDef.getColumnNames()).clone();
      } catch (Exception var25) {
         throw new RuntimeException(var25);
      }

      try {
         HashMap columnVsValue = new HashMap();
         if (this.useDVH) {
            DynamicValueHandlerUtil util = new DynamicValueHandlerUtil();
            HashMap dynamicValues = util.getDynamicValues(tableName, columnNames, row, this.data);

            for (String columnName : dynamicValues.keySet()) {
               String columnValue = (String)dynamicValues.get(columnName);
               if (columnValue == null) {
                  columnNames.remove(columnName);
               } else {
                  ColumnDefinition colDef = tableDef.getColumnDefinitionByName(columnName);
                  columnVsValue.put(columnName, this.getValue(colDef, columnValue));
                  columnNames.remove(columnName);
               }
            }
         }

         List pkColumns = tableDef.getPrimaryKey().getColumnList();
         LOGGER.log(Level.FINEST, "PK Columns for the {0}:{1}", new Object[]{tableName, pkColumns});
         LOGGER.log(Level.FINEST, "Columns for the {0}:{1}", new Object[]{tableName, columnNames});
         List fkList = tableDef.getForeignKeyList();
         if (fkList != null) {
            Iterator fkIterator = fkList.iterator();
            boolean alreadyReferenced = false;

            while (fkIterator.hasNext()) {
               boolean isParent = false;
               ForeignKeyDefinition fkDef = (ForeignKeyDefinition)fkIterator.next();
               if (singleFKNonPK && fkDef.getMasterTableName().equals(parentTableName)) {
                  isParent = true;
               }

               for (ForeignKeyColumnDefinition fkColumnDef : fkDef.getForeignKeyColumns()) {
                  String fkColumn = fkColumnDef.getLocalColumnDefinition().getColumnName();
                  LOGGER.log(Level.FINEST, "ForeignKeyColumn:{0}", fkColumn);
                  if (isParent) {
                     columnNames.remove(fkColumn);
                     columnVsValue.remove(fkColumn);
                  } else if (fkDef.getMasterTableName().equals(parentTableName) && !alreadyReferenced) {
                     LOGGER.log(Level.FINEST, "{0} refers to the parent table {1}. Hence removed from list.", new Object[]{fkColumn, parentTableName});
                     String fkRefColumnName = fkColumnDef.getReferencedColumnDefinition().getColumnName().toLowerCase();
                     String uvgKeyString = fkDef.getMasterTableName() + ":" + fkRefColumnName + ":" + row.get(fkColumn);
                     LOGGER.log(Level.FINEST, "Search string:{0}", uvgKeyString);
                     LOGGER.log(Level.FINEST, "uvgKeyMap:{0}", this.uvgKeyMap);
                     if (this.uvgKeyMap.containsKey(uvgKeyString)) {
                        LOGGER.log(Level.FINEST, "uvgKeyMap contains {0}", uvgKeyString);
                        String fkColumnValue = (String)this.uvgKeyMap.get(uvgKeyString);
                        Object realValue = row.get(fkColumn);
                        String template = fkDef.getMasterTableName() + ":" + fkColumn.toLowerCase();
                        String key = template + ":" + realValue;
                        this.updateUvgKeyMap(key, template, fkColumnValue, realValue);
                        LOGGER.log(Level.FINEST, "{0} refers to unique value generated key. Hence removed from list.", fkColumn);
                     }

                     columnNames.remove(fkColumn);
                     columnVsValue.remove(fkColumn);
                  } else if (fkColumn.equals("CRID")) {
                     LOGGER.log(Level.FINEST, "Foreign key column is {0}. Hence removed from list.", fkColumn);
                     columnNames.remove(fkColumn);
                     columnVsValue.remove(fkColumn);
                  } else {
                     String fkRefColumnName = fkColumnDef.getReferencedColumnDefinition().getColumnName().toLowerCase();
                     String uvgKeyString = fkDef.getMasterTableName() + ":" + fkRefColumnName + ":" + row.get(fkColumn);
                     LOGGER.log(Level.FINEST, "Search string:{0}", uvgKeyString);
                     LOGGER.log(Level.FINEST, "uvgKeyMap:{0}", this.uvgKeyMap);
                     if (this.uvgKeyMap.containsKey(uvgKeyString) && columnNames.contains(fkColumn)) {
                        LOGGER.log(Level.FINEST, "uvgKeyMap contains {0}", uvgKeyString);
                        String fkColumnValue = (String)this.uvgKeyMap.get(uvgKeyString);
                        ColumnDefinition colDef = tableDef.getColumnDefinitionByName(fkColumn);
                        columnVsValue.put(fkColumn, this.getValue(colDef, fkColumnValue));
                        Object realValue = row.get(fkColumn);
                        String template = fkDef.getMasterTableName() + ":" + fkColumn.toLowerCase();
                        String key = template + ":" + realValue;
                        this.updateUvgKeyMap(key, template, fkColumnValue, realValue);
                        LOGGER.log(Level.FINEST, "{0} refers to unique value generated key. Hence removed from list.", fkColumn);
                        columnNames.remove(fkColumn);
                     }
                  }
               }

               if (fkDef.getMasterTableName().equals(parentTableName) && !alreadyReferenced) {
                  alreadyReferenced = true;
               }
            }
         } else {
            columnNames.removeAll(pkColumns);
         }

         LOGGER.log(Level.FINEST, "Remaining columns:{0}", columnNames);
         LOGGER.log(Level.FINEST, "Row:{0}", row);
         Iterator columnIterator = columnNames.iterator();
         List uvgKeys = this.getUniqueValueGeneratedKeys(tableName);

         while (columnIterator.hasNext()) {
            String columnNamex = (String)columnIterator.next();
            ColumnDefinition cd = tableDef.getColumnDefinitionByName(columnNamex);
            Object defValue = cd.getDefaultValue();
            LOGGER.log(Level.FINEST, "Default value for column {0} is {1}", new Object[]{columnNamex, defValue});
            Object value = row.get(columnNamex);
            if (value != null && !value.equals(defValue)) {
               Object realValue = row.get(columnNamex);
               String columnValue = String.valueOf(realValue);
               String template = tableName + ":" + columnNamex.toLowerCase();
               String key = template + ":" + realValue;
               if (uvgKeys.contains(columnNamex)) {
                  columnValue = template + ":" + columnValue;
                  this.updateUvgKeyMap(key, template, columnValue, realValue);
                  columnValue = (String)this.uvgKeyMap.get(key);
               }

               UniqueValueGeneration uvg = cd.getUniqueValueGeneration();
               if (uvg != null && uvg.getNameColumn() != null) {
                  LOGGER.fine("Column Name :: Parent :: " + columnNamex);
               } else {
                  ColumnDefinition colDef = tableDef.getColumnDefinitionByName(columnNamex);
                  columnVsValue.put(columnNamex, this.getValue(colDef, columnValue));
               }

               LOGGER.log(Level.FINEST, "columnname Vs value:{0}", columnVsValue);
            }
         }

         LOGGER.exiting(CLASS_NAME, "getColumnListToBeAdded", columnVsValue);
         return columnVsValue;
      } catch (DOMException var26) {
         var26.printStackTrace();
         throw var26;
      } catch (MetaDataException var27) {
         var27.printStackTrace();
         throw var27;
      } catch (DynamicValueHandlingException var28) {
         var28.printStackTrace();
         throw var28;
      } catch (Exception var29) {
         var29.printStackTrace();
         throw new RuntimeException(var29);
      }
   }

   void removeElementsIfNoChild(ArrayList list) {
      try {
         for (Element element : list) {
            element.normalize();
            if (!element.hasChildNodes()) {
               LOGGER.log(Level.FINEST, "Element has no childs, hence removed.{0}", element);
               element.getParentNode().removeChild(element);
            }
         }
      } catch (Exception var4) {
         var4.printStackTrace();
         throw new RuntimeException(var4);
      }
   }

   private void fillUvgKeyMap(DataObject data) throws Exception {
      for (String tableName : PersistenceUtil.sortTables(data.getTableNames())) {
         TableDefinition tableDef = MetaDataUtil.getTableDefinitionByName(tableName);

         for (ColumnDefinition columnDef : tableDef.getColumnList()) {
            if (columnDef.getUniqueValueGeneration() != null) {
               UniqueValueGeneration uvg = columnDef.getUniqueValueGeneration();
               String columnName = columnDef.getColumnName();
               Iterator rowIterator = data.getRows(tableName);
               String template = tableName + ":" + columnName.toLowerCase();

               while (rowIterator.hasNext()) {
                  String columnValue = tableName + ":" + columnName.toLowerCase() + ":";
                  Row row = (Row)rowIterator.next();
                  String rowValue = String.valueOf(row.get(columnName));
                  String key = template + ":" + rowValue;
                  if (uvg.getNameColumn() != null && row.get(uvg.getNameColumn()) != null) {
                     columnValue = columnValue + row.get(uvg.getNameColumn());
                  } else {
                     columnValue = columnValue + rowValue;
                  }

                  this.updateUvgKeyMap(key, template, columnValue, rowValue);
               }
            }
         }

         List fkList = tableDef.getForeignKeyList();
         if (fkList != null) {
            for (ForeignKeyDefinition fkDef : fkList) {
               for (ForeignKeyColumnDefinition fkColumnDef : fkDef.getForeignKeyColumns()) {
                  String fkColumn = fkColumnDef.getLocalColumnDefinition().getColumnName();
                  LOGGER.log(Level.FINEST, "ForeignKeyColumn:{0}", fkColumn);
                  if (fkColumn.equals("CRID")) {
                     LOGGER.log(Level.FINEST, "Foreign key column is {0}.", fkColumn);
                  } else {
                     Iterator rowIterator = data.getRows(tableName);

                     while (rowIterator.hasNext()) {
                        Row row = (Row)rowIterator.next();
                        String fkRefColumnName = fkColumnDef.getReferencedColumnDefinition().getColumnName().toLowerCase();
                        String uvgKeyString = fkDef.getMasterTableName() + ":" + fkRefColumnName + ":" + row.get(fkColumn);
                        LOGGER.log(Level.FINEST, "Search string:{0}", uvgKeyString);
                        LOGGER.log(Level.FINEST, "uvgKeyMap:{0}", this.uvgKeyMap);
                        if (this.uvgKeyMap.containsKey(uvgKeyString)) {
                           LOGGER.log(Level.FINEST, "uvgKeyMap contains {0}", uvgKeyString);
                           String fkColumnValue = (String)this.uvgKeyMap.get(uvgKeyString);
                           Object realValue = row.get(fkColumn);
                           String template = tableName + ":" + fkColumn.toLowerCase();
                           String key = template + ":" + realValue;
                           this.updateUvgKeyMap(key, template, fkColumnValue, realValue);
                           LOGGER.log(Level.FINEST, "{0} refers to unique value generated key.", fkColumn);
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private void updateUvgKeyMap(String key, String template, String fkColumnValue, Object realValue) {
      LOGGER.log(
         Level.FINEST,
         "updateUvgKeyMap key = {0}  template = {1}  fkColumnValue = {2}  realValue = {3} ",
         new Object[]{key, template, fkColumnValue, realValue}
      );
      if (this.carryOverGeneratedValues) {
         this.uvgKeyMap.put(key, String.valueOf(realValue));
      } else {
         String uvhMapKey = template + ":" + realValue;
         if (this.uvhMap != null && this.uvhMap.get(uvhMapKey) != null) {
            this.uvgKeyMap.put(key, this.uvhMap.get(uvhMapKey));
         } else {
            this.uvgKeyMap.put(key, fkColumnValue);
         }
      }
   }
}
