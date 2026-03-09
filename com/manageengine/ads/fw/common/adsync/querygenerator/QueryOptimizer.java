package com.manageengine.ads.fw.common.adsync.querygenerator;

import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DerivedTable;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.Range;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.Row;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class QueryOptimizer {
   public static final String DYNAMIC_TEMP_TABLE = "DynamicTempTable";
   public static final Integer UPSERT_LIMIT = 15000;
   public static final Integer DELETE_LIMIT = 15000;
   public static final Integer READ_LIMIT = 2000;
   public static final Integer QUERY_BATCH_LIMIT = 5;
   Persistence persistence;
   SelectQuery outerSq;
   SelectQuery innerSq;
   int limit;
   String tableName;
   Criteria criteria = null;
   List<String> pkColumnList = new ArrayList<>();
   List<Object> pkValues = null;
   Criteria endCrt = null;
   boolean orderByAsc = true;
   private static final Logger LOGGER = Logger.getLogger(QueryOptimizer.class.getName());

   public QueryOptimizer(
      String tableName, List<Join> joins, List<String> pkColList, Criteria criteria, Persistence persistence, int batchSize, boolean orderByAsc
   ) throws Exception {
      if (batchSize <= 0) {
         throw new IllegalArgumentException("Limit cannot less than or equal to zero.");
      } else {
         this.tableName = tableName;
         this.criteria = criteria;
         this.persistence = persistence;
         this.limit = batchSize;
         this.orderByAsc = orderByAsc;
         List<String> pkListFromMeta = MetaDataUtil.getTableDefinitionByName(tableName).getPrimaryKey().getColumnList();

         for (String colName : pkColList) {
            if (pkListFromMeta.contains(colName)) {
               this.pkColumnList.add(colName);
            }
         }

         if (this.pkColumnList.isEmpty()) {
            throw new Exception("Given Column is not a primary column");
         } else {
            this.outerSq = new SelectQueryImpl(Table.getTable(tableName));
            this.innerSq = new SelectQueryImpl(Table.getTable(tableName));
            if (joins != null) {
               for (Join join : joins) {
                  this.innerSq.addJoin(join);
               }
            }

            if (this.criteria != null) {
               this.innerSq.setCriteria(this.criteria);
            }

            Criteria crt = null;

            for (String pkColumn : this.pkColumnList) {
               crt = crt == null
                  ? new Criteria(Column.getColumn(tableName, pkColumn), Column.getColumn("DynamicTempTable", pkColumn), 0)
                  : crt.and(new Criteria(Column.getColumn(tableName, pkColumn), Column.getColumn("DynamicTempTable", pkColumn), 0));
               this.outerSq.addSelectColumn(Column.getColumn(tableName, pkColumn));
               this.innerSq.addSelectColumn(Column.getColumn(tableName, pkColumn));
               this.innerSq.addSortColumn(new SortColumn(Column.getColumn(tableName, pkColumn), orderByAsc));
               this.outerSq.addSortColumn(new SortColumn(Column.getColumn(tableName, pkColumn), !orderByAsc));
            }

            Join join = new Join(new Table(tableName), new DerivedTable("DynamicTempTable", this.innerSq), crt, 2);
            this.outerSq.addJoin(join);
            this.innerSq.setRange(new Range(1, this.limit));
            this.outerSq.setRange(new Range(1, 1));
         }
      }
   }

   public boolean hasNext() {
      try {
         Criteria startCrt = null;
         startCrt = this.pkValues == null ? null : this.getCriteriaForPK(this.tableName, this.pkValues, this.orderByAsc ? 5 : 7);
         if (startCrt != null) {
            this.innerSq.setCriteria(this.criteria != null ? startCrt.and(this.criteria) : startCrt);
         }

         this.endCrt = null;
         DataObject endDO = this.persistence.get(this.outerSq);
         if (endDO.isEmpty()) {
            return false;
         } else {
            Row lastRow = endDO.getFirstRow(this.tableName);
            this.pkValues = new ArrayList<>(this.pkColumnList.size());

            for (String pkColumn : this.pkColumnList) {
               this.pkValues.add(lastRow.get(pkColumn));
            }

            this.endCrt = this.getCriteriaForPK(this.tableName, this.pkValues, this.orderByAsc ? 6 : 4);
            if (startCrt == null && this.pkColumnList.size() == 1) {
               SelectQuery startIDQuery = new SelectQueryImpl(Table.getTable(this.tableName));
               startIDQuery.addSortColumn(new SortColumn(Column.getColumn(this.tableName, this.pkColumnList.get(0)), this.orderByAsc));
               startIDQuery.addSelectColumn(Column.getColumn(this.tableName, this.pkColumnList.get(0)));
               startIDQuery.setRange(new Range(1, 1));
               DataObject dob = this.persistence.get(startIDQuery);
               Row row = dob.getFirstRow(this.tableName);
               Object startId = row.get(this.pkColumnList.get(0));
               startCrt = new Criteria(Column.getColumn(this.tableName, this.pkColumnList.get(0)), startId, 4);
            }

            startCrt = startCrt != null ? startCrt.and(this.endCrt) : this.endCrt;
            this.endCrt = startCrt;
            return true;
         }
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Exception occured in QueryOptimizer", (Throwable)var9);
         return false;
      }
   }

   public Criteria next() {
      return this.endCrt;
   }

   public Criteria getCriteriaForPK(String tableName, List<Object> pkValues, int comparator) throws Exception {
      List<String> pkColumns = this.pkColumnList;
      int noOfPKColumns = pkColumns.size();
      if (noOfPKColumns == 1) {
         return new Criteria(Column.getColumn(tableName, pkColumns.get(0)), pkValues.get(0), comparator);
      } else {
         Criteria pkCrt = null;
         int count = 0;

         for (int i = 0; i < noOfPKColumns; i++) {
            Criteria tmpCrt = null;

            for (int j = 0; j < noOfPKColumns - i; j++) {
               int crtComparator = 0;
               if (j == noOfPKColumns - i - 1) {
                  if (count != 0 && comparator != 5 && comparator != 7) {
                     crtComparator = comparator + 1;
                  } else {
                     crtComparator = comparator;
                  }

                  count++;
               }

               Criteria currentCriteria = new Criteria(Column.getColumn(tableName, pkColumns.get(j)), pkValues.get(j), crtComparator);
               tmpCrt = tmpCrt == null ? currentCriteria : tmpCrt.and(currentCriteria);
            }

            pkCrt = pkCrt == null ? tmpCrt : pkCrt.or(tmpCrt);
         }

         return pkCrt;
      }
   }
}
