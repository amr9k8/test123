package com.adventnet.persistence.xml;

import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.ForeignKeyColumnDefinition;
import com.adventnet.db.persistence.metadata.ForeignKeyDefinition;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.commons.lang3.StringUtils;

public class SQLDynamicValueHandler implements DynamicValueHandler {
   private static final Logger LOGGER = Logger.getLogger(SQLDynamicValueHandler.class.getName());
   private static ThreadLocal tlObj = new ThreadLocal();

   @Override
   public Object getColumnValue(String tableName, String columnName, Properties configuredDHVP, String xmlAttribute) throws DynamicValueHandlingException {
      if (configuredDHVP == null) {
         return null;
      } else {
         LOGGER.log(Level.FINE, "SQLDVH Properties is {0}", new Object[]{configuredDHVP});
         String masterTableName = configuredDHVP.getProperty("referred-table");
         String masterColumnName = configuredDHVP.getProperty("referred-column");
         LOGGER.log(Level.FINE, "SQLDVH  referred-table is  {0}", new Object[]{masterTableName});
         LOGGER.log(Level.FINE, "SQLDVH  xmlAttribute is {0}", new Object[]{xmlAttribute});
         LOGGER.log(Level.FINE, "SQLDVH referred-column is {0} ", new Object[]{masterColumnName});
         if (masterTableName == null && masterColumnName == null) {
            LOGGER.log(Level.FINE, "SQLDVH: Both MasterTableName and MasterColumnName are Null, hence computing them from data-dictionary.xml");
            String[] values = this.updateMasterTableAndColumnValue(tableName, columnName);
            masterTableName = values[0];
            masterColumnName = values[1];
            if (masterTableName == null || masterColumnName == null) {
               throw new DynamicValueHandlingException(
                  "Could not resolve the master table/column for the given configuration of " + tableName + ":" + columnName + ":" + xmlAttribute
               );
            }
         }

         String comparator = configuredDHVP.getProperty("criteria-comparator");
         if (StringUtils.isEmpty(comparator)) {
            throw new DynamicValueHandlingException("Comparator not configured, unable to generate Dynamic values for " + columnName + " in table " + tableName);
         } else {
            String criteriaColumn = configuredDHVP.getProperty("criteria-column");
            if (StringUtils.isEmpty(criteriaColumn)) {
               throw new DynamicValueHandlingException(
                  "Criteria Column not configured, unable to generate Dynamic values for " + columnName + " in table " + tableName
               );
            } else {
               String criteriaValue = configuredDHVP.getProperty("criteria-value");
               if (StringUtils.isEmpty(criteriaValue)) {
                  LOGGER.log(Level.FINE, "SQLDVH: The criteria-value is not configured, hence taking the xmlAttribute as criteria-value");
                  criteriaValue = xmlAttribute;
               }

               LOGGER.log(Level.FINE, "SQLDVH: criteria-column is {0} ", new Object[]{criteriaColumn});
               LOGGER.log(Level.FINE, "SQLDVH: criteria-value is {0} ", new Object[]{criteriaValue});
               Table table = new Table(masterTableName, masterTableName);
               SelectQueryImpl sql = new SelectQueryImpl(table);
               Column column = new Column(masterTableName, "*");
               LOGGER.log(Level.FINE, "SQLDVH: Calling the getValue() method ");
               Object value = this.getValue(masterTableName, criteriaColumn, criteriaValue);
               if (value != null && value instanceof String) {
                  value = ((String)value).trim();
               }

               LOGGER.log(Level.FINE, "SQLDVH: VALUE IS obtained is {0}", new Object[]{value});
               int int_comapator = this.getIntValueForComparator(comparator);
               Criteria criteria = new Criteria(new Column(masterTableName, criteriaColumn), value, int_comapator);
               sql.addSelectColumn(column);
               sql.setCriteria(criteria);

               try {
                  LOGGER.log(Level.FINE, "SQLDVH: SQL formed is {0}", sql);
                  Object result = null;
                  DataObject dob = this.get();
                  if (dob != null) {
                     result = dob.getValue(masterTableName, masterColumnName, criteria);
                     if (result != null) {
                        return result;
                     }
                  }

                  DataObject data = DataAccess.get(sql);
                  LOGGER.log(Level.FINE, "DynamicValueGeneration: DataObject obtained from the Query is {0}", data);
                  if (data.containsTable(masterTableName)) {
                     result = data.getFirstValue(masterTableName, masterColumnName);
                  }

                  LOGGER.log(Level.FINE, "Result obtained from the query is {0}", result);
                  return result;
               } catch (DataAccessException var19) {
                  DynamicValueHandlingException dyExp = new DynamicValueHandlingException(var19.getMessage());
                  dyExp.initCause(var19);
                  throw dyExp;
               } catch (Exception var20) {
                  DynamicValueHandlingException dyExpx = new DynamicValueHandlingException(var20.getMessage());
                  dyExpx.initCause(var20);
                  throw dyExpx;
               }
            }
         }
      }
   }

   private Object getValue(String tableName, String columnName, String columnValue) throws DynamicValueHandlingException {
      TableDefinition tableDef = null;

      try {
         tableDef = MetaDataUtil.getTableDefinitionByName(tableName);
         LOGGER.log(Level.FINE, "DEBUG TableDefinition is ******{0}**********{1}", new Object[]{tableDef, tableName});
         LOGGER.log(Level.FINE, "DEBUG COLUMNDEF IS ******{0}**********", columnName);
         ColumnDefinition colDef = tableDef.getColumnDefinitionByName(columnName);
         LOGGER.log(Level.FINE, "DEBUG getColumnValue() ******{0}**********{1}", new Object[]{colDef, columnValue});
         if (colDef == null) {
            throw new DynamicValueHandlingException("No ColumnDefinition found for Column " + columnName + " in table " + tableName);
         } else {
            String dataType = colDef.getDataType();
            return XmlDoUtil.convert(columnValue, dataType);
         }
      } catch (MetaDataException var7) {
         DynamicValueHandlingException dyExp = new DynamicValueHandlingException(var7.getMessage());
         dyExp.initCause(var7);
         throw dyExp;
      }
   }

   private String[] updateMasterTableAndColumnValue(String tableName, String columnName) throws DynamicValueHandlingException {
      String[] values = new String[2];
      TableDefinition tabDef = null;

      try {
         tabDef = MetaDataUtil.getTableDefinitionByName(tableName);
      } catch (MetaDataException var15) {
         DynamicValueHandlingException dyExp = new DynamicValueHandlingException(var15.getMessage());
         dyExp.initCause(var15);
         throw dyExp;
      }

      List fkDefs = tabDef.getForeignKeyList();
      if (fkDefs == null) {
         return values;
      } else {
         boolean breakLoop = false;

         for (int i = 0; i < fkDefs.size() && !breakLoop; i++) {
            ForeignKeyDefinition fkDef = (ForeignKeyDefinition)fkDefs.get(i);
            List fkColumns = fkDef.getForeignKeyColumns();
            if (fkColumns != null) {
               for (int j = 0; j < fkColumns.size(); j++) {
                  ForeignKeyColumnDefinition fkColDef = (ForeignKeyColumnDefinition)fkColumns.get(j);
                  ColumnDefinition local = fkColDef.getLocalColumnDefinition();
                  String localColName = local.getColumnName();
                  if (localColName.equals(columnName)) {
                     ColumnDefinition masterCol = fkColDef.getReferencedColumnDefinition();
                     values[0] = masterCol.getTableName();
                     values[1] = masterCol.getColumnName();
                     breakLoop = true;
                     break;
                  }
               }
            }
         }

         return values;
      }
   }

   private int getIntValueForComparator(String comparator) {
      comparator = comparator.toUpperCase();
      if (comparator.equals("EQUAL")) {
         return 0;
      } else if (comparator.equals("NOT_EQUAL")) {
         return 1;
      } else if (comparator.equals("LIKE")) {
         return 2;
      } else if (comparator.equals("NOT_LIKE")) {
         return 3;
      } else if (comparator.equals("GREATER_EQUAL")) {
         return 4;
      } else if (comparator.equals("GREATER_THAN")) {
         return 5;
      } else if (comparator.equals("LESS_EQUAL")) {
         return 6;
      } else if (comparator.equals("LESS_THAN")) {
         return 7;
      } else if (comparator.equals("IN")) {
         return 8;
      } else {
         return comparator.equals("NOT_IN") ? 9 : 0;
      }
   }

   @Override
   public String getAttributeValue(String tableName, String columnName, Properties configuredDHVP, Object columnValue) throws DynamicValueHandlingException {
      String result = configuredDHVP.getProperty("returnValue");
      if (result == null) {
         String tbName = configuredDHVP.getProperty("referred-table");
         String colName = configuredDHVP.getProperty("referred-column");
         String comparator = configuredDHVP.getProperty("criteria-comparator");
         String returnColumnName = configuredDHVP.getProperty("criteria-column");
         DataObject dob = this.get();

         try {
            Criteria criteria = new Criteria(new Column(tbName, colName), columnValue, this.getIntValueForComparator(comparator));
            if (dob != null) {
               Row r = dob.getRow(tbName, criteria);
               if (r != null) {
                  Object returnColumnValue = r.get(returnColumnName);
                  return returnColumnValue != null ? returnColumnValue.toString() : null;
               }
            }

            SelectQuery sq = new SelectQueryImpl(new Table(tbName));
            sq.addSelectColumn(new Column(null, "*"));
            sq.setCriteria(criteria);
            DataObject data = DataAccess.get(sq);
            Row row = data.getRow(tbName);
            if (row != null) {
               Object returnColumnValue = row.get(returnColumnName);
               return returnColumnValue != null ? returnColumnValue.toString() : null;
            } else {
               return columnValue != null ? columnValue.toString() : null;
            }
         } catch (Exception var16) {
            var16.printStackTrace();
            throw new DynamicValueHandlingException(
               "Exception occurred while getAttributeValue for " + tbName + " " + colName + " " + comparator + " " + returnColumnName, var16
            );
         }
      } else {
         return result;
      }
   }

   @Override
   public void set(Object dobj) {
      tlObj.set(dobj);
   }

   @Override
   public DataObject get() {
      return (DataObject)tlObj.get();
   }
}
