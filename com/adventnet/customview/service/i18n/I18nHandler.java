package com.adventnet.customview.service.i18n;

import com.adventnet.customview.CustomViewException;
import com.adventnet.db.persistence.metadata.AllowedValues;
import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import java.text.Collator;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Enumeration;
import java.util.Hashtable;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.MissingResourceException;
import java.util.Properties;
import java.util.ResourceBundle;
import java.util.TreeSet;
import java.util.Vector;
import java.util.regex.Pattern;

public class I18nHandler {
   private SelectQuery select = null;
   private I18nServiceConfiguration i18nService = null;
   private Hashtable sortHash = new Hashtable();
   private Hashtable allowedHash = new Hashtable();
   private Hashtable colVsLocaleHash = new Hashtable();
   private ResourceBundle resBundle;
   private Locale locale;
   private Comparator comparator;

   public I18nHandler(I18nServiceConfiguration i18nService) {
      this.i18nService = i18nService;
      this.resBundle = i18nService.getResourceBundle();
      this.locale = this.resBundle.getLocale();
      this.comparator = Collator.getInstance(this.locale);
   }

   public void convertToDSCriteria(SelectQuery select) throws CustomViewException {
      this.select = select;
      Criteria original = select.getCriteria();
      if (original != null) {
         Criteria modified = this.processCriteria(original);
         select.setCriteria(modified);
      }
   }

   private Criteria processCriteria(Criteria criteria) throws CustomViewException {
      Criteria leftCriteria = criteria.getLeftCriteria();
      Criteria rightCriteria = criteria.getRightCriteria();
      String operator = criteria.getOperator();
      if (leftCriteria == null && rightCriteria == null) {
         Column column = criteria.getColumn();
         if (column.getColumnAlias() == null) {
            column.setColumnAlias(column.getColumnName());
         }

         return this.isI18nColumn(column) ? this.processSingleCriteria(criteria) : criteria;
      } else {
         if (leftCriteria != null) {
            leftCriteria = this.processCriteria(leftCriteria);
         }

         if (rightCriteria != null) {
            rightCriteria = this.processCriteria(rightCriteria);
         }

         if (leftCriteria != null && rightCriteria != null) {
            if (operator == " AND ") {
               return leftCriteria.and(rightCriteria);
            }

            if (operator == " OR ") {
               return leftCriteria.or(rightCriteria);
            }
         }

         return criteria;
      }
   }

   private Criteria processSingleCriteria(Criteria criteria) throws CustomViewException {
      Column col = criteria.getColumn();
      int comparator = criteria.getComparator();
      Object value = criteria.getValue();
      String[] mappedValues = null;
      Criteria modCriteria = null;
      if (comparator != 8 && comparator != 9) {
         String strVal = (String)value;
         String[] obj = new String[]{strVal};
         mappedValues = this.getMappedValues(col, obj);
         if (strVal.indexOf("*") != -1 || strVal.indexOf("?") != -1) {
            int var9 = 8;
            modCriteria = new Criteria(col, mappedValues, var9);
         } else if (mappedValues.length == 0) {
            strVal = "";
            modCriteria = new Criteria(col, strVal, comparator);
         } else {
            modCriteria = new Criteria(col, mappedValues[0], comparator);
         }

         return modCriteria;
      } else {
         mappedValues = this.getMappedValues(col, (String[])value);
         return new Criteria(col, mappedValues, comparator);
      }
   }

   private String[] getMappedValues(Column col, String[] values) throws CustomViewException {
      Properties mappedProps = this.getLocaleMappings(col);
      List modVals = new ArrayList();
      int valSize = values.length;
      String value = null;

      for (int i = 0; i < valSize; i++) {
         value = values[i];
         value = value.replaceAll("[*]", ".*");
         value = value.replace('?', '.');
         Enumeration enumer = mappedProps.propertyNames();

         while (enumer.hasMoreElements()) {
            String key = (String)enumer.nextElement();
            String mappedValue = mappedProps.getProperty(key);
            if (Pattern.matches(value, mappedValue)) {
               modVals.add(key);
            }
         }
      }

      String[] a = new String[modVals.size()];
      return modVals.toArray(a);
   }

   public void setDSSortOrder(SelectQuery select) throws CustomViewException {
      this.select = select;
      this.i18nService = this.i18nService;
      List sortCols = select.getSortColumns();
      int sortSize = sortCols.size();
      List modifiedSortCols = new ArrayList();

      for (int i = 0; i < sortSize; i++) {
         SortColumn sortCol = (SortColumn)sortCols.get(i);
         Column col = sortCol.getColumn();
         if (!this.isI18nColumn(col)) {
            modifiedSortCols.add(sortCol);
         } else {
            Properties mappings = this.getLocaleMappings(col);
            TreeSet sortSet = new TreeSet();
            Enumeration enumer = mappings.propertyNames();

            while (enumer.hasMoreElements()) {
               String key = (String)enumer.nextElement();
               String value = mappings.getProperty(key);
               I18nHandler.SortedData sortData = new I18nHandler.SortedData(key, value, this.comparator);
               sortSet.add(sortData);
            }

            Vector order = this.getDSSortOrder(sortSet, sortCol.isAscending());
            String type = this.getColumnDefinition(col).getDataType();
            Vector var15 = this.convertStringToActualType(this.getJavaSQLType(type), order);
            sortCol.setSortOrder(var15);
            modifiedSortCols.add(sortCol);
         }
      }
   }

   private int getJavaSQLType(String dataType) {
      if (dataType.equals("INTEGER")) {
         return 4;
      } else if (dataType.equals("BIGINT")) {
         return -5;
      } else if (dataType.equals("CHAR")) {
         return 12;
      } else if (dataType.equals("BOOLEAN")) {
         return 16;
      } else if (dataType.equals("FLOAT")) {
         return 6;
      } else if (dataType.equals("DOUBLE")) {
         return 8;
      } else {
         throw new IllegalArgumentException("Unknown data type:" + dataType);
      }
   }

   public Map getSortOrders(Column[] columns) throws CustomViewException {
      Locale locale = null;
      int len = columns.length;
      Hashtable hash = new Hashtable();

      for (int i = 0; i < len; i++) {
         Column col = columns[i];
         if (this.isI18nColumn(col)) {
            Properties mappings = this.getLocaleMappings(col);
            TreeSet sortSet = new TreeSet();
            Enumeration enumer = mappings.propertyNames();

            while (enumer.hasMoreElements()) {
               String key = (String)enumer.nextElement();
               String value = mappings.getProperty(key);
               I18nHandler.SortedData sortData = new I18nHandler.SortedData(key, value, this.comparator);
               sortSet.add(sortData);
            }

            boolean ascending = true;
            Vector order = this.getDSSortOrder(sortSet, ascending);
            order = this.convertStringToActualType(col.getType(), order);
            hash.put(col, order);
         }
      }

      return hash;
   }

   private Vector convertStringToActualType(int type, Vector order) {
      if (order == null) {
         return order;
      } else {
         Vector newOrder = new Vector();
         int len = order.size();
         switch (type) {
            case -5:
               for (int i = 0; i < len; i++) {
                  newOrder.add(Long.valueOf((String)order.get(i)));
               }

               return newOrder;
            case 4:
               for (int i = 0; i < len; i++) {
                  newOrder.add(Integer.valueOf((String)order.get(i)));
               }

               return newOrder;
            case 6:
               for (int i = 0; i < len; i++) {
                  newOrder.add(Float.valueOf((String)order.get(i)));
               }

               return newOrder;
            case 8:
               for (int i = 0; i < len; i++) {
                  newOrder.add(Double.valueOf((String)order.get(i)));
               }

               return newOrder;
            case 12:
               return order;
            case 16:
               for (int i = 0; i < len; i++) {
                  newOrder.add(Boolean.valueOf((String)order.get(i)));
               }

               return newOrder;
            default:
               return order;
         }
      }
   }

   private Vector getDSSortOrder(TreeSet sortSet, boolean isAscending) {
      int size = sortSet.size();
      Vector sortVect = new Vector();
      int i = 0;
      if (isAscending) {
         for (I18nHandler.SortedData sortData : sortSet) {
            sortVect.add(sortData.getKey());
         }
      } else {
         for (I18nHandler.SortedData sortData : sortSet) {
            sortVect.insertElementAt(sortData.getKey(), 0);
         }
      }

      return sortVect;
   }

   private boolean isI18nColumn(Column column) throws CustomViewException {
      if (column == null) {
         return false;
      } else {
         List allowedVals = this.getAllowedValues(column);
         return allowedVals != null && allowedVals.size() > 0;
      }
   }

   private List getAllowedValues(Column column) throws CustomViewException {
      AllowedValues allowedVals = null;
      if (this.allowedHash.get(column) != null) {
         return (List)this.allowedHash.get(column);
      } else {
         ColumnDefinition colDefn = this.getColumnDefinition(column);
         if (colDefn != null) {
            allowedVals = colDefn.getAllowedValues();
         }

         if (allowedVals != null) {
            List allowedList = allowedVals.getValueList();
            this.allowedHash.put(column, allowedList);
            return allowedList;
         } else {
            return null;
         }
      }
   }

   private ColumnDefinition getColumnDefinition(Column column) throws CustomViewException {
      Table table = this.getTable(column);
      ColumnDefinition colDefn = null;

      try {
         TableDefinition tabDefn = MetaDataUtil.getTableDefinitionByName(table.getTableName());
         if (tabDefn != null) {
            colDefn = tabDefn.getColumnDefinitionByName(column.getColumnName());
         }

         return colDefn;
      } catch (MetaDataException var5) {
         throw new CustomViewException(var5);
      }
   }

   private Properties getLocaleMappings(Column column) throws CustomViewException {
      if (this.colVsLocaleHash.get(column) != null) {
         return (Properties)this.colVsLocaleHash.get(column);
      } else {
         Properties localeMappings = new Properties();
         List allowedValues = this.getAllowedValues(column);
         if (column.getColumnAlias() == null) {
            column.setColumnAlias(column.getColumnName());
         }

         String namespace = this.getTable(column).getTableName() + "_" + column.getColumnName() + "_";
         int size = allowedValues.size();

         for (int i = 0; i < size; i++) {
            String allowedVal = String.valueOf(allowedValues.get(i));

            try {
               localeMappings.setProperty(allowedVal, this.resBundle.getString(namespace + allowedVal));
            } catch (MissingResourceException var9) {
               localeMappings.setProperty(allowedVal, allowedVal);
            }
         }

         this.colVsLocaleHash.put(column, localeMappings);
         return localeMappings;
      }
   }

   private Table getTable(Column column) {
      String tabAlias = column.getTableAlias();
      List tabList = this.select.getTableList();
      int size = tabList.size();

      for (int i = 0; i < size; i++) {
         Table table = (Table)tabList.get(i);
         if (table.getTableAlias().equals(tabAlias)) {
            return table;
         }
      }

      return null;
   }

   private class SortedData implements Comparable {
      Object key = null;
      String value = null;
      Comparator comparator = null;

      SortedData(Object key, String value, Comparator comparator) {
         this.key = key;
         this.value = value;
         this.comparator = comparator;
      }

      public Object getKey() {
         return this.key;
      }

      public void setKey(Object key) {
         this.key = key;
      }

      public String getValue() {
         return this.value;
      }

      public void setValue(String value) {
         this.value = value;
      }

      @Override
      public int compareTo(Object comparedObj) {
         I18nHandler.SortedData sortData = (I18nHandler.SortedData)comparedObj;
         return this.comparator.compare(this.value, sortData.value);
      }
   }
}
