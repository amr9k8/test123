package com.manageengine.ads.fw.websocket;

import java.util.TimerTask;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

class WebSocketTimer extends TimerTask implements WebSocketConstants {
   private static Logger logger = Logger.getLogger("ADSLogger");

   @Override
   public void run() {
      try {
         for (Long userId : WebSocketHandler.getUserHashSet()) {
            JSONObject userQuery = WebSocketHandler.getUserQuery(userId);
            JSONArray webSocketMessage = WebSocketHandler.getWebSocketMessages(userId, userQuery);
            if (webSocketMessage != null && webSocketMessage.length() > 0) {
               WebSocketHandler.sendTextMsg(webSocketMessage.toString(), userId);
            }
         }
      } catch (Exception var6) {
         logger.log(Level.INFO, "Exception in run() ", (Throwable)var6);
      }
   }
}
