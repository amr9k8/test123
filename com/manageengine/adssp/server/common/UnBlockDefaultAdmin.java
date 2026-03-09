package com.manageengine.adssp.server.common;

import com.adventnet.persistence.StandAlonePersistence;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import java.io.File;
import java.io.PrintWriter;

public class UnBlockDefaultAdmin {
   private String separator;

   public UnBlockDefaultAdmin() {
      this.separator = File.separator;
   }

   public static void main(String[] args) throws Exception {
      PrintWriter out = new PrintWriter(System.out, true);

      try {
         out.println("Unblocking default admin");
         unBlockDefaultAdmin();
      } catch (Exception var3) {
         out.println("Unblocking ADSelfService Plus default admin has failed. " + var3.getMessage());
      }
   }

   private static void unBlockDefaultAdmin() throws Exception {
      PrintWriter out = new PrintWriter(System.out, true);
      StandAlonePersistence standAlonePersistence = new StandAlonePersistence();

      try {
         standAlonePersistence.startServer();
         MFAUtil.unblockDefaultAdmin();
      } catch (Exception var10) {
         out.println("ADSelfService Plus default admin unblocking has failed. " + var10);
         throw new Exception(var10);
      } finally {
         try {
            standAlonePersistence.stopDB();
         } catch (Exception var9) {
            var9.printStackTrace();
         }
      }

      out.println("Admin Unblocked.");
      System.exit(0);
   }
}
