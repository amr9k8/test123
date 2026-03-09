package com.adventnet.persistence.fos;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DerivedColumn;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.adventnet.mfw.Starter;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/** @deprecated */
public class DBUtil {
   private static final Logger LOG = Logger.getLogger(DBUtil.class.getName());
   private static FOSConfig config;

   public static void initialize(FOSConfig configuration) {
      if (config == null) {
         config = configuration;
      } else {
         LOG.log(Level.INFO, "DBUtil.config is already initialized.. hence ignoring");
      }
   }

   protected static void addentry(String ipaddr) throws DataAccessException {
      DataObject dobj = DataAccess.get("FOSNodeDetails", (Criteria)null);
      assertEntry(dobj);
      Criteria c = new Criteria(new Column("FOSNodeDetails", "IP"), ipaddr, 0);
      Row entry = dobj.getRow("FOSNodeDetails", c);
      if (entry == null) {
         LOG.log(Level.FINER, "Adding entry for IP [ {0} ]", new Object[]{ipaddr});
         Row r = new Row("FOSNodeDetails");
         r.set("IP", ipaddr);
         r.set("COUNTER", 0);
         r.set("STATUS", "alive");
         r.set("REPLICATION_STATE", "none");
         r.set("BUILD_NUMBER", config.versionHandler().getCurrentBuildNumber());
         dobj.addRow(r);
      } else {
         LOG.log(Level.FINER, "Updating entry for IP [ {0} ]", new Object[]{ipaddr});
         entry.set(3, "alive");
         dobj.updateRow(entry);
      }

      DataAccess.update(dobj);
   }

   protected static void assertBuildNumber() throws DataAccessException {
      DataObject dobj = getMaxBuildNumberDO();
      LOG.log(Level.FINER, " Build number check : {0}", new Object[]{dobj});
      if (!dobj.isEmpty()) {
         Long latestBuildNumber = Long.parseLong(dobj.getFirstValue("FOSNodeDetails", "BUILD_NUMBER").toString());
         LOG.log(Level.INFO, "FOS config: " + config);
         long currentBuildNumber = config.versionHandler().getCurrentBuildNumber();
         Criteria cr = new Criteria(new Column("FOSNodeDetails", "IP"), config.ipaddr(), 0);
         if (dobj.getRow("FOSNodeDetails", cr) == null) {
            LOG.log(
               Level.FINER, "Latest build number in DB : {0}  Current build Number by version Handler {1}", new Object[]{latestBuildNumber, currentBuildNumber}
            );
            if (currentBuildNumber != latestBuildNumber) {
               if (currentBuildNumber < latestBuildNumber) {
                  throw new IllegalStateException(
                     "Other node in the system has higher build number ["
                        + latestBuildNumber
                        + "]. Pull the changes from the other node using Replication script and restart the product "
                  );
               }

               deleteServerStatusEntry();
               throw new IllegalStateException("Invalid scenario. Cannot add the node with hidh build number than latestbuildnumber into FOS system");
            }

            LOG.log(Level.INFO, "Pulling has been done. Hence updating the build number");
            updateBuildNumber(config.ipaddr(), latestBuildNumber);
         } else if (config.versionHandler().getCurrentBuildNumber() > latestBuildNumber) {
            throw new IllegalStateException("Build number returned by version handler is greater than DB's value. This may be due to PPM revert failure");
         }
      }
   }

   private static void assertEntry(DataObject dobj) throws DataAccessException {
      Iterator it = dobj.getRows("FOSNodeDetails");
      int totalCount = 0;

      while (it.hasNext()) {
         Row row = (Row)it.next();
         String status = (String)row.get("STATUS");
         if (!row.get("IP").toString().equals(config.ipaddr())) {
            totalCount++;
         }
      }

      LOG.log(Level.FINER, "Number of nodes present in fos system :{0}", new Object[]{totalCount});
      if (totalCount > 1) {
         deleteServerStatusEntry();
         throw new IllegalStateException("Already two nodes present in the FOS System with alive or serving state");
      }
   }

   private static void deleteServerStatusEntry() throws DataAccessException {
      long serverId = Starter.getServerInstance().getServerID();
      LOG.log(Level.INFO, "Deleting host entry {0} in server status table. serverid: {0}", new Object[]{serverId});
      Criteria cr = new Criteria(new Column("ServerStatus", "SERVERID"), serverId, 0);
      DataAccess.delete("ServerStatus", cr);
   }

   public static DataObject getMaxBuildNumberDO() throws DataAccessException {
      SelectQuery sq = new SelectQueryImpl(Table.getTable("FOSNodeDetails"));
      sq.addSelectColumn(new Column("FOSNodeDetails", "*"));
      SelectQuery subQuery = new SelectQueryImpl(Table.getTable("FOSNodeDetails"));
      Column col = new Column("FOSNodeDetails", "BUILD_NUMBER").maximum();
      subQuery.addSelectColumn(col);
      Column dc = new DerivedColumn("BUILD_NUMBER", subQuery);
      Criteria c = new Criteria(new Column("FOSNodeDetails", "BUILD_NUMBER"), dc, 0);
      sq.setCriteria(c);
      return DataAccess.get(sq);
   }

   protected static void removeEntry(String ipaddr, String hostName) throws DataAccessException {
      Criteria c = new Criteria(new Column("FOSNodeDetails", "IP"), ipaddr, 0);
      LOG.log(Level.INFO, "Deleteing entry of ip:[ {0} ] in fos table", new Object[]{ipaddr});
      DataAccess.delete("FOSNodeDetails", c);
      LOG.log(Level.INFO, "Deleting host entry {0} in server table", new Object[]{ipaddr});
      Criteria cr = new Criteria(new Column("ServerStatus", "SERVERNAME"), hostName, 0);
      DataAccess.delete("ServerStatus", cr);
   }

   private static void checkInconsistency(DataObject dobj) throws DataAccessException {
      Criteria c = new Criteria(new Column("FOSNodeDetails", "STATUS"), "serving", 0);
      Iterator it = dobj.getRows("FOSNodeDetails", c);

      int servingCnt;
      for (servingCnt = 0; it.hasNext(); servingCnt++) {
         it.next();
      }

      if (servingCnt > 1) {
         throw new IllegalStateException("Two nodes cannot be in serving state..");
      }
   }

   protected static void updateCounter(String ipaddr) throws InterruptedException {
      int retryCount = 0;

      while (true) {
         try {
            DataObject dobj = DataAccess.get("FOSNodeDetails", (Criteria)null);
            checkInconsistency(dobj);
            Criteria c = new Criteria(new Column("FOSNodeDetails", "IP"), ipaddr, 0);
            Row row = dobj.getRow("FOSNodeDetails", c);
            if (row == null) {
               throw new IllegalStateException("Row not found for current ip :[" + ipaddr + "]. for updating counter");
            }

            if (row.get("STATUS").equals("down")) {
               throw new IllegalStateException("Cannot update counter value for the row with 'down' status");
            }

            long val = (Long)row.get(2);
            LOG.log(Level.FINEST, "Updating heart beat. Value : [ {0} ]", new Object[]{val});
            row.set(2, val + 1L);
            dobj.updateRow(row);
            DataAccess.update(dobj);
            LOG.log(Level.FINEST, "Row fetched::[ {0} ]", new Object[]{row.toString()});
            return;
         } catch (DataAccessException var7) {
            if (++retryCount >= config.dbFailureRetryCount()) {
               throw new RuntimeException("Updating counter in Table :: FOSNodeDetails failed after retryng " + config.dbFailureRetryCount() + " times.", var7);
            }

            LOG.log(Level.SEVERE, "Updating counter in fos table failed, Retrying after {0} seconds", new Object[]{config.dbRetryInterval()});
            Thread.sleep(config.dbRetryInterval() * 1000);
         }
      }
   }

   protected static String getPeerStatus(String peerIP) throws InterruptedException, DataAccessException {
      Criteria c = new Criteria(new Column("FOSNodeDetails", "IP"), peerIP, 0);
      DataObject d = getFOSDO(c);
      return d.isEmpty() ? null : d.getRow("FOSNodeDetails").get(3).toString();
   }

   protected static String getReplicationState(String peerIP) throws InterruptedException, DataAccessException {
      Criteria c = new Criteria(new Column("FOSNodeDetails", "IP"), peerIP, 0);
      DataObject d = getFOSDO(c);
      return d.isEmpty() ? null : d.getRow("FOSNodeDetails").get("REPLICATION_STATE").toString();
   }

   protected static long getCounterValue(String ipaddr) throws DataAccessException, InterruptedException {
      Criteria c = new Criteria(new Column("FOSNodeDetails", "IP"), ipaddr, 0);
      DataObject d = getFOSDO(c);
      return d.isEmpty() ? -1L : (Long)d.getRow("FOSNodeDetails").get(2);
   }

   public static List getHealthStatus(String ipaddr) throws FOSException {
      try {
         List<String> status = new ArrayList<>();
         Criteria c = new Criteria(new Column("FOSNodeDetails", "IP"), ipaddr, 0);
         DataObject d = getFOSDO(c);
         if (d.isEmpty()) {
            status.add(null);
            status.add("-1");
         } else {
            status.add(d.getRow("FOSNodeDetails").get(3).toString());
            status.add(d.getRow("FOSNodeDetails").get(2).toString());
         }

         return status;
      } catch (Exception var4) {
         var4.printStackTrace();
         throw new FOSException(FOSErrorCode.ERROR_GETTING_HEALTHSTATUS_FROM_DB, var4.getMessage());
      }
   }

   protected static String getServingNodeIP() throws InterruptedException, DataAccessException {
      Criteria c = new Criteria(new Column("FOSNodeDetails", "STATUS"), "serving", 0);
      DataObject d = getFOSDO(c);
      return d.isEmpty() ? null : d.getRow("FOSNodeDetails").get(1).toString();
   }

   protected static String getOtherNodeIP(boolean aliveNodesOnly) throws InterruptedException, DataAccessException, FOSException {
      Criteria c = new Criteria(new Column("FOSNodeDetails", "IP"), config.ipaddr(), 1);
      if (aliveNodesOnly) {
         Criteria c1 = new Criteria(new Column("FOSNodeDetails", "STATUS"), "alive", 0);
         Criteria c2 = new Criteria(new Column("FOSNodeDetails", "STATUS"), "serving", 0);
         c2 = c2.or(c1);
         c = c2.and(c);
      }

      DataObject d = getFOSDO(c);
      if (d.isEmpty()) {
         return null;
      } else if (d.size("FOSNodeDetails") > 1) {
         throw new FOSException(FOSErrorCode.ERROR_MISC, "more than one (alive)node is returned :: {0}" + new Object[]{d});
      } else {
         return d.getRow("FOSNodeDetails").get("IP").toString();
      }
   }

   protected static String getLastServingIP() throws DataAccessException {
      SelectQuery sq = new SelectQueryImpl(Table.getTable("FOSNodeDetails"));
      sq.addSelectColumn(new Column("FOSNodeDetails", "*"));
      SortColumn sc = new SortColumn("FOSNodeDetails", "LASTSERVINGTIME", false);
      sq.addSortColumn(sc);
      DataObject dobj = DataAccess.get(sq);
      LOG.log(Level.FINER, " Last serving ip : {0}", new Object[]{dobj});
      return dobj.getRow("FOSNodeDetails") != null ? (String)dobj.getRow("FOSNodeDetails").get("IP") : null;
   }

   protected static DataObject getFOSDO(Criteria c) throws InterruptedException {
      int retryCount = 0;

      while (true) {
         try {
            return DataAccess.get("FOSNodeDetails", c);
         } catch (Exception var3) {
            if (++retryCount >= config.dbFailureRetryCount()) {
               throw new RuntimeException("Get DO operation in Table :: FOSNodeDetails failed after retryng " + config.dbFailureRetryCount() + " times.", var3);
            }

            LOG.log(Level.SEVERE, "Get DO operation from fos table failed. Retrying after {0} seconds", new Object[]{config.dbRetryInterval()});
            Thread.sleep(config.dbRetryInterval() * 1000);
         }
      }
   }

   public static void updateBuildNumber(String ipaddr, Long number) throws DataAccessException {
      UpdateQuery query = new UpdateQueryImpl("FOSNodeDetails");
      Criteria c = new Criteria(new Column("FOSNodeDetails", "IP"), ipaddr, 0);
      query.setCriteria(c);
      query.setUpdateColumn("BUILD_NUMBER", number);
      LOG.log(Level.FINER, "Update status for ip:[ {0} ] build_number: [ {1} ]", new Object[]{ipaddr, number});
      DataAccess.update(query);
   }

   public static void updateServingTime(String ipaddr) throws DataAccessException {
      UpdateQuery query = new UpdateQueryImpl("FOSNodeDetails");
      Criteria c1 = new Criteria(new Column("FOSNodeDetails", "IP"), ipaddr, 0);
      query.setCriteria(c1);
      Column updCol = Column.createFunction("SYSDATE");
      updCol.setType(93);
      LOG.log(Level.FINER, "Updating serving time for IPaddr :[ {0} ]  updcol :[ {1} ]", new Object[]{ipaddr, updCol});
      query.setUpdateColumn("LASTSERVINGTIME", updCol);
      DataAccess.update(query);
   }

   protected static void updateReplState(String ipaddr, String status) throws DataAccessException {
      UpdateQuery query = new UpdateQueryImpl("FOSNodeDetails");
      Criteria c1 = new Criteria(new Column("FOSNodeDetails", "IP"), ipaddr, 0);
      query.setCriteria(c1);
      query.setUpdateColumn("REPLICATION_STATE", status);
      LOG.log(Level.FINER, "updating replstate for ip :[ {0} ] status:[ {1} ]", new Object[]{ipaddr, status});
      DataAccess.update(query);
   }

   protected static void updateStatus(String ipaddr, String status) throws DataAccessException {
      UpdateQuery query = new UpdateQueryImpl("FOSNodeDetails");
      Criteria c1 = new Criteria(new Column("FOSNodeDetails", "IP"), ipaddr, 0);
      query.setCriteria(c1);
      query.setUpdateColumn("STATUS", status);
      LOG.log(Level.FINER, "updating status for ip :[ {0} ] status:[ {1} ]", new Object[]{ipaddr, status});
      DataAccess.update(query);
   }
}
