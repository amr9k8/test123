package com.manageengine.ads.fw.websocket;

import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpSession;
import javax.websocket.EndpointConfig;
import javax.websocket.OnClose;
import javax.websocket.OnError;
import javax.websocket.OnMessage;
import javax.websocket.OnOpen;
import javax.websocket.Session;
import javax.websocket.server.ServerEndpoint;
import org.json.JSONObject;

@ServerEndpoint(value = "/websocketserver", configurator = WebsockeHttpSessionConfigurator.class)
public class WebsocketServer implements WebSocketConstants {
   private static Logger logger = Logger.getLogger("ADSLogger");

   @OnOpen
   public void onOpen(Session session, EndpointConfig config) throws IOException {
      Long userID = (Long)config.getUserProperties().get("USER_ID");
      HttpSession httpSession = (HttpSession)config.getUserProperties().get("HTTP_SESSION");
      session.getUserProperties().put("USER_ID", userID);
      session.getUserProperties().put("HTTP_SESSION", httpSession);
      JSONObject queryParams = WebSocketHandler.getUserQuery(session.getQueryString());
      WebSocketHandler.scheduleNewTask(session, userID, queryParams);
      WebSocketHandler.sendTextMsg("connected", session);
      logger.log(Level.INFO, "Open websocket server Connection ...");
   }

   @OnClose
   public void onClose(Session session) throws IOException {
      Long userId = (Long)session.getUserProperties().get("USER_ID");
      WebSocketHandler.closeSocketConnection(session, userId);
      WebSocketHandler.sendTextMsg("closed", session);
      logger.log(Level.INFO, "Close websocket server Connection ...");
   }

   @OnMessage
   public void onMessage(Session session, String message) {
      try {
         JSONObject messageObj = new JSONObject(message);
         if (messageObj.has("WEBSOCKET_NAME")) {
            Long userId = (Long)session.getUserProperties().get("USER_ID");
            JSONObject webSocketMessages = WebSocketHandler.getOnClientMessages(session, messageObj.optString("WEBSOCKET_NAME"), messageObj, userId);
            if (webSocketMessages != null && webSocketMessages.length() > 0) {
               WebSocketHandler.sendTextMsg(webSocketMessages.toString(), userId);
            }
         }
      } catch (Exception var6) {
         logger.log(Level.INFO, "Exception in onMessage() ", (Throwable)var6);
      }
   }

   @OnError
   public void onError(Session session, Throwable e) throws IOException {
      WebSocketHandler.sendTextMsg(e.getMessage(), session);
      logger.log(Level.INFO, "Socket Server Error msg ", e);
   }
}
