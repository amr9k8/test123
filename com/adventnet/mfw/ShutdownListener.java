package com.adventnet.mfw;

import com.zoho.net.handshake.HandShakePacket;
import com.zoho.net.handshake.HandShakeServerMessageHandler;
import java.util.logging.Level;

class ShutdownListener implements HandShakeServerMessageHandler {
   private ServerInterface server;

   public ShutdownListener(ServerInterface server) {
      this.server = server;
   }

   public String getResponseMessage(HandShakePacket packetFromClient) {
      if (packetFromClient.getMessage().equals("ShutDownML")) {
         System.out.println("ShutDown signal received.");
         return "SHUTDOWN_SIGNAL_RECEIVED";
      } else {
         return "UNKNOWN_PING_MESSAGE";
      }
   }

   public void responsePacketSent(HandShakePacket packetSentToClient) {
      System.out.println(packetSentToClient);
      if (packetSentToClient.getMessage().equals("SHUTDOWN_SIGNAL_RECEIVED")) {
         System.out.println("Server shutdown using stop script");
         Starter.extshutdown = true;
         Starter.getLogger().log(Level.INFO, "ShutDownML is received");

         try {
            this.server.shutDown(true);
         } catch (Exception var3) {
            var3.printStackTrace();
         }
      }
   }
}
