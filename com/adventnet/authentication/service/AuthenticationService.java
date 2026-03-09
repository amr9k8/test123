package com.adventnet.authentication.service;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DeleteQuery;
import com.adventnet.ds.query.DeleteQueryImpl;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.adventnet.mfw.service.Service;
import com.adventnet.persistence.DataObject;
import com.zoho.mickey.bean.BeanHelper;
import java.util.logging.Level;
import java.util.logging.Logger;

public class AuthenticationService implements Service {
   private static final Logger LOGGER = Logger.getLogger(AuthenticationService.class.getName());

   public void create(DataObject serviceDO) throws Exception {
      LOGGER.log(Level.FINER, "authenticationservice.createService invoked");
   }

   public void start() throws Exception {
      LOGGER.log(Level.FINER, "authenticationservice.startService invoked");
      this.checkAndCloseSessions(false);
   }

   public void stop() throws Exception {
      LOGGER.log(Level.FINER, "authenticationservice.stopService invoked");
      this.checkAndCloseSessions(true);
   }

   public void destroy() throws Exception {
      LOGGER.log(Level.FINER, "authenticationservice.destroy invoked");
   }

   private void checkAndCloseSessions(boolean stop) throws Exception {
      DeleteQuery deleteQuery = new DeleteQueryImpl("AaaAccHttpSession");
      deleteQuery.addJoin(new Join("AaaAccHttpSession", "AaaAccSession", new String[]{"SESSION_ID"}, new String[]{"SESSION_ID"}, 1));
      Criteria criteria = new Criteria(Column.getColumn("AaaAccHttpSession", "SESSION_ID"), null, 1);
      criteria = criteria.and(new Criteria(Column.getColumn("AaaAccSession", "APPLICATION_SERVER"), AuthUtil.getServerName(), 0));
      deleteQuery.setCriteria(criteria);
      BeanHelper.getPersistenceBean().delete(deleteQuery);
      Criteria ct = new Criteria(Column.getColumn("AaaAccSession", "STATUS"), "ACTIVE", 0);
      ct = ct.and(new Criteria(Column.getColumn("AaaAccSession", "APPLICATION_SERVER"), AuthUtil.getServerName(), 0));
      UpdateQuery uq = new UpdateQueryImpl("AaaAccSession");
      uq.setUpdateColumn("STATUS", "CLOSED");
      uq.setCriteria(ct);
      if (stop) {
         uq.setUpdateColumn("CLOSETIME", System.currentTimeMillis());
      }

      BeanHelper.getPersistenceBean().update(uq);
   }
}
