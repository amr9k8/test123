package com.manageengine.ads.fw.authentication;

import com.adventnet.persistence.StandAlonePersistence;
import com.manageengine.ads.fw.util.CommonUtil;
import java.io.PrintWriter;

public class AccountUnblockHandler {
   public static void main(String[] args) throws Exception {
      if (args[0] != null && args[0].equals("unblockAccount")) {
         if (args.length > 1 && args[1] != null) {
            System.setProperty("server.home", args[1]);
         }

         unblockAccount();
      }
   }

   private static void unblockAccount() throws Exception {
      PrintWriter out = new PrintWriter(System.out, true);
      StandAlonePersistence standAlonePersistence = new StandAlonePersistence();

      try {
         standAlonePersistence.startServer();
         CommonUtil.intializeCacheRepository();
         ADSAuthenticatorUtil.unblockAdminAccount();
      } catch (Exception var10) {
         out.println("Error while unblocking admin account: " + var10);
         throw new Exception(var10);
      } finally {
         try {
            standAlonePersistence.stopDB();
         } catch (Exception var9) {
            var9.printStackTrace();
         }
      }

      out.println("'admin' account unblocked");
      System.exit(0);
   }
}
