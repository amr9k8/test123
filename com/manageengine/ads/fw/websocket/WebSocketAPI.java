package com.manageengine.ads.fw.websocket;

import com.adventnet.ds.query.Criteria;
import com.manageengine.ads.fw.db.util.DBUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

public class WebSocketAPI implements WebSocketConstants {
   private static Logger logger = Logger.getLogger("ADSLogger");
   private static volatile WebSocketAPI instance = null;

   public static WebSocketAPI getInstance() {
      if (instance == null) {
         synchronized (WebSocketAPI.class) {
            if (instance == null) {
               instance = new WebSocketAPI();
            }
         }
      }

      return instance;
   }

   public String isWebSocketAvailable(HttpServletRequest request, HttpServletResponse response) {
      try {
         Boolean isWebSocketAvailable = false;
         Long webSocketId = (Long)DBUtil.getColumnValue("ADSWebSocketConfig", "WEBSOCKET_ID", (Criteria)null);
         if (webSocketId != null) {
            isWebSocketAvailable = true;
         }

         CommonUtil.setResponseText(response, isWebSocketAvailable.toString());
      } catch (Exception var5) {
         logger.log(Level.INFO, "Exception in isWebSocketAvailable()", (Throwable)var5);
      }

      return null;
   }
}
