package com.manageengine.ads.startup.process;

import com.manageengine.ads.startup.util.StartupUtil;
import java.io.BufferedInputStream;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Enumeration;
import java.util.Vector;
import java.util.logging.Level;
import java.util.logging.Logger;

public class StreamReader implements Runnable {
   private Process proc;
   private BufferedInputStream inBufRead;
   Vector outputProcessers = new Vector();
   protected static Logger logger = Logger.getLogger("StartLog");
   private boolean isInputStream;
   private boolean ignoreNotification;

   public StreamReader(Process proc, boolean isInputStream) {
      this.isInputStream = isInputStream;
      if (isInputStream) {
         this.inBufRead = new BufferedInputStream(proc.getInputStream());
      } else {
         this.inBufRead = new BufferedInputStream(proc.getErrorStream());
      }

      this.proc = proc;
      this.ignoreNotification = false;
   }

   public StreamReader(Process proc, boolean isInputStream, boolean ignoreNotification) {
      this.isInputStream = isInputStream;
      if (isInputStream) {
         this.inBufRead = new BufferedInputStream(proc.getInputStream());
      } else {
         this.inBufRead = new BufferedInputStream(proc.getErrorStream());
      }

      this.proc = proc;
      this.ignoreNotification = ignoreNotification;
   }

   public void closeReader() {
      if (this.inBufRead != null) {
         try {
            this.inBufRead.close();
         } catch (IOException var2) {
            var2.printStackTrace();
         }
      }
   }

   public void startReading() {
      Thread readThread = new Thread(this);
      readThread.start();
   }

   public void addOutputProcesser(OutputProcesser opp) {
      this.outputProcessers.add(opp);
   }

   public void removeOutputProcesser(OutputProcesser opp) {
      this.outputProcessers.remove(opp);
   }

   private boolean notifyAndCheckFinish(String s) {
      StringBuffer buf = new StringBuffer();

      for (int i = 0; i < s.length(); i++) {
         if (s.charAt(i) != '\r') {
            buf.append(s.charAt(i));
            if (i + 1 < s.length()) {
               continue;
            }
         }

         String op = buf.toString();
         buf = new StringBuffer();
         if (!op.equals("")) {
            Enumeration enu = this.outputProcessers.elements();

            while (enu.hasMoreElements()) {
               OutputProcesser opp = (OutputProcesser)enu.nextElement();
               if (this.isInputStream) {
                  if (opp.processOutput(op)) {
                     return true;
                  }
               } else if (opp.processError(op)) {
                  return true;
               }
            }
         }
      }

      return false;
   }

   private void notifyEndString() {
      logger.log(Level.INFO, "Notifying End of process to " + this.outputProcessers);
      Enumeration enu = this.outputProcessers.elements();

      while (enu.hasMoreElements()) {
         OutputProcesser opp = (OutputProcesser)enu.nextElement();
         opp.endStringReached();
      }
   }

   private void notifyTerminate() {
      logger.log(Level.INFO, "Notifying Termination of process to " + this.outputProcessers);
      Enumeration enu = this.outputProcessers.elements();

      while (enu.hasMoreElements()) {
         OutputProcesser opp = (OutputProcesser)enu.nextElement();
         opp.terminated();
      }

      this.closeReader();
   }

   @Override
   public void run() {
      if (!this.ignoreNotification) {
         this.readAndNotify(this.proc, this.inBufRead);
      } else {
         this.read(this.proc, this.inBufRead);
      }
   }

   private String readAndNotify(Process proc, BufferedInputStream inBufRead) {
      StringBuffer strBuf = new StringBuffer();
      new StringBuffer();

      try {
         byte readChar = (byte)inBufRead.read();
         logger.log(Level.INFO, "readChar " + readChar);

         for (; readChar != -1; readChar = (byte)inBufRead.read()) {
            logger.log(Level.INFO, "readChar in  " + readChar);
            int size = inBufRead.available();
            if (size <= 0) {
               try {
                  proc.exitValue();
                  break;
               } catch (IllegalThreadStateException var11) {
                  var11.printStackTrace();
               }
            }

            byte[] b = new byte[size + 1];
            inBufRead.read(b, 1, size);
            b[0] = readChar;
            String s = new String(b);
            if (!s.trim().equals("")) {
               strBuf.append(s);
               if (this.isInputStream) {
                  StartupUtil.getInstance().printStr(s);
               } else {
                  StartupUtil.getInstance().printErrStr(s);
               }

               if (this.notifyAndCheckFinish(s)) {
                  this.notifyEndString();
                  this.waitForProcessStop();
               }
            }
         }

         int exitStatus = 0;
         logger.log(Level.INFO, "exitStatus  " + exitStatus);

         while (true) {
            try {
               proc.waitFor();
               exitStatus = proc.exitValue();
               break;
            } catch (InterruptedException var9) {
               var9.printStackTrace();
            } catch (IllegalThreadStateException var10) {
               var10.printStackTrace();
            }
         }

         logger.log(Level.INFO, "exitStatus 1  " + exitStatus);
         if (this.isInputStream) {
            this.notifyTerminate();
         }
      } catch (IOException var12) {
         this.closeReader();
         var12.printStackTrace();
      }

      return strBuf.toString();
   }

   private void waitForProcessStop() {
      Thread waitForTh = new Thread() {
         @Override
         public void run() {
            while (true) {
               try {
                  StreamReader.this.proc.waitFor();
                  StreamReader.this.proc.exitValue();
                  if (StreamReader.this.isInputStream) {
                     StreamReader.this.notifyTerminate();
                  }
               } catch (InterruptedException var2) {
                  var2.printStackTrace();
                  continue;
               } catch (IllegalThreadStateException var3) {
                  var3.printStackTrace();
                  continue;
               } catch (Exception var4) {
               }

               return;
            }
         }
      };
      waitForTh.start();
   }

   private void read(Process process, BufferedInputStream inBufRead) {
      try {
         BufferedReader br = new BufferedReader(new InputStreamReader(inBufRead));
         String data = null;

         while ((data = br.readLine()) != null) {
            logger.log(Level.INFO, data);
         }

         br.close();
      } catch (Exception var5) {
         var5.printStackTrace();
      }
   }
}
