package com.adventnet.sym.adsm.common.webclient.util;

import com.adventnet.sym.adsm.common.server.reports.LicensedUsersHandler;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.logging.Level;
import java.util.logging.Logger;

public class LicensedUsersUtil {
   private static Logger logger = Logger.getLogger(LicensedUsersUtil.class.getName());
   public static String[] attrList = new String[]{"SAM_ACCOUNT_NAME", "DISPLAY_NAME", "OU_NAME", "REGISTRATION_STATUS", "DISCLAIMER_STATUS"};
   public static String[] colList = new String[]{
      "adssp.reports.common.text.sam_name",
      "adssp.reports.common.text.display_name_txt",
      "adssp.common.text.ou_name",
      "adssp.reports.audit.licensedusers.table_enroll_status",
      "adssp.reports.lincensedUsers.table_Disclaimer_status"
   };

   public static ArrayList getUsers(Hashtable props) {
      ArrayList list = new ArrayList();

      try {
         Integer reportId = Integer.parseInt((String)props.get("REPORT_ID"));
         String domainName = (String)props.get("DOMAIN_NAME");
         ArrayList ouList = (ArrayList)props.get("OU_LIST");
         list = LicensedUsersHandler.getUsers(domainName, reportId, ouList, attrList, "SAM_ACCOUNT_NAME", Boolean.TRUE, -1, -1, Boolean.TRUE, "", "");
      } catch (Exception var5) {
         logger.log(Level.SEVERE, ":: Exception in the LicensedUsersUtil::" + var5.getMessage(), (Throwable)var5);
      }

      return list;
   }
}
