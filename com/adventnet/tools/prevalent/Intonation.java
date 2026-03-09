package com.adventnet.tools.prevalent;

import java.io.File;

public final class Intonation {
   private static Intonation mget = null;

   private native String getMAC(String var1);

   private Intonation() {
   }

   public static Intonation getInstance() {
      if (mget == null) {
         mget = new Intonation();
      }

      return mget;
   }

   public String getTheMAC(String MacId) {
      return this.getMAC(MacId);
   }

   static {
      if (System.getProperty("os.name").startsWith("Sun")) {
         File f = new File(LUtil.getDir() + File.separator + LUtil.getLicenseDir() + File.separator + "libUniqueIDSO.so");
         if (f.exists()) {
            System.load(LUtil.getDir() + File.separator + "lib" + File.separator + "libUniqueIDSO.so");
         } else {
            System.loadLibrary("UniqueIDSO");
         }
      } else if (System.getProperty("os.name").startsWith("HP")) {
         System.load(LUtil.getDir() + File.separator + "lib" + File.separator + "libUniqueIDHP-UX.so");
      } else {
         try {
            System.loadLibrary("UniqueID");
         } catch (UnsatisfiedLinkError var1) {
            System.out.println("Licensing : Loading 64 bit library");
            System.loadLibrary("UniqueID_64");
         } catch (Exception var2) {
            var2.printStackTrace();
         }
      }
   }
}
