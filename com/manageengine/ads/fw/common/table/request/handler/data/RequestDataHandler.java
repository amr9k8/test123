package com.manageengine.ads.fw.common.table.request.handler.data;

import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONObject;

public class RequestDataHandler {
   private static final RequestDataAdapter REQUEST_DATA_ADAPTER;
   private static final Logger LOGGER = Logger.getLogger(RequestDataHandler.class.getName());

   public static RequestDataAdapter getRequestDataAdapter() {
      return REQUEST_DATA_ADAPTER;
   }

   public static Locale getLocale(HttpServletRequest request) {
      return REQUEST_DATA_ADAPTER.getLocale(request);
   }

   public static void getDateTimeFormat(Long userId, HttpServletRequest request, JSONObject dateFormat, String timeZone) {
      REQUEST_DATA_ADAPTER.getDateTimeFormat(userId, request, dateFormat, timeZone);
   }

   static {
      RequestDataAdapter requestDataAdapter = null;

      try {
         requestDataAdapter = (RequestDataAdapter)ObjectFactory.getInstance().getImpl("REQUEST_DATA_IMPL");
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception while getting request data impl", (Throwable)var5);
      } finally {
         REQUEST_DATA_ADAPTER = requestDataAdapter;
      }
   }
}
