package com.manageengine.ads.fw.authentication.twofactor;

import com.adventnet.persistence.StandAlonePersistence;
import com.manageengine.ads.fw.util.CommonUtil;
import java.io.PrintWriter;
import org.json.JSONArray;

public class ResetAdminTFAEnrollment {
   public static void main(String[] args) throws Exception {
      PrintWriter out = new PrintWriter(System.out, true);
      StandAlonePersistence standAlonePersistence = new StandAlonePersistence();
      String output = "";

      try {
         standAlonePersistence.startServer();
         CommonUtil.intializeCacheRepository();
         if (ADSTwoFactorHandler.isUserEnrolledInTFA("admin", CommonUtil.getApplicationDomainName())) {
            Long userId = CommonUtil.getUserId("admin", CommonUtil.getApplicationDomainName());
            JSONArray userIds = new JSONArray();
            userIds.put(userId);
            ADSTwoFactorHandler.deleteUserEnrollment(userIds);
            output = "'admin' account TFA enrollment reset";
         } else {
            output = "'admin' account is not enrolled";
         }
      } catch (Exception var14) {
         output = "Error : " + var14;
      } finally {
         try {
            standAlonePersistence.stopDB();
         } catch (Exception var13) {
            var13.printStackTrace();
         }
      }

      out.println(output);
      System.exit(0);
   }
}
