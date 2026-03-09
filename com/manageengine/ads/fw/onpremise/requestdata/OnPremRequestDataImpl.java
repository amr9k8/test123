package com.manageengine.ads.fw.onpremise.requestdata;

import com.manageengine.ads.fw.common.i18n.I18NUtil;
import com.manageengine.ads.fw.common.table.request.handler.data.RequestDataAdapter;
import com.manageengine.ads.fw.common.util.TimeUtil;
import java.util.Locale;
import java.util.TimeZone;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONObject;

public class OnPremRequestDataImpl implements RequestDataAdapter {
   private static Logger logger = Logger.getLogger("ADSLogger");

   @Override
   public Locale getLocale(HttpServletRequest request) {
      Locale locale = null;

      try {
         locale = I18NUtil.getLocale(request);
         locale = locale != null ? locale : request.getLocale();
      } catch (Exception var4) {
         locale = request.getLocale();
      }

      return locale;
   }

   @Override
   public void getDateTimeFormat(Long userId, HttpServletRequest request, JSONObject dateFormat, String timeZone) {
      try {
         Long localeId = I18NUtil.getLocaleId(userId);
         if (request != null) {
            dateFormat.put("TIME_ZONE", TimeUtil.getTimeZoneName(timeZone, I18NUtil.getLocale(localeId, request.getLocale())));
         }

         dateFormat.put("TIME_ZONE_VALUE", TimeZone.getTimeZone(timeZone));
         dateFormat.put("TIME_ZONE_STRING", timeZone);
      } catch (Exception var6) {
         logger.log(Level.INFO, "Exception at getDateTimeFormat method", (Throwable)var6);
      }
   }
}
