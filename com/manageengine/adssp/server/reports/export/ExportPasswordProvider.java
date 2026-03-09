package com.manageengine.adssp.server.reports.export;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.adssp.server.db.util.DBUtil;

public class ExportPasswordProvider {
   public static final String SSP_USER_EXPORT_CREDENTIALS_TABLE_NAME = "SSPUserExportCredentials";
   public static final String SSP_USER_LOGIN_ID = "LOGIN_ID";
   public static final String SSP_USER_PASSWORD = "PASSWORD";

   public static boolean isPasswordSet(long loginId) {
      return DBUtil.isRowExist("SSPUserExportCredentials", getCriteria(loginId));
   }

   public static void removeConfiguredPassword(Long loginId) throws DataAccessException {
      DBUtil.getPersistence().delete(getCriteria(loginId));
   }

   private static Criteria getCriteria(Long loginId) {
      return new Criteria(Column.getColumn("SSPUserExportCredentials", "LOGIN_ID"), loginId, 0);
   }

   public static void setPassword(Long loginId, String reportPassword) throws DataAccessException {
      DataObject dataObj = DBUtil.getPersistence().get("SSPUserExportCredentials", getCriteria(loginId));
      if (dataObj.isEmpty()) {
         Row row = new Row("SSPUserExportCredentials");
         row.set("LOGIN_ID", loginId);
         row.set("PASSWORD", reportPassword);
         dataObj.addRow(row);
      } else {
         Row row = dataObj.getFirstRow("SSPUserExportCredentials");
         row.set("PASSWORD", reportPassword);
         dataObj.updateRow(row);
      }

      DBUtil.getPersistence().update(dataObj);
   }

   public static String getPassword(Long loginId) {
      Object password = DBUtil.getColumnValue("SSPUserExportCredentials", "PASSWORD", getCriteria(loginId));
      if (password == null) {
         password = "";
      }

      return (String)password;
   }
}
