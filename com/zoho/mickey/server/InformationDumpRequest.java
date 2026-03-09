package com.zoho.mickey.server;

import com.adventnet.mfw.ConsoleOut;
import com.adventnet.mfw.logging.LoggerUtil;
import com.zoho.net.handshake.HandShakeClient;
import com.zoho.net.handshake.HandShakePacket;
import com.zoho.net.handshake.HandShakeUtil;
import java.util.logging.Logger;

public class InformationDumpRequest {
   public static void threadDump(String host, String message) {
      try {
         LoggerUtil.initLog("infodump");
         HandShakeClient handShakeClient = HandShakeUtil.getHandShakeClient(host);
         if (handShakeClient != null) {
            HandShakePacket pingMessage = handShakeClient.getPingMessageAndExit("InfoDump " + (message == null ? "" : message));
            Logger.getLogger(InformationDumpRequest.class.getName()).info(pingMessage.toString());
            ConsoleOut.println("Information Dump has been requested");
         } else {
            ConsoleOut.println("Server Already Shutdown");
         }
      } catch (Exception var4) {
         ConsoleOut.println("Exception occured when tried to thread dump");
         var4.printStackTrace();
      }
   }

   public static void main(String[] args) throws Exception {
      StringBuilder sb = new StringBuilder();

      for (int i = 0; i < args.length; i++) {
         sb.append(args[i]).append(' ');
      }

      threadDump("localhost", sb.toString().trim());
   }
}
