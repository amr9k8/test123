package com.manageengine.ads.fw.metrack;

import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONObject;

public class METrackAPI {
   private static Logger out = Logger.getLogger("ADSLogger");
   private static volatile METrackAPI instance = null;

   private METrackAPI() {
   }

   public static METrackAPI getInstance() {
      if (instance == null) {
         synchronized (METrackAPI.class) {
            if (instance == null) {
               instance = new METrackAPI();
            }
         }
      }

      return instance;
   }

   public String getIntegratedProductData(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject data = new JSONObject();
      data.put("FEATURES_DATA", METrackHandler.getFeaturesData());
      data.put("PRODUCT_DATA", METrackHandler.getProductData());
      data.put("TECHNICIANS_COUNT_DATA", METrackHandler.getTechnicianCountData());
      response.setContentType("application/json");
      response.getWriter().write(data.toString());
      return null;
   }
}
