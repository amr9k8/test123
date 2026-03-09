package com.adventnet.persistence;

import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.UniqueKeyDefinition;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class IndexedDO extends WritableDataObject {
   private static final String CLASS_NAME = IndexedDO.class.getName();
   private static final Logger OUT = Logger.getLogger(CLASS_NAME);
   public static final int ONE_TO_ONE = 101;
   public static final int ONE_TO_MANY = 102;
   private IndexedDO.DataObjectIndex doIndex = null;
   private HashMap idxStructureVsMap = new HashMap();

   @Override
   public boolean getTrackOperations() {
      return false;
   }

   @Override
   public void setTrackOperations(boolean track) throws DataAccessException {
      throw new DataAccessException("trackOperations cannot be changed.");
   }

   public boolean isIndexed() {
      return this.doIndex != null;
   }

   public void addIndex(String indexTableName, int[] indexCols) throws DataAccessException {
      this.addIndex(indexTableName, indexCols, indexCols, indexCols, indexTableName);
   }

   public void addIndex(
      String indexTableName, int[] indexCols, int[] colIdxsToBeQueriedInIdxTabName, int[] colIdxsToBeQueriedInFetchTabName, String fetchTableName
   ) throws DataAccessException {
      if (this.doIndex == null) {
         this.doIndex = new IndexedDO.DataObjectIndex();
      }

      boolean added = this.doIndex.addIndex(indexTableName, indexCols, colIdxsToBeQueriedInIdxTabName, colIdxsToBeQueriedInFetchTabName, fetchTableName);
      if (!added) {
         OUT.log(
            Level.WARNING,
            "Already an index present for these configurations.indexTableName :: [{0}]   indexColumnName :: [{1}]   fetchTableName :: [{2}]. Hence this Index is not added.",
            new Object[]{indexTableName, PersistenceUtil.convertToString(indexCols), fetchTableName}
         );
      }
   }

   private Object getKey(int[] idxCols, Row row) {
      int size = idxCols.length;
      if (size == 1) {
         return row.get(idxCols[0]);
      } else {
         List list = new ArrayList();

         for (int i = 0; i < size; i++) {
            list.add(row.get(idxCols[i]));
         }

         return list;
      }
   }

   @Override
   public void updateRow(Row row) throws DataAccessException {
      super.updateRow(row);
      row.markAsClean();
   }

   @Override
   public void addRow(Row row) throws DataAccessException {
      super.addRow(row);
      this.updateIndexes(row);
      row.markAsClean();
   }

   private void updateIndexes(Row row) throws DataAccessException {
      if (this.doIndex != null) {
         String tableName = row.getTableName();
         this.processIndexes(this.doIndex.getIndexesForTableAsMasterAndSlave(tableName), row, true);
         this.processIndexes(this.doIndex.getIndexesForTableAsMaster(tableName), row, false);
         this.processIndexes(this.doIndex.getIndexesForTableAsSlave(tableName), row, true);
      }
   }

   private void processIndexes(List indexes, Row row, boolean isSlave) {
      if (indexes != null) {
         for (IndexedDO.IndexStructure idxStructure : indexes) {
            Row otherRow = null;
            if (isSlave) {
               otherRow = this.getRow(idxStructure.indexTableName, idxStructure.leftColsInJoin, idxStructure.indexTableName, idxStructure.rightColsInJoin, row);
               if (otherRow == null) {
                  otherRow = row;
               }
            } else {
               otherRow = this.getRow(idxStructure.fetchTableName, idxStructure.rightColsInJoin, idxStructure.fetchTableName, idxStructure.leftColsInJoin, row);
            }

            Object key = this.getKey(idxStructure.idxCols, isSlave ? otherRow : row);
            this.putValueInHashMap(idxStructure, key, isSlave ? row : otherRow, idxStructure.indexType);
         }
      }
   }

   public void reIndexForTables(List tableNames) throws DataAccessException {
      for (int i = 0; i < tableNames.size(); i++) {
         Iterator rowIterator = this.getRows((String)tableNames.get(i));

         while (rowIterator.hasNext()) {
            Row row = (Row)rowIterator.next();
            this.updateIndexes(row);
         }
      }
   }

   private void putValueInHashMap(IndexedDO.IndexStructure idxStructure, Object key, Row row, int idxType) {
      HashMap hashMap = (HashMap)this.idxStructureVsMap.get(idxStructure);
      Object value = hashMap.get(key);
      if (idxType == 101) {
         hashMap.put(key, row);
      } else {
         List list = (List)value;
         if (value == null) {
            list = new ArrayList();
            hashMap.put(key, list);
         }

         if (!list.contains(row)) {
            list.add(row);
         }
      }
   }

   @Override
   boolean delete(Row row) {
      boolean isDelete = super.delete(row);
      if (this.doIndex != null) {
         String tableName = row.getTableName();
         List indexes = this.doIndex.getDeleteIndexesForTableAsMaster(tableName);
         Iterator idxIterator = null;
         if (indexes != null) {
            for (IndexedDO.IndexStructure idxStru : indexes) {
               HashMap hashMap = (HashMap)this.idxStructureVsMap.get(idxStru);
               Object key = this.getKey(idxStru.idxCols, row);
               hashMap.remove(key);
            }
         }

         indexes = this.doIndex.getDeleteIndexesForTableAsSlave(tableName);
         if (indexes != null) {
            for (IndexedDO.IndexStructure idxStru : indexes) {
               HashMap hashMap = (HashMap)this.idxStructureVsMap.get(idxStru);
               Row otherRow = this.getRow(idxStru.indexTableName, idxStru.leftColsInJoin, idxStru.indexTableName, idxStru.rightColsInJoin, row);
               Object key = this.getKey(idxStru.rightColsInJoin, otherRow);
               if (idxStru.indexType == 101) {
                  hashMap.remove(key);
               } else {
                  List list = (List)hashMap.get(key);
                  if (list != null) {
                     list.remove(row);
                     if (list.size() == 0) {
                        hashMap.remove(key);
                     }
                  }
               }
            }
         }
      }

      return isDelete;
   }

   @Override
   public Iterator getRows(String tableName, Criteria criteria, Join join) throws DataAccessException {
      if (this.doIndex != null && this.isSimpleCriteria(criteria)) {
         IndexedDO.IndexStructure idxStructure = this.getIndexStructure(tableName, criteria);
         Object keyToBeFetched = criteria.getValue();
         HashMap hashMap = (HashMap)this.idxStructureVsMap.get(idxStructure);
         if (hashMap != null) {
            return this.getRows(hashMap, keyToBeFetched, this.doIndex.getIndexType(idxStructure));
         }
      }

      return super.getRows(tableName, criteria, join);
   }

   @Override
   public Iterator getRows(String tableName, Criteria criteria) throws DataAccessException {
      if (this.doIndex != null && this.isSimpleCriteria(criteria)) {
         IndexedDO.IndexStructure idxStructure = this.getIndexStructure(tableName, criteria);
         Object keyToBeFetched = criteria.getValue();
         HashMap hashMap = (HashMap)this.idxStructureVsMap.get(idxStructure);
         if (hashMap != null) {
            return this.getRows(hashMap, keyToBeFetched, this.doIndex.getIndexType(idxStructure));
         }
      }

      return super.getRows(tableName, criteria);
   }

   @Override
   public Row getRow(String tableName, Criteria criteria, Join join) throws DataAccessException {
      if (this.doIndex != null && this.isSimpleCriteria(criteria)) {
         IndexedDO.IndexStructure idxStructure = this.getIndexStructure(tableName, criteria);
         Object keyToBeFetched = criteria.getValue();
         HashMap hashMap = (HashMap)this.idxStructureVsMap.get(idxStructure);
         if (hashMap != null) {
            return this.getRow(hashMap, keyToBeFetched, this.doIndex.getIndexType(idxStructure));
         }
      }

      return this.getFirstRow(super.getRows(tableName, criteria, join));
   }

   @Override
   public Row getRow(String tableName, Criteria criteria) throws DataAccessException {
      if (this.doIndex != null && this.isSimpleCriteria(criteria)) {
         IndexedDO.IndexStructure idxStructure = this.getIndexStructure(tableName, criteria);
         Object keyToBeFetched = criteria.getValue();
         HashMap hashMap = (HashMap)this.idxStructureVsMap.get(idxStructure);
         if (hashMap != null) {
            return this.getRow(hashMap, keyToBeFetched, this.doIndex.getIndexType(idxStructure));
         }
      }

      return this.getFirstRow(super.getRows(tableName, criteria));
   }

   public Row getRow(String tableName, String columnName, String fetchTableName, Object keyToBeFetched) throws DataAccessException {
      IndexedDO.IndexStructure idxStructure = this.getIndexStructure(tableName, columnName, fetchTableName);
      return this.getRow(idxStructure, keyToBeFetched);
   }

   public Iterator getRows(String tableName, String columnName, String fetchTableName, Object keyToBeFetched) throws DataAccessException {
      IndexedDO.IndexStructure idxStructure = this.getIndexStructure(tableName, columnName, fetchTableName);
      return this.getRows(idxStructure, keyToBeFetched);
   }

   public Row getRow(String tableName, int[] colIndices, String fetchTableName, Object keyToBeFetched) {
      IndexedDO.IndexStructure idxStructure = new IndexedDO.IndexStructure(tableName, colIndices, fetchTableName);
      return this.getRow(idxStructure, keyToBeFetched);
   }

   public Iterator getRows(String tableName, int[] colIndices, String fetchTableName, Object keyToBeFetched) {
      IndexedDO.IndexStructure idxStructure = new IndexedDO.IndexStructure(tableName, colIndices, fetchTableName);
      return this.getRows(idxStructure, keyToBeFetched);
   }

   private Row getRow(String tableName, int[] colIndices, String fetchTableName, int[] keyCols, Row fetchRow) {
      return this.getRow(tableName, colIndices, fetchTableName, this.getKey(keyCols, fetchRow));
   }

   private Iterator getRows(String tableName, int[] colIndices, String fetchTableName, int[] keyCols, Row fetchRow) {
      return this.getRows(tableName, colIndices, fetchTableName, this.getKey(keyCols, fetchRow));
   }

   private Row getRow(IndexedDO.IndexStructure idxStructure, Object keyToBeFetched) {
      if (this.doIndex == null) {
         return null;
      } else {
         HashMap hashMap = (HashMap)this.idxStructureVsMap.get(idxStructure);
         return hashMap == null ? null : this.getRow(hashMap, keyToBeFetched, this.doIndex.getIndexType(idxStructure));
      }
   }

   private Row getRow(HashMap hashMap, Object keyToBeFetched, int indexType) {
      Object retValue = hashMap.get(keyToBeFetched);
      if (retValue == null) {
         return null;
      } else {
         return indexType == 101 ? (Row)retValue : (Row)((List)retValue).get(0);
      }
   }

   private Iterator getRows(IndexedDO.IndexStructure idxStructure, Object keyToBeFetched) {
      if (this.doIndex == null) {
         return null;
      } else {
         HashMap hashMap = (HashMap)this.idxStructureVsMap.get(idxStructure);
         return hashMap == null ? null : this.getRows(hashMap, keyToBeFetched, this.doIndex.getIndexType(idxStructure));
      }
   }

   private Iterator getRows(HashMap hashMap, Object keyToBeFetched, int indexType) {
      Object retValue = hashMap.get(keyToBeFetched);
      if (retValue == null) {
         return null;
      } else if (indexType == 102) {
         return ((List)retValue).iterator();
      } else {
         List list = new ArrayList();
         list.add(retValue);
         OUT.log(Level.WARNING, "The index has only one value :: " + list + " for the key :: " + keyToBeFetched + ", hence use getRow() method.");
         return list.iterator();
      }
   }

   private boolean isSimpleCriteria(Criteria criteria) {
      return criteria != null && criteria.getColumn() != null && criteria.getValue() != null && criteria.getComparator() == 0;
   }

   @Override
   public String toString() {
      return super.toString() + "\n\nIdxStructureVsMap :: " + this.idxStructureVsMap;
   }

   private IndexedDO.IndexStructure getIndexStructure(String tableName, Criteria criteria) {
      Column col = criteria.getColumn();
      String tableAlias = col.getTableAlias();
      return new IndexedDO.IndexStructure(tableName, new int[]{col.getColumnIndex()}, tableAlias);
   }

   private IndexedDO.IndexStructure getIndexStructure(String idxTableName, String idxColumnName, String fetchTableName) throws DataAccessException {
      try {
         TableDefinition td = MetaDataUtil.getTableDefinitionByName(idxTableName);
         int columnIndex = td.getColumnIndex(idxColumnName);
         return new IndexedDO.IndexStructure(idxTableName, new int[]{columnIndex}, fetchTableName);
      } catch (MetaDataException var6) {
         throw new DataAccessException("Exception occured while converting the columnName :: [" + idxColumnName + "] to column index " + var6.getMessage());
      }
   }

   class DataObjectIndex {
      HashMap idxStructureVsIndexType = new HashMap();
      HashMap indexesForTableAsMasterAndSlave = new HashMap();
      HashMap indexesForTableAsMaster = new HashMap();
      HashMap indexesForTableAsSlave = new HashMap();
      HashMap deleteIndexesForTableAsMaster = new HashMap();
      HashMap deleteIndexesForTableAsSlave = new HashMap();

      private List getIndexList(HashMap hashMap, String name) {
         List list = (List)hashMap.get(name);
         if (list == null) {
            list = new ArrayList();
            hashMap.put(name, list);
         }

         return list;
      }

      private boolean updateIndexes(IndexedDO.IndexStructure idxStructure) {
         String childTableName = idxStructure.childTableName;
         String indexTableName = idxStructure.indexTableName;
         String fetchTableName = idxStructure.fetchTableName;
         String parentTableName = indexTableName.equals(childTableName) ? fetchTableName : indexTableName;
         if (this.idxStructureVsIndexType.containsKey(idxStructure)) {
            return false;
         } else {
            this.idxStructureVsIndexType.put(idxStructure, new Integer(idxStructure.indexType));
            if (indexTableName.equals(fetchTableName)) {
               this.getIndexList(this.indexesForTableAsMasterAndSlave, indexTableName).add(idxStructure);
            } else {
               HashMap hashMap = childTableName.equals(indexTableName) ? this.indexesForTableAsMaster : this.indexesForTableAsSlave;
               this.getIndexList(hashMap, childTableName).add(idxStructure);
            }

            this.getIndexList(this.deleteIndexesForTableAsMaster, indexTableName).add(idxStructure);
            if (!indexTableName.equals(fetchTableName) && childTableName.equals(fetchTableName)) {
               this.getIndexList(this.deleteIndexesForTableAsSlave, fetchTableName).add(idxStructure);
            }

            IndexedDO.this.idxStructureVsMap.put(idxStructure, new HashMap());
            return true;
         }
      }

      boolean addIndex(
         String indexTableName,
         String[] indexColumnNames,
         String[] colNamesToBeQueriedInIdxTabName,
         String[] colNamesToBeQueriedInFetchTabName,
         String fetchTableName
      ) throws DataAccessException {
         int[] idxColIndices = this.getColumnIndices(indexTableName, indexColumnNames);
         int[] leftColIndices = this.getColumnIndices(indexTableName, colNamesToBeQueriedInIdxTabName);
         int[] rightColIndices = this.getColumnIndices(fetchTableName, colNamesToBeQueriedInFetchTabName);
         IndexedDO.IndexStructure idxStructure = IndexedDO.this.new IndexStructure(
            indexTableName, idxColIndices, leftColIndices, rightColIndices, fetchTableName
         );
         return this.updateIndexes(idxStructure);
      }

      private int[] getColumnIndices(String tableName, String[] columnNames) throws DataAccessException {
         try {
            TableDefinition td = MetaDataUtil.getTableDefinitionByName(tableName);
            int size = columnNames.length;
            int[] colIndices = new int[size];

            for (int i = 0; i < size; i++) {
               colIndices[i] = td.getColumnIndex(columnNames[i]);
               if (colIndices[i] == -1) {
                  throw new DataAccessException(
                     "Invalid columnName found for the tableName :: ["
                        + tableName
                        + "]   columnNames :: ["
                        + PersistenceUtil.convertToString(columnNames)
                        + "]"
                  );
               }
            }

            return colIndices;
         } catch (MetaDataException var7) {
            throw new DataAccessException(
               "Exception occured while processing the tableName :: ["
                  + tableName
                  + "]  and columnNames :: ["
                  + PersistenceUtil.convertToString(columnNames)
                  + "]"
                  + var7.getMessage()
            );
         }
      }

      boolean addIndex(
         String indexTableName, int[] indexCols, int[] colIdxsToBeQueriedInIdxTabName, int[] colIdxsToBeQueriedInFetchTabName, String fetchTableName
      ) throws DataAccessException {
         IndexedDO.IndexStructure idxStructure = IndexedDO.this.new IndexStructure(
            indexTableName, indexCols, colIdxsToBeQueriedInIdxTabName, colIdxsToBeQueriedInFetchTabName, fetchTableName
         );
         return this.updateIndexes(idxStructure);
      }

      List getIndexesForTableAsMasterAndSlave(String tableName) {
         return (List)this.indexesForTableAsMasterAndSlave.get(tableName);
      }

      List getIndexesForTableAsMaster(String tableName) {
         return (List)this.indexesForTableAsMaster.get(tableName);
      }

      List getIndexesForTableAsSlave(String tableName) {
         return (List)this.indexesForTableAsSlave.get(tableName);
      }

      List getDeleteIndexesForTableAsMaster(String tableName) {
         return (List)this.deleteIndexesForTableAsMaster.get(tableName);
      }

      List getDeleteIndexesForTableAsSlave(String tableName) {
         return (List)this.deleteIndexesForTableAsSlave.get(tableName);
      }

      int getIndexType(IndexedDO.IndexStructure idxStructure) {
         return (Integer)this.idxStructureVsIndexType.get(idxStructure);
      }
   }

   class IndexStructure {
      String indexTableName;
      String fetchTableName;
      String childTableName = null;
      int[] idxCols;
      int[] leftColsInJoin;
      int[] rightColsInJoin = null;
      int indexType = -1;
      private int hashCode = -1;

      IndexStructure(String indexTblName, int[] idxColumns, String fetchTblName) {
         this.indexTableName = indexTblName;
         this.fetchTableName = fetchTblName;
         this.idxCols = idxColumns;
      }

      IndexStructure(String indexTblName, int[] idxColumns, int[] colIdxsToBeQueriedInIdxTabName, int[] colIdxsToBeQueriedInFetchTabName, String fetchTblName) throws DataAccessException {
         this.indexTableName = indexTblName;
         this.fetchTableName = fetchTblName;
         this.indexType = this.isUnique(indexTblName, idxColumns) && this.isUnique(fetchTblName, colIdxsToBeQueriedInFetchTabName) ? 101 : 102;
         this.idxCols = idxColumns;
         this.leftColsInJoin = colIdxsToBeQueriedInIdxTabName;
         this.rightColsInJoin = colIdxsToBeQueriedInFetchTabName;

         try {
            this.childTableName = this.indexTableName.equals(fetchTblName)
               ? this.indexTableName
               : MetaDataUtil.getSlaveTableName(this.indexTableName, fetchTblName);
         } catch (MetaDataException var8) {
            throw new DataAccessException("Exception occured while processing the childTableName " + var8.getMessage());
         }
      }

      private boolean isUnique(String tableName, int[] columnIndices) throws DataAccessException {
         try {
            TableDefinition td = MetaDataUtil.getTableDefinitionByName(tableName);
            List<String> columnNames = new ArrayList<>(columnIndices.length);
            List<String> allCols = td.getColumnNames();

            for (int i = 0; i < columnIndices.length; i++) {
               columnNames.add(allCols.get(columnIndices[i] - 1));
            }

            List pkCols = td.getPrimaryKey().getColumnList();
            if (pkCols.containsAll(columnNames) && columnNames.containsAll(pkCols)) {
               return true;
            } else {
               List uks = td.getUniqueKeys();
               if (uks != null) {
                  for (int i = 0; i < uks.size(); i++) {
                     List ukCols = ((UniqueKeyDefinition)uks.get(i)).getColumns();
                     if (ukCols.containsAll(columnNames) && columnNames.containsAll(ukCols)) {
                        return true;
                     }
                  }
               }

               return false;
            }
         } catch (MetaDataException var10) {
            throw new DataAccessException("Exception occured while processing the isUnique " + var10.getMessage());
         }
      }

      @Override
      public String toString() {
         StringBuffer sb = new StringBuffer(this.indexTableName + "_");
         sb.append(PersistenceUtil.convertToString(this.idxCols) + "_" + this.fetchTableName);
         return sb.toString();
      }

      @Override
      public boolean equals(Object o) {
         if (!(o instanceof IndexedDO.IndexStructure)) {
            return false;
         } else {
            IndexedDO.IndexStructure newIdxStru = (IndexedDO.IndexStructure)o;
            return this.indexTableName.equals(newIdxStru.indexTableName)
               && this.fetchTableName.equals(newIdxStru.fetchTableName)
               && Arrays.equals(this.idxCols, newIdxStru.idxCols);
         }
      }

      @Override
      public int hashCode() {
         if (this.hashCode == -1) {
            this.hashCode = this.indexTableName.hashCode() + this.fetchTableName.hashCode() + this.generateHashCode(this.idxCols);
         }

         return this.hashCode;
      }

      private int generateHashCode(int[] s) {
         int retValue = 0;

         for (int i = 0; i < s.length; i++) {
            retValue = retValue * 10 + s[i];
         }

         return retValue;
      }
   }
}
