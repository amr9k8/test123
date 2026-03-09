package com.adventnet.persistence.util;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Serializable;

public class RunCommand extends Thread implements Serializable {
   private boolean stdoutFlag = false;
   public String command = null;
   public StringBuffer stdout = new StringBuffer();
   public StringBuffer stderr = new StringBuffer();
   public boolean result = false;
   public int exitValue = -1;
   Process proc = null;
   RunCommand readErr = null;
   boolean finished = false;

   RunCommand() {
   }

   public RunCommand(String cmd) {
      super(cmd);
      this.command = cmd;
   }

   @Override
   public void run() {
      if (this.command == null) {
         if (this.proc == null) {
            return;
         }

         this.getStdErr();
      } else {
         this.result = this.runCommand(this.command);
      }

      this.finished = true;
   }

   public boolean runCommand(String cmd) {
      String line = null;

      Process p;
      try {
         p = Runtime.getRuntime().exec(cmd);
      } catch (Exception var21) {
         this.systemerr("Command did not execute: " + cmd + " \nException: " + var21);
         return false;
      }

      this.readErr = new RunCommand();
      this.proc = p;
      this.readErr.proc = p;
      this.readErr.stderr = this.stderr;
      this.readErr.start();
      InputStreamReader tst = new InputStreamReader(p.getInputStream());
      boolean returnValue = false;

      label116: {
         boolean itse;
         try {
            char c = (char)tst.read();
            if (c != -1) {
               this.systemout(c);
            }

            while (true) {
               if (c == -1) {
                  break label116;
               }

               if (!tst.ready()) {
                  try {
                     p.exitValue();
                     break label116;
                  } catch (IllegalThreadStateException var22) {
                     try {
                        Thread.sleep(25L);
                     } catch (InterruptedException var20) {
                     }
                  }
               } else {
                  c = (char)tst.read();
                  this.systemout(c);
               }
            }
         } catch (IOException var23) {
            System.err.println("Error running command: " + cmd + " : " + var23);
            itse = returnValue;
         } finally {
            try {
               tst.close();
            } catch (IOException var19) {
               System.err.println("RunCommand : Error closing InputStream " + var19);
            }

            p.destroy();
         }

         return itse;
      }

      if ((this.exitValue = p.exitValue()) == 0) {
         returnValue = true;
      }

      return returnValue;
   }

   boolean getStdErr() {
      String line = null;
      BufferedReader tst = new BufferedReader(new InputStreamReader(this.proc.getErrorStream()));

      try {
         long l = System.currentTimeMillis();

         while (true) {
            while (tst.ready()) {
               line = tst.readLine();
               this.systemerr(line + "\n");
            }

            try {
               this.proc.exitValue();
               break;
            } catch (IllegalThreadStateException var10) {
               try {
                  Thread.sleep(25L);
               } catch (InterruptedException var9) {
               }
            }
         }
      } catch (IOException var11) {
         System.err.println("Error running command: " + this.command + " : " + var11);

         try {
            tst.close();
         } catch (IOException var7) {
            System.err.println("RunCommand : Error closing ErrorStream " + var7);
         }

         return false;
      }

      try {
         tst.close();
      } catch (IOException var8) {
         System.err.println("RunCommand : Error closing InputStream " + var8);
      }

      return true;
   }

   private void systemout(char ch) {
      if (this.stdoutFlag) {
         System.out.print(ch);
      } else {
         this.stdout.append(ch);
      }
   }

   private void systemerr(String s) {
      if (this.stdoutFlag) {
         System.err.println(s);
      } else {
         this.stderr.append(s);
      }
   }

   public void stopCommand() {
      this.finished = true;
      this.stop();
      if (this.readErr != null) {
         this.readErr.stop();
      }

      if (this.proc != null) {
         this.proc.destroy();
      }
   }
}
