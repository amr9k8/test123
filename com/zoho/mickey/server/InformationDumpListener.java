package com.zoho.mickey.server;

import com.adventnet.mfw.ServerInterface;
import com.zoho.net.handshake.HandShakePacket;
import com.zoho.net.handshake.HandShakeServerMessageHandler;

public class InformationDumpListener implements HandShakeServerMessageHandler {
   ServerInterface server;

   public InformationDumpListener(ServerInterface server) {
      this.server = server;
   }

   public String getResponseMessage(HandShakePacket packetFromClient) {
      String message = packetFromClient.getMessage();
      return message.startsWith("InfoDump") ? "INFO_DUMP " + message.substring(message.indexOf(" "), message.length()).trim() : "UNKNOWN_PING_MESSAGE";
   }

   public void responsePacketSent(HandShakePacket packetSentToClient) {
      String msg = packetSentToClient.getMessage();
      if (msg.startsWith("INFO_DUMP ")) {
         try {
            String className = System.getProperty("InfoDumpClass", "com.zoho.mickey.server.DefaultServerInfoDump");
            ServerInfoDump serverInfoDump = (ServerInfoDump)Thread.currentThread().getContextClassLoader().loadClass(className).newInstance();
            msg = msg.replace("INFO_DUMP ", "");
            String[] options;
            if (msg.isEmpty()) {
               options = new String[0];
            } else {
               options = msg.split(" ");
            }

            serverInfoDump.repeatDump(options);
         } catch (IllegalAccessException | ClassNotFoundException | InstantiationException var6) {
            var6.printStackTrace();
         }
      }
   }
}
