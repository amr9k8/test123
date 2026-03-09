package com.adventnet.tools.prevalent;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class ROperation {
   private static Logger logger = Logger.getLogger(ROperation.class.getName());
   private static ROperation rOperation = null;

   private native String getRegValuesNat(String var1, String var2);

   private native int writeRegValueNat(String var1, String var2, String var3);

   private native int removeRegValueNAt(String var1);

   private ROperation() {
   }

   public static ROperation getInstance() {
      if (rOperation == null) {
         rOperation = new ROperation();
      }

      return rOperation;
   }

   public String getRegValues(String product, String version) {
      return System.getProperty("os.name").startsWith("Win") ? this.getRegValuesNat(product, version) : this.getRegValuesUnix(product, version);
   }

   public boolean writeRegValue(String product, String version, String value) {
      int i = 0;
      if (System.getProperty("os.name").startsWith("Win")) {
         i = this.writeRegValueNat(product, version, value);
      } else {
         i = this.writeRegValueUnix(product, version, value);
      }

      return i != 0;
   }

   public static void main(String[] args) {
   }

   private String getRegValuesUnix(String product, String version) {
      if (product != null && version != null) {
         StringBuffer strBuff = new StringBuffer();
         strBuff.append("/tmp/.");
         strBuff.append(product);
         strBuff.append(version);
         File regFile = new File(strBuff.toString());
         if (regFile.exists()) {
            try {
               FileInputStream fis = new FileInputStream(regFile);
               int BUFSIZE = 1024;
               byte[] buf = new byte[1024];
               StringBuffer strBuff1 = new StringBuffer();

               int len;
               while ((len = fis.read(buf)) != -1) {
                  for (int i = 0; i < len; i++) {
                     strBuff1.append((char)buf[i]);
                  }
               }

               fis.close();
               return strBuff1.toString().trim();
            } catch (Exception var11) {
               return "NULL";
            }
         } else {
            return "NULL";
         }
      } else {
         return "NULL";
      }
   }

   private int writeRegValueUnix(String product, String version, String value) {
      if (value != null && product != null && version != null) {
         StringBuffer strBuff = new StringBuffer();
         strBuff.append("/tmp/.");
         strBuff.append(product);
         strBuff.append(version);
         File regFile = new File(strBuff.toString());

         try {
            FileOutputStream fos = new FileOutputStream(regFile);
            fos.write(value.getBytes());
            fos.flush();
            fos.close();
            return 1;
         } catch (Exception var7) {
            return 0;
         }
      } else {
         return 0;
      }
   }

   static {
      try {
         if (System.getProperty("os.name").startsWith("Win")) {
            File f = new File(LUtil.getDir() + File.separator + LUtil.getLicenseDir() + File.separator + "AdventnetOper.dll");
            if (f.exists()) {
               System.load(LUtil.getDir() + File.separator + LUtil.getLicenseDir() + File.separator + "AdventnetOper.dll");
            } else {
               System.loadLibrary("AdventnetOper");
            }
         }
      } catch (UnsatisfiedLinkError var1) {
         logger.info("Going to load 64 bit license dll");
         System.loadLibrary("AdventnetOper_64");
      } catch (Exception var2) {
         logger.log(Level.SEVERE, var2.getMessage(), (Throwable)var2);
      }
   }
}
