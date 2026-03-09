package com.manageengine.ads.fw.common.delegation;

import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class TechnicianCredential {
   private static final String ADS_TECHNICIAN_CRED = "ADSTechnicianCredentials";
   private static final Logger LOGGER = Logger.getLogger(TechnicianCredential.class.getName());

   public static JSONObject getTechnicianCredentials(Long userId) throws Exception {
      JSONObject technician = null;

      try {
         Criteria cr = new Criteria(Column.getColumn("ADSTechnicianCredentials", "USER_ID"), userId, 0);
         DataObject dO = ObjectFactory.getInstance().getDBAdapter().getPersistenceObject().get("ADSTechnicianCredentials", cr);
         if (!dO.isEmpty()) {
            technician = new JSONObject();
            Row row = dO.getFirstRow("ADSTechnicianCredentials");

            for (String col : row.getColumns()) {
               if (row.get(col) != null) {
                  technician.put(col, row.get(col));
               }
            }
         }
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception occured in TechnicianCredential.getTechnicianCredentials ", (Throwable)var8);
      }

      return technician;
   }

   public static void setTechnicianCredentials(JSONObject credObject) throws Exception {
      try {
         Long userId = credObject.getLong("USER_ID");
         Criteria cr = new Criteria(Column.getColumn("ADSTechnicianCredentials", "USER_ID"), userId, 0);
         DataObject dO = ObjectFactory.getInstance().getDBAdapter().getPersistenceObject().get("ADSTechnicianCredentials", cr);
         Row row = dO.isEmpty() ? new Row("ADSTechnicianCredentials") : dO.getRow("ADSTechnicianCredentials");

         for (String col : row.getColumns()) {
            if (credObject.has(col)) {
               row.set(col, MetaDataUtil.convert(credObject.optString(col, null), row.getColumnType(col)));
            }
         }

         if (dO.isEmpty()) {
            dO.addRow(row);
         } else {
            dO.updateRow(row);
         }

         ObjectFactory.getInstance().getDBAdapter().getPersistenceObject().update(dO);
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception occured in TechnicianCredential.setTechnicianCredentials ", (Throwable)var8);
      }
   }
}
