package com.manageengine.adssp.server.selfservice.passwordsync;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DeleteQueryImpl;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.adssp.server.db.util.DBUtil;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class SSPSelfServiceQueueHandler {
   public static final String OPERATION_QUEUE_TABLE = "SSPSelfServiceQueue";
   public static final String QUEUE_ID = "QUEUE_ID";
   public static final String USER_NAME = "USER_NAME";
   public static final String DOMAIN_NAME = "DOMAIN_NAME";
   public static final String OPERATION_NAME = "OPERATION_NAME";
   public static final String OPERATION_ID = "OPERATION_ID";
   public static final String SSP_OPERATION_TABLE = "SSPSelfServiceOperation";
   private static Hashtable<String, Long> selfServiceOperationDetails = null;
   private static Logger logger = Logger.getLogger(SSPSelfServiceQueueHandler.class.getName());

   public static Object addOperationToQueue(String userName, String domainName, String operation) {
      Object queueId = null;

      try {
         DataObject dataObject = DBUtil.getPersistence().constructDataObject();
         Row row = new Row("SSPSelfServiceQueue");
         row.set("USER_NAME", userName);
         row.set("DOMAIN_NAME", domainName);
         row.set("OPERATION_ID", getOperationId(operation));
         queueId = row.get("QUEUE_ID");
         dataObject.addRow(row);
         DBUtil.getPersistence().add(dataObject);
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "addOperationToQueue Exception :-", var6.getMessage());
      }

      return queueId;
   }

   public static boolean isOperationExistForUser(String userName, String domainName, List<String> operations) {
      Criteria criteria = new Criteria(Column.getColumn("SSPSelfServiceQueue", "USER_NAME"), userName, 0);
      criteria = criteria.and(new Criteria(Column.getColumn("SSPSelfServiceQueue", "DOMAIN_NAME"), domainName, 0));
      List<Long> operationIds = new ArrayList<>();

      for (String operationName : operations) {
         operationIds.add(getOperationId(operationName));
      }

      criteria = criteria.and(new Criteria(Column.getColumn("SSPSelfServiceQueue", "OPERATION_ID"), operationIds.toArray(), 8));
      return isOperationExistForUser(criteria);
   }

   public static boolean isOperationExistForUser(String userName, String domainName, String operation) {
      return isOperationExistForUser(getCriteria(userName, domainName, operation));
   }

   public static boolean isOperationExistForUser(Criteria criteria) {
      try {
         DataObject dataObject = DBUtil.getDataObject("SSPSelfServiceQueue", criteria);
         return !dataObject.isEmpty();
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "isOperationExistForUser Exception :-", var2.getMessage());
         return false;
      }
   }

   public static void deleteFromSelfServiceQueue(String userName, String domainName, String operation) {
      try {
         DBUtil.getPersistence().delete(getCriteria(userName, domainName, operation));
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "deleteFromSelfServiceQueue Exception :-", var4.getMessage());
      }
   }

   public static void clearSelfServiceQueue() {
      try {
         DBUtil.getPersistence().delete(new DeleteQueryImpl("SSPSelfServiceQueue"));
      } catch (Exception var1) {
         logger.log(Level.SEVERE, "clearSelfServiceQueue Exception :-", var1.getMessage());
      }
   }

   private static Criteria getCriteria(String userName, String domainName, String operation) {
      Criteria criteria = new Criteria(Column.getColumn("SSPSelfServiceQueue", "USER_NAME"), userName, 0);
      criteria = criteria.and(new Criteria(Column.getColumn("SSPSelfServiceQueue", "DOMAIN_NAME"), domainName, 0));
      return criteria.and(new Criteria(Column.getColumn("SSPSelfServiceQueue", "OPERATION_ID"), getOperationId(operation), 0));
   }

   public static Long getOperationId(String operationName) {
      if (selfServiceOperationDetails == null) {
         getSelfServiceOperationDetails();
      }

      return selfServiceOperationDetails.get(operationName);
   }

   public static Hashtable getSelfServiceOperationDetails() {
      try {
         selfServiceOperationDetails = new Hashtable<>();
         DataObject dataObject = DBUtil.getPersistenceLite().get("SSPSelfServiceOperation", (Criteria)null);
         Iterator iterator = dataObject.getRows("SSPSelfServiceOperation");

         while (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            selfServiceOperationDetails.put((String)row.get("OPERATION_NAME"), (Long)row.get("OPERATION_ID"));
         }
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "getSelfServiceOperationDetails Exception :-", var3.getMessage());
      }

      return selfServiceOperationDetails;
   }
}
