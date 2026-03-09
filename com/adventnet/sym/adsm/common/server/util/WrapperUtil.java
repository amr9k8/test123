package com.adventnet.sym.adsm.common.server.util;

import java.io.BufferedReader;
import java.io.InputStreamReader;

public class WrapperUtil {
   public static final String SERVICE_NAME = "ManageEngine ADSelfService Plus Service";
   public static boolean isServiceInstalled = false;
   private static int setInstallStatus = 0;

   public static boolean isInstalledAsService() {
      try {
         if (setInstallStatus == 0) {
            Process p = Runtime.getRuntime().exec("cmd /c start /b wrapper.exe -q ..\\conf\\wrapper.conf");
            BufferedReader reader = new BufferedReader(new InputStreamReader(p.getInputStream()));

            for (String line = reader.readLine(); line != null; line = reader.readLine()) {
               if (line.contains("ManageEngine ADSelfService Plus Service") && !line.contains("not installed")) {
                  isServiceInstalled = true;
                  break;
               }
            }

            setInstallStatus = 1;
         }
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return isServiceInstalled;
   }

   public static void installAsService() {
      try {
         Runtime.getRuntime().exec("cmd /c start /b wrapper.exe -i ..\\conf\\wrapper.conf");
         setInstallStatus = 1;
         isServiceInstalled = true;
      } catch (Exception var1) {
         var1.printStackTrace();
      }
   }
}
