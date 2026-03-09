package com.manageengine.adssp.server.admin;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.adventnet.persistence.StandAlonePersistence;
import com.manageengine.adssp.server.db.util.DBUtil;
import java.util.logging.Level;
import java.util.logging.Logger;

public class CloseDefaultAdminSession {
   private static Logger logger = Logger.getLogger(CloseDefaultAdminSession.class.getName());
   private static int adminAccountId = 1;

   public static void main(String[] args) throws Exception {
      try {
         removeAdminLoginSession();
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "::Exception in the CloseDefaultAdminSession::" + var2.getMessage(), (Throwable)var2);
         System.exit(-1);
      }

      System.exit(0);
   }

   private static void removeAdminLoginSession() throws Exception {
      StandAlonePersistence standAlonePersistence = new StandAlonePersistence();

      try {
         standAlonePersistence.startServer();
         UpdateQuery updateQuery = new UpdateQueryImpl("AaaAccSession");
         updateQuery.setUpdateColumn("STATUS", "CLOSED");
         Criteria criteria = new Criteria(Column.getColumn("AaaAccSession", "ACCOUNT_ID"), adminAccountId, 0);
         criteria = criteria.and(new Criteria(Column.getColumn("AaaAccSession", "STATUS"), "ACTIVE", 0));
         updateQuery.setCriteria(criteria);
         DBUtil.getPersistence().update(updateQuery);
         logger.log(Level.INFO, "All active sessions are closed for default admin successfully.");
      } catch (Exception var10) {
         logger.log(Level.SEVERE, "::Exception in the removeAdminLoginSession::" + var10.getMessage(), (Throwable)var10);
         throw new Exception(var10);
      } finally {
         try {
            standAlonePersistence.stopDB();
         } catch (Exception var9) {
            logger.log(Level.SEVERE, " :: Exception in the removeAdminLoginSession :: " + var9.getMessage(), (Throwable)var9);
            throw new Exception(var9);
         }
      }
   }
}
