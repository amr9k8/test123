package com.adventnet.sym.adsm.common.webclient.util;

import com.manageengine.adssp.server.util.CommonUtil;
import java.util.ArrayList;
import java.util.StringTokenizer;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.apache.struts.validator.DynaValidatorForm;

public class ReportClientUtil {
   private static Logger logger = Logger.getLogger("ADMangLogger");

   public static void checkAndSetSelectAllObjectGUIDs(HttpServletRequest request, DynaValidatorForm bean) {
      try {
         ArrayList rejectedUsers = (ArrayList)bean.get("rejectedUsers");
         ArrayList selectedUsers = (ArrayList)bean.get("selectedUsers");
         String[] selectedUser = request.getParameterValues("selectedUser");
         ArrayList currentlySelected = new ArrayList();

         for (int i = 0; selectedUser != null && i < selectedUser.length; i++) {
            currentlySelected.add(selectedUser[i]);
            if (!selectedUsers.contains(selectedUser[i])) {
               selectedUsers.add(selectedUser[i]);
            }

            int index = rejectedUsers.indexOf(selectedUser[i]);
            if (index != -1) {
               rejectedUsers.remove(index);
            }
         }

         String rejectedUser = request.getParameter("rejectedUser");
         if (rejectedUser != null) {
            StringTokenizer token = new StringTokenizer(rejectedUser, ",");

            while (token.hasMoreTokens()) {
               String objectGuid = (String)token.nextElement();
               if (!currentlySelected.contains(objectGuid)) {
                  if (!rejectedUsers.contains(objectGuid)) {
                     rejectedUsers.add(objectGuid);
                  }

                  if (selectedUsers.contains(objectGuid)) {
                     selectedUsers.remove(objectGuid);
                  }
               }
            }
         }
      } catch (Exception var9) {
         var9.printStackTrace();
      }
   }

   public static String getSSPAccessMode(HttpServletRequest request) {
      return CommonUtil.getSSPAccessMode(request);
   }
}
