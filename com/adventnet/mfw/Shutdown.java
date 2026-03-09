package com.adventnet.mfw;

import com.adventnet.mfw.logging.LoggerUtil;
import com.zoho.net.handshake.HandShakeClient;
import com.zoho.net.handshake.HandShakePacket;
import com.zoho.net.handshake.HandShakeUtil;
import java.io.File;
import java.util.logging.Logger;

public class Shutdown {
   public Shutdown(String[] arg) throws Exception {
      String host = arg[0];

      try {
         shutdown(host);
         if (arg.length > 2 && arg[2].equalsIgnoreCase("sync")) {
            int retries = 30;
            int interval = 1000;
            if (arg.length > 4) {
               retries = Integer.parseInt(arg[3]);
               interval = Integer.parseInt(arg[4]);
            }

            Thread waitThread = new Thread(new Shutdown.ShutDownThread(retries, interval), "Shut down thread");
            waitThread.start();
            waitThread.join();
         }
      } catch (Exception var6) {
         ConsoleOut.println("Exception occured when tried to stop server");
         var6.printStackTrace();
      }
   }

   public static void shutdown(String host) throws Exception {
      try {
         HandShakeClient handShakeClient = HandShakeUtil.getHandShakeClient();
         if (handShakeClient != null) {
            HandShakePacket pingMessage = handShakeClient.getPingMessageAndExit("ShutDownML");
            Logger.getLogger(Shutdown.class.getName()).info(pingMessage.toString());
         } else if (HandShakeUtil.isLockFileExist()) {
            ConsoleOut.println("Server is already been shutdown abruptly.");
            File lock = new File(".lock");
            if (lock.exists()) {
               lock.delete();
            }
         } else {
            ConsoleOut.println("Server Already Shutdown");
         }
      } catch (Exception var3) {
         ConsoleOut.println("Exception occured when tried to stop server");
         var3.printStackTrace();
      }
   }

   public static void main(String[] arg) throws Exception {
      LoggerUtil.initLog("shutdown");
      new Shutdown(arg);
   }

   class ShutDownThread implements Runnable {
      int retries = 30;
      int interval = 1000;
      int counter = 0;

      ShutDownThread(int retries, int interval) {
         this.retries = retries;
         this.interval = interval;
      }

      @Override
      public void run() {
         File f = new File(".lock");

         while (f.exists() && this.counter < this.retries) {
            try {
               ConsoleOut.println("Waiting for Server Shutdown ...");
               Thread.sleep(this.interval);
               this.counter++;
            } catch (Exception var3) {
               var3.printStackTrace();
            }
         }

         if (f.exists()) {
            ConsoleOut.println("Server is not  Shutdown");
         } else {
            ConsoleOut.println("Server is   Shutdown");
         }
      }
   }
}
