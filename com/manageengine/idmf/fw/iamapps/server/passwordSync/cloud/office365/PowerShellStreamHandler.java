package com.manageengine.idmf.fw.iamapps.server.passwordSync.cloud.office365;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.util.logging.Level;
import java.util.logging.Logger;

public class PowerShellStreamHandler implements Runnable {
   private static Logger logger = Logger.getLogger("IDMFLogger");
   private String message;
   public String output;
   private BufferedReader reader;

   public PowerShellStreamHandler(InputStream inputStream, PrintStream out) {
      this.reader = new BufferedReader(new InputStreamReader(inputStream));
      this.message = null != this.message ? this.message : "";
   }

   @Override
   public void run() {
      try {
         while (true) {
            String line;
            if (null != (line = this.reader.readLine())) {
               this.output = this.output + this.message + line;
            } else {
               this.reader.close();
               break;
            }
         }
      } catch (IOException var3) {
         logger.log(Level.INFO, "Exception :: ", (Throwable)var3);
      }
   }
}
