package com.manageengine.ads.fw.onpremise.loadbalancing.persistence;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.db.persistence.SequenceGenerator;
import com.adventnet.ds.adapter.mds.DBThreadLocal;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.QueryConstructor;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.startup.util.StartupUtil;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.HashMap;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ADSSequenceGenBean {
   private static final Logger LOGGER = Logger.getLogger(ADSSequenceGenBean.class.getName());
   private static final String UPDATE_SEQGEN_MSSQL = "UPDATE SeqGenState SET CURRENTBATCHEND = CURRENTBATCHEND + %s OUTPUT INSERTED.CURRENTBATCHEND WHERE SEQNAME = %s";
   private static final String INSERT_SEQGEN_MSSQL = "INSERT INTO SeqGenState (SEQNAME,CURRENTBATCHEND) OUTPUT INSERTED.CURRENTBATCHEND SELECT %s,%s  WHERE NOT EXISTS (SELECT * FROM SeqGenState WHERE SEQNAME = %s)";
   private static final String UPDATE_SEQGEN_PGSQL = "UPDATE SeqGenState SET CURRENTBATCHEND = CURRENTBATCHEND + %s WHERE SEQNAME = %s RETURNING CURRENTBATCHEND";
   private static final String INSERT_SEQGEN_PGSQL = "INSERT INTO SeqGenState (SEQNAME,CURRENTBATCHEND) SELECT %s,%s WHERE NOT EXISTS (SELECT * FROM SeqGenState WHERE SEQNAME = %s) RETURNING CURRENTBATCHEND";

   public Long[] getNextBatch(SequenceGenerator seqGen, String dbType) throws DataAccessException, IllegalStateException {
      Object oldThreadLocal = null;
      if (PersistenceInitializer.isMDS()) {
         oldThreadLocal = DBThreadLocal.get();
         DBThreadLocal.set("default");
      }

      Long[] var11;
      try {
         LOGGER.log(Level.FINER, "getNextBatch called for sequence name [{0}]", seqGen.getName());
         Row r = new Row("SeqGenState");
         r.set(1, seqGen.getName());
         SelectQuery sq = QueryConstructor.get("SeqGenState", new Criteria(Column.getColumn("SeqGenState", "SEQNAME"), seqGen.getName(), 0));
         sq.setLock(false);
         DataObject seqNumDo = DataAccess.get(sq);
         Long[] retValue;
         if ("true".equals(StartupUtil.getProductDetails("IS_CLUSTER_ENABLED", null))) {
            if (!seqNumDo.isEmpty()) {
               retValue = this.updateAndFetchValues(dbType, seqNumDo, seqGen);
            } else {
               retValue = this.insertAndFetchValues(dbType, seqGen);
               if (retValue == null) {
                  retValue = this.updateAndFetchValues(dbType, seqNumDo, seqGen);
               }
            }

            this.doMaxValueCheck(retValue);
         } else if (!seqNumDo.isEmpty()) {
            LOGGER.log(Level.FINER, "Entry already present for sequence [{0}]", seqGen.getName());
            r = seqNumDo.getFirstRow("SeqGenState");
            Long curBatchEnd = (Long)r.get(2);
            LOGGER.log(Level.FINER, "Current batch end for  sequence [{0}] is {1}", new Object[]{seqGen.getName(), curBatchEnd});
            retValue = this.getNextValue(curBatchEnd, seqGen);
            r.set(2, retValue[1]);
            seqNumDo.updateRow(r);
            DataAccess.update(seqNumDo);
         } else {
            LOGGER.log(Level.FINER, "No Entry present for sequence [{0}]", seqGen.getName());
            seqNumDo = DataAccess.constructDataObject();
            retValue = this.getNextValue(Long.parseLong(seqGen.getStartValue().toString()), seqGen);
            r.set(2, retValue[1]);
            seqNumDo.addRow(r);
            DataAccess.add(seqNumDo);
         }

         LOGGER.log(Level.FINER, "The new batch start for sequence [{0}] is  {1} and end is {2}", new Object[]{seqGen.getName(), retValue[0], retValue[1]});
         var11 = retValue;
      } finally {
         if (oldThreadLocal != null) {
            DBThreadLocal.set((HashMap)oldThreadLocal);
         }
      }

      return var11;
   }

   private void doMaxValueCheck(Long[] retValue) {
   }

   private Long[] insertAndFetchValues(String dbType, SequenceGenerator seqGen) throws DataAccessException {
      if (dbType == null) {
         throw new IllegalArgumentException("Illegal db type");
      } else {
         Long[] values = null;
         ResultSet resultSet = null;

         try (
            Connection connection = RelationalAPI.getInstance().getConnection();
            Statement statement = connection.createStatement();
         ) {
            String query = null;
            if (dbType.equalsIgnoreCase("mssql")) {
               query = String.format(
                  "INSERT INTO SeqGenState (SEQNAME,CURRENTBATCHEND) OUTPUT INSERTED.CURRENTBATCHEND SELECT %s,%s  WHERE NOT EXISTS (SELECT * FROM SeqGenState WHERE SEQNAME = %s)",
                  "'" + seqGen.getName() + "'",
                  Long.parseLong(seqGen.getStartValue().toString()) + seqGen.getBatchSize(),
                  "'" + seqGen.getName() + "'"
               );
            } else if (dbType.equalsIgnoreCase("postgres")) {
               query = String.format(
                  "INSERT INTO SeqGenState (SEQNAME,CURRENTBATCHEND) SELECT %s,%s WHERE NOT EXISTS (SELECT * FROM SeqGenState WHERE SEQNAME = %s) RETURNING CURRENTBATCHEND",
                  "'" + seqGen.getName() + "'",
                  Long.parseLong(seqGen.getStartValue().toString()) + seqGen.getBatchSize(),
                  "'" + seqGen.getName() + "'"
               );
            }

            resultSet = statement.executeQuery(query);
            if (resultSet.next()) {
               String currBatchEnd = resultSet.getString("CURRENTBATCHEND");
               if (currBatchEnd != null) {
                  values = new Long[]{null, Long.parseLong(currBatchEnd)};
                  values[0] = values[1] - seqGen.getBatchSize() + 1L;
               }
            }
         } catch (Exception var51) {
            throw new DataAccessException(var51);
         } finally {
            CommonUtil.closeSilently(new AutoCloseable[]{resultSet});
         }

         return values;
      }
   }

   private Long[] updateAndFetchValues(String dbType, DataObject seqNumDo, SequenceGenerator seqGen) throws DataAccessException {
      if (dbType == null) {
         throw new IllegalArgumentException("Illegal db type");
      } else {
         Long[] values = null;
         ResultSet resultSet = null;

         try (
            Connection connection = RelationalAPI.getInstance().getConnection();
            Statement statement = connection.createStatement();
         ) {
            String query = null;
            if (dbType.equalsIgnoreCase("mssql")) {
               query = String.format(
                  "UPDATE SeqGenState SET CURRENTBATCHEND = CURRENTBATCHEND + %s OUTPUT INSERTED.CURRENTBATCHEND WHERE SEQNAME = %s",
                  seqGen.getBatchSize(),
                  "'" + seqGen.getName() + "'"
               );
            } else if (dbType.equalsIgnoreCase("postgres")) {
               query = String.format(
                  "UPDATE SeqGenState SET CURRENTBATCHEND = CURRENTBATCHEND + %s WHERE SEQNAME = %s RETURNING CURRENTBATCHEND",
                  seqGen.getBatchSize(),
                  "'" + seqGen.getName() + "'"
               );
            }

            resultSet = statement.executeQuery(query);
            if (resultSet.next()) {
               String currBatchEnd = resultSet.getString("CURRENTBATCHEND");
               if (currBatchEnd != null) {
                  values = new Long[]{null, Long.parseLong(currBatchEnd)};
                  values[0] = values[1] - seqGen.getBatchSize() + 1L;
               }
            }
         } catch (Exception var52) {
            throw new DataAccessException(var52);
         } finally {
            CommonUtil.closeSilently(new AutoCloseable[]{resultSet});
         }

         return values;
      }
   }

   public void setBatchEnd(String seqName, Long val) throws DataAccessException {
      Object oldThreadLocal = null;
      if (PersistenceInitializer.isMDS()) {
         oldThreadLocal = DBThreadLocal.get();
         DBThreadLocal.set("default");
      }

      try {
         UpdateQuery uq = new UpdateQueryImpl("SeqGenState");
         uq.setUpdateColumn("CURRENTBATCHEND", val);
         Criteria criteria = new Criteria(Column.getColumn("SeqGenState", "SEQNAME"), seqName, 0);
         uq.setCriteria(criteria);
         DataAccess.update(uq);
      } finally {
         if (oldThreadLocal != null) {
            DBThreadLocal.set((HashMap)oldThreadLocal);
         }
      }
   }

   private Long[] getNextValue(long curBatchEnd, SequenceGenerator seqGen) {
      long maxValue = Long.parseLong(seqGen.getMaxValue().toString());
      long nextBatchEnd = curBatchEnd + seqGen.getBatchSize();
      long nextBatchStart = curBatchEnd + 1L;
      if (maxValue - seqGen.getBatchSize() < curBatchEnd) {
         nextBatchEnd = maxValue;
         if (maxValue == curBatchEnd) {
            throw new IllegalStateException("Max value exceeded for " + seqGen.getName());
         }
      }

      return new Long[]{new Long(nextBatchStart), new Long(nextBatchEnd)};
   }

   public void removeSequence(SequenceGenerator seqGen) throws DataAccessException, IllegalStateException {
      Object oldThreadLocal = null;
      if (PersistenceInitializer.isMDS()) {
         oldThreadLocal = DBThreadLocal.get();
         DBThreadLocal.set("default");
      }

      try {
         LOGGER.log(Level.FINER, "removeSequence called for sequence name [{0}]", seqGen.getName());
         Row r = new Row("SeqGenState");
         r.set(1, seqGen.getName());
         DataAccess.delete(r);
         LOGGER.log(Level.FINER, "removeSequence completed for sequence name [{0}]", seqGen.getName());
      } finally {
         if (oldThreadLocal != null) {
            DBThreadLocal.set((HashMap)oldThreadLocal);
         }
      }
   }

   public void renameSequenceName(String oldName, String newName) throws DataAccessException {
      LOGGER.info("Going to update SeqName '" + oldName + "' to '" + newName + "' in SeqGenState table.");
      UpdateQuery uq = new UpdateQueryImpl("SeqGenState");
      uq.setUpdateColumn("SEQNAME", newName);
      Criteria criteria = new Criteria(Column.getColumn("SeqGenState", "SEQNAME"), oldName, 0);
      uq.setCriteria(criteria);
      DataAccess.update(uq);
   }
}
