package com.zoho.mickey.tools;

import com.adventnet.mfw.ConsoleOut;
import com.zoho.net.handshake.HandShakeClient;
import com.zoho.net.handshake.HandShakePacket;
import com.zoho.net.handshake.HandShakeUtil;
import java.util.logging.Logger;

public class RuntimePatchUpdaterRequest {
   private static final Logger LOGGER = Logger.getLogger(RuntimePatchUpdaterRequest.class.getName());

   public static void main(String[] args) {
      StringBuilder sb = new StringBuilder();

      for (String arg : args) {
         LOGGER.info("request message :" + arg + "\n");
         sb.append(arg).append(' ');
      }

      jarSwap(sb.toString().trim());
   }

   public static void jarSwap(String message) {
      try {
         String host = "localhost";
         HandShakeClient handShakeClient = HandShakeUtil.getHandShakeClient(host);
         if (handShakeClient != null) {
            HandShakePacket pingMessage = handShakeClient.getPingMessageAndExit("patchUpdater " + (message == null ? "" : message));
            ConsoleOut.println(pingMessage.toString());
            LOGGER.info(pingMessage.toString());
         } else {
            ConsoleOut.println("Server Already Shutdown");
         }
      } catch (Exception var4) {
         ConsoleOut.println("Exception occurred while running RuntimePatchUpdater");
      }
   }
}
