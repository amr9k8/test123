package com.manageengine.ads.fw.websocket;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.db.DBUtil;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;
import java.util.Timer;
import java.util.TimerTask;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.websocket.Session;
import org.json.JSONArray;
import org.json.JSONObject;

public class WebSocketHandler implements WebSocketConstants {
   private static Logger logger = Logger.getLogger("ADSLogger");
   private static JSONObject webSocketDetails = null;
   private static TimerTask task = null;
   private static Set<Long> socketUsersHashSet = new HashSet<>();
   private static HashMap<Long, ArrayList> userSessionMap = new HashMap<>();
   private static HashMap<Long, JSONObject> userQuery = new HashMap<>();
   private static JSONObject websocketClassObjDetail = null;

   public static void scheduleNewTask(Session session, Long userId, JSONObject queryParams) {
      try {
         socketUsersHashSet.add(userId);
         queryParams.put("SOCKET_SESSION", session);
         userQuery.put(userId, queryParams);
         if (userSessionMap.containsKey(userId)) {
            ArrayList<Session> socketSessionsList = userSessionMap.get(userId);
            socketSessionsList.add(session);
            userSessionMap.put(userId, socketSessionsList);
         } else {
            ArrayList<Session> socketSessionsList = new ArrayList<>();
            socketSessionsList.add(session);
            userSessionMap.put(userId, socketSessionsList);
         }

         if (task == null) {
            websocketClassObjDetail = getWebSocketClassObjDetails();
            Timer timer = new Timer();
            task = new WebSocketTimer();
            timer.schedule(task, 0L, 5000L);
         }
      } catch (Exception var4) {
         logger.log(Level.INFO, "Exception in scheduleNewTask() ", (Throwable)var4);
      }
   }

   public static Set getUserHashSet() {
      return socketUsersHashSet;
   }

   public static JSONObject getUserQuery(Long userId) {
      return userQuery.get(userId);
   }

   public static void closeSocketConnection(Session session, Long userId) {
      try {
         if (userSessionMap.containsKey(userId)) {
            ArrayList<Session> socketSessionsList = userSessionMap.get(userId);
            socketSessionsList.remove(session);
            if (socketSessionsList.isEmpty()) {
               userSessionMap.remove(userId);
               socketUsersHashSet.remove(userId);
            }
         }

         if (userSessionMap.size() == 0) {
            cancelWebSocketTask();
         }
      } catch (Exception var3) {
         logger.log(Level.INFO, "Exception in closeSocketConnection() ", (Throwable)var3);
      }
   }

   public static void cancelWebSocketTask() {
      if (task != null) {
         task.cancel();
         task = null;
      }
   }

   public static JSONObject getUserQuery(String query) {
      JSONObject userQuery = new JSONObject();

      try {
         if (query != null) {
            String[] params = query.split("&");

            for (String param : params) {
               String[] nameval = param.split("=");
               userQuery.put(nameval[0], nameval[1]);
            }
         }
      } catch (Exception var8) {
         logger.log(Level.INFO, "Exception in getUserQuery() ", (Throwable)var8);
      }

      return userQuery;
   }

   public static void sendTextMsg(String textMsg, Session session) throws IOException {
      if (session.isOpen()) {
         session.getBasicRemote().sendText(textMsg);
      }
   }

   public static void sendTextMsg(String textMsg, Long userId) throws IOException {
      try {
         if (userSessionMap.containsKey(userId)) {
            for (Session socketSession : userSessionMap.get(userId)) {
               if (socketSession.isOpen()) {
                  socketSession.getBasicRemote().sendText(textMsg);
               }
            }
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, "Exception in sendTextMsg() ", (Throwable)var5);
      }
   }

   public static Long getWebSocketId(String webSocketName) {
      Long webSocketId = null;
      String tableName = "ADSWebSocketConfig";

      try {
         Criteria c = new Criteria(Column.getColumn(tableName, "WEBSOCKET_NAME"), webSocketName, 0);
         webSocketId = (Long)DBUtil.getColumnValue(tableName, "WEBSOCKET_ID", c);
      } catch (Exception var4) {
         logger.log(Level.INFO, "Exception in getWebSocketId ", (Throwable)var4);
      }

      return webSocketId;
   }

   public static JSONObject getWebSocketDetails() {
      if (webSocketDetails != null) {
         return webSocketDetails;
      } else {
         JSONObject params = new JSONObject();
         String tableName = "ADSWebSocketConfig";

         try {
            Iterator it = DBUtil.getRows(tableName, (Criteria)null);

            while (it != null && it.hasNext()) {
               Row row = (Row)it.next();
               params.put((String)row.get("WEBSOCKET_NAME"), row.get("WEBSOCKET_CLASS"));
            }
         } catch (Exception var4) {
            logger.log(Level.INFO, "", (Throwable)var4);
         }

         return params;
      }
   }

   public static JSONObject getWebSocketClassObjDetails() {
      if (WebSocketHandler.websocketClassObjDetail != null) {
         return WebSocketHandler.websocketClassObjDetail;
      } else {
         JSONObject websocketClassObjDetail = new JSONObject();

         try {
            webSocketDetails = getWebSocketDetails();
            Iterator<String> keys = webSocketDetails.keys();

            while (keys.hasNext()) {
               String key = keys.next();
               String implClass = webSocketDetails.optString(key, null);
               if (implClass != null) {
                  WebsocketInterface websocketInterfaceclass = (WebsocketInterface)Class.forName(implClass).newInstance();
                  websocketClassObjDetail.put(key, websocketInterfaceclass);
               }
            }
         } catch (Exception var5) {
            logger.log(Level.INFO, "Exception in getWebSocketClassObjDetails() ", (Throwable)var5);
         }

         return websocketClassObjDetail;
      }
   }

   public static JSONArray getWebSocketMessages(Long userId, JSONObject userQuery) {
      JSONArray webSocketMessages = new JSONArray();

      try {
         websocketClassObjDetail = getWebSocketClassObjDetails();
         Iterator<String> keys = websocketClassObjDetail.keys();

         while (keys.hasNext()) {
            String key = keys.next();
            WebsocketInterface websocketInterfaceclass = (WebsocketInterface)websocketClassObjDetail.get(key);
            JSONObject webSocketMessage = new JSONObject();
            JSONArray socketMessages = websocketInterfaceclass.getWebSocketData(userId, userQuery);
            if (socketMessages != null && socketMessages.length() > 0) {
               webSocketMessage.put(key, socketMessages);
            }

            if (webSocketMessage.length() > 0) {
               webSocketMessages.put(webSocketMessage);
            }
         }

         if (webSocketMessages.length() > 0) {
            return webSocketMessages;
         }
      } catch (Exception var8) {
         logger.log(Level.INFO, "Exception in getWebSocketMessages() ", (Throwable)var8);
      }

      return null;
   }

   public static JSONObject getOnClientMessages(Session session, String webSocketName, JSONObject messageObj, Long userId) {
      try {
         websocketClassObjDetail = getWebSocketClassObjDetails();
         if (websocketClassObjDetail.has(webSocketName)) {
            JSONObject webSocketMessage = new JSONObject();
            WebsocketInterface websocketInterfaceclass = (WebsocketInterface)websocketClassObjDetail.get(webSocketName);
            JSONArray socketMessages = websocketInterfaceclass.onWebClientMessage(session, userId, messageObj);
            if (socketMessages != null && socketMessages.length() > 0) {
               webSocketMessage.put(webSocketName, socketMessages);
               return webSocketMessage;
            }
         }
      } catch (Exception var7) {
         logger.log(Level.INFO, "Exception in getOnClientMessages() ", (Throwable)var7);
      }

      return null;
   }
}
