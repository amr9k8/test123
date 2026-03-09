package com.adventnet.sym.adsm.common.server.util;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import java.util.ArrayList;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

public class EnrollmentNotificationUtil {
   private static Logger logger = Logger.getLogger(EnrollmentNotificationUtil.class.getName());

   public static void addToEnrollDeliveryStatus(ArrayList userList, String domainName) {
      try {
         DataObject dObj = CommonUtil.getPersistence()
            .get("SSPEnrollDeliveryStatus", new Criteria(Column.getColumn("SSPEnrollDeliveryStatus", "DOMAIN_NAME"), domainName, 0, false));
         DataObject newDObj = CommonUtil.getPersistence().constructDataObject();
         logger.log(Level.INFO, "Adding/updating SSPEnrollDeliveryStatus For " + userList.size() + " users");
         Long currTime = System.currentTimeMillis();

         for (int i = 0; i < userList.size(); i++) {
            Properties userProps = (Properties)userList.get(i);
            String objGuid = (String)userProps.get("objectGUID");
            Row r = dObj.getRow("SSPEnrollDeliveryStatus", new Criteria(Column.getColumn("SSPEnrollDeliveryStatus", "OBJECT_GUID"), objGuid, 0, false));
            if (r == null) {
               r = new Row("SSPEnrollDeliveryStatus");
               r.set("OBJECT_GUID", objGuid);
               r.set("DOMAIN_NAME", domainName);
               r.set("LAST_DELIVERED_TIME", currTime);
               newDObj.addRow(r);
            } else {
               r.set("LAST_DELIVERED_TIME", currTime);
               newDObj.updateRow(r);
            }
         }

         CommonUtil.getPersistenceLite().update(newDObj);
      } catch (Exception var9) {
         var9.printStackTrace();
      }
   }
}
