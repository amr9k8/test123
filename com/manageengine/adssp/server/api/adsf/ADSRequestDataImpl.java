package com.manageengine.adssp.server.api.adsf;

import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.onpremise.requestdata.OnPremRequestDataImpl;
import com.manageengine.adssp.server.util.TimeZoneUtil;
import java.text.SimpleDateFormat;
import java.util.HashMap;
import java.util.TimeZone;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.json.JSONObject;

public class ADSRequestDataImpl extends OnPremRequestDataImpl {
   public void getDateTimeFormat(Long userId, HttpServletRequest request, JSONObject backupDataObject, String timeZone) {
      new JSONObject();
      JSONObject dateJson;
      if (request != null) {
         HttpSession session = request.getSession();
         Object dateMap = session.getAttribute("CUSTOM_DATE_FORMAT");
         if (dateMap != null) {
            if (dateMap instanceof HashMap) {
               HashMap dateFormatMap = (HashMap)dateMap;
               SimpleDateFormat simpleDateFormat = (SimpleDateFormat)dateFormatMap.get("simpleDateFormat");
               dateJson = new JSONObject(dateFormatMap);
               dateJson.put("simpleDateFormat", simpleDateFormat);
            } else {
               dateJson = (JSONObject)dateMap;
            }
         } else {
            dateJson = TimeZoneUtil.getCustomDateFormat(UserHandler.getUserId());
         }
      } else {
         dateJson = TimeZoneUtil.getCustomDateFormat(UserHandler.getUserId());
      }

      backupDataObject.put(
         "DATE_FORMAT",
         new JSONObject()
            .put("TIME_FORMAT", dateJson.optString("dateFormat") + " " + dateJson.optString("timeFormat"))
            .put("TIME_ZONE", TimeZone.getTimeZone(((SimpleDateFormat)dateJson.opt("simpleDateFormat")).getTimeZone().getID()).getID())
      );
   }
}
